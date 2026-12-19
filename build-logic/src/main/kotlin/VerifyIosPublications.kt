import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

internal val IOS_PUBLICATION_NAMES = listOf("iosArm64", "iosSimulatorArm64", "iosX64")

@DisableCachingByDefault(because = "Verifies outputs without producing a file")
abstract class VerifyIosPublications : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val moduleMetadata: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val iosLibraries: ConfigurableFileCollection

    @TaskAction
    fun verify() = verifyIosPublications(moduleMetadata.get().asFile, iosLibraries.files)
}

internal fun verifyIosPublications(metadataFile: File, libraries: Set<File>) {
    val metadata = JsonSlurper().parse(metadataFile) as Map<*, *>
    val component = metadata["component"] as Map<*, *>
    val group = component["group"]
    val version = component["version"]
    val variants = (metadata["variants"] as List<*>).filterIsInstance<Map<*, *>>()

    for (target in IOS_PUBLICATION_NAMES) {
        val targetVariants = variants.filter { (it["name"] as String).startsWith(target) }
        if (targetVariants.none { (it["name"] as String).startsWith("${target}ApiElements") }) {
            throw GradleException(
                "Missing ${component["module"]} iOS variant for $target. " +
                    "Publish from macOS with Xcode and iOS targets enabled."
            )
        }

        val artifactId = "${component["module"]}-${target.lowercase()}"
        val expectedReference = mapOf(
            "group" to group,
            "module" to artifactId,
            "version" to version,
            "url" to "../../$artifactId/$version/$artifactId-$version.module"
        )
        for (variant in targetVariants) {
            val reference = variant["available-at"] as? Map<*, *>
            if (reference == null || !reference.entries.containsAll(expectedReference.entries)) {
                throw GradleException(
                    "Invalid iOS publication for ${variant["name"]}. " +
                        "Expected $group:$artifactId:$version, found ${variant["available-at"]}. " +
                        "Publish from macOS with Xcode and iOS targets enabled."
                )
            }
        }
    }

    if (libraries.size != IOS_PUBLICATION_NAMES.size || libraries.any { !it.isFile || it.length() == 0L }) {
        throw GradleException("Expected three compiled iOS .klib files for ${component["module"]}.")
    }
}
