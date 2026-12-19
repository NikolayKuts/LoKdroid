import com.vanniktech.maven.publish.MavenPublishBaseExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.maven.tasks.PublishToMavenRepository
import org.gradle.api.publish.tasks.GenerateModuleMetadata
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType

class MavenCentralPublishingPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        with(project) {
            if (!pluginManager.hasPlugin(PublishingConfigurationPlugin.LOKDROID_PUBLISHING_CONFIG_PLUGIN_ID)) {
                pluginManager.apply(PublishingConfigurationPlugin.LOKDROID_PUBLISHING_CONFIG_PLUGIN_ID)
            }

            extensions.configure<MavenPublishBaseExtension> {
                publishToMavenCentral()
                signAllPublications()
            }

            val iosPublications = extensions.getByType<PublishingExtension>()
                .publications.withType<MavenPublication>()
                .matching { it.name in IOS_PUBLICATION_NAMES }
            val verifyIos = tasks.register<VerifyIosPublications>("verifyIosPublications") {
                group = "verification"
                description = "Checks that each iOS variant has a Maven publication and a compiled library."
                moduleMetadata.set(
                    tasks.named<GenerateModuleMetadata>("generateMetadataFileForKotlinMultiplatformPublication")
                        .flatMap { it.outputFile }
                )
                for (publication in iosPublications) {
                    val klibs = publication.artifacts.matching {
                        it.extension == "klib" && it.classifier.isNullOrEmpty()
                    }
                    iosLibraries.from(klibs.map { it.file })
                    iosLibraries.builtBy(klibs)
                }
            }

            val centralPublications = tasks.withType<PublishToMavenRepository>()
                .matching { it.name.endsWith("ToMavenCentralRepository") }
            centralPublications.configureEach {
                dependsOn(verifyIos)
                if (name == "publishKotlinMultiplatformPublicationToMavenCentralRepository") {
                    // The root module redirects consumers to the platform publications.
                    val rootTaskName = name
                    dependsOn(centralPublications.matching { it.name != rootTaskName })
                }
            }
        }
    }
}
