import groovy.json.JsonOutput
import org.gradle.api.GradleException
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VerifyIosPublicationsTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun acceptsCompleteIosPublications() {
        verifyIosPublications(metadata(), libraries())
    }

    @Test
    fun rejectsUnpublishedIosCoordinates() {
        val invalidReference = mapOf(
            "group" to "io.github.nikolaykuts",
            "module" to "core-iossimulatorarm64",
            "version" to "unspecified",
            "url" to "../../core-iossimulatorarm64/unspecified/core-iossimulatorarm64-unspecified.module"
        )
        val failure = assertThrows(GradleException::class.java) {
            verifyIosPublications(
                metadata(references = mapOf("iosSimulatorArm64" to invalidReference)),
                libraries()
            )
        }

        assertTrue(failure.message.orEmpty().contains("lokdroid-iossimulatorarm64:0.2.1-alpha"))
    }

    @Test
    fun rejectsMissingIosVariant() {
        val failure = assertThrows(GradleException::class.java) {
            verifyIosPublications(metadata(targets = listOf("iosArm64", "iosSimulatorArm64")), libraries())
        }

        assertTrue(failure.message.orEmpty().contains("Missing lokdroid iOS variant for iosX64"))
    }

    @Test
    fun rejectsMissingCompiledIosLibrary() {
        val failure = assertThrows(GradleException::class.java) {
            verifyIosPublications(metadata(), libraries().filterNot { it.name == "iosArm64.klib" }.toSet())
        }

        assertTrue(failure.message.orEmpty().contains("Expected three compiled iOS .klib files"))
    }

    private fun metadata(
        targets: List<String> = listOf("iosArm64", "iosSimulatorArm64", "iosX64"),
        references: Map<String, Map<String, String>> = emptyMap()
    ): File {
        val variants = targets.map { target ->
            val artifactId = "lokdroid-${target.lowercase()}"
            mapOf(
                "name" to "${target}ApiElements-published",
                "available-at" to (references[target] ?: mapOf(
                    "group" to "io.github.nikolaykuts",
                    "module" to artifactId,
                    "version" to "0.2.1-alpha",
                    "url" to "../../$artifactId/0.2.1-alpha/$artifactId-0.2.1-alpha.module"
                ))
            )
        }
        return temporaryFolder.newFile("module.json").apply {
            writeText(JsonOutput.toJson(mapOf(
                "component" to mapOf(
                    "group" to "io.github.nikolaykuts",
                    "module" to "lokdroid",
                    "version" to "0.2.1-alpha"
                ),
                "variants" to variants
            )))
        }
    }

    private fun libraries(): Set<File> =
        listOf("iosArm64", "iosSimulatorArm64", "iosX64").map { target ->
            temporaryFolder.newFile("$target.klib").apply { writeText("compiled library") }
        }.toSet()
}
