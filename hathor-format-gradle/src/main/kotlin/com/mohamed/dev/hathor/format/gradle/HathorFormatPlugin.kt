package com.mohamed.dev.hathor.format.gradle

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.Action

class HathorFormatPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("hathorFormat", HathorFormatExtension::class.java)
        project.afterEvaluate {
            listOf("debug", "release").forEach { variant ->
                registerVariant(project, extension, variant)
            }
        }
    }

    private fun registerVariant(project: Project, extension: HathorFormatExtension, variant: String) {
        val capitalized = variant.replaceFirstChar { it.uppercase() }
        val generatedDirectory = project.layout.buildDirectory.dir("generated/hathor/$variant")
        val generatedCatalogFiles = project.objects.fileCollection()
        project.rootProject.allprojects.forEach { candidate ->
            generatedCatalogFiles.from(
                candidate.fileTree(
                    candidate.layout.buildDirectory.dir("generated/ksp/$variant/resources/META-INF/hathor").get().asFile
                ).matching { fileTree -> fileTree.include("catalog-*") }
            )
        }

        val aggregate = project.tasks.register("aggregateHathorCatalog$capitalized", AggregateHathorCatalogTask::class.java)
        aggregate.configure(Action { task ->
            task.generatedCatalogFiles.from(generatedCatalogFiles)
            task.catalogFile.set(generatedDirectory.map { it.file("catalog.txt") })
            task.fingerprintFile.set(generatedDirectory.map { it.file("catalog.fingerprint") })
        })
        project.rootProject.allprojects.forEach { candidate ->
            candidate.tasks.matching { it.name.equals("ksp${capitalized}Kotlin", ignoreCase = true) }
                .forEach { kspTask -> aggregate.configure(Action { task -> task.dependsOn(kspTask) }) }
        }

        val validate = project.tasks.register("validateHathorThemes$capitalized", ValidateHathorThemesTask::class.java)
        validate.configure(Action { task ->
            task.sourceDirectory.set(extension.sourceDirectory)
            task.catalogFile.set(aggregate.flatMap { catalogTask: AggregateHathorCatalogTask -> catalogTask.catalogFile })
            task.dependsOn(aggregate)
        })
        val index = project.tasks.register("generateHathorSourceIndex$capitalized", GenerateHathorSourceIndexTask::class.java)
        index.configure(Action { task ->
            task.sourceDirectory.set(extension.sourceDirectory)
            task.indexFile.set(generatedDirectory.map { it.file("assets/hathor/index.txt") })
            task.fingerprintFile.set(generatedDirectory.map { it.file("assets/hathor/index.fingerprint") })
            task.dependsOn(aggregate)
        })
        val verify = project.tasks.register("verifyHathorPackaging$capitalized", VerifyHathorPackagingTask::class.java)
        verify.configure(Action { task ->
            task.indexFile.set(index.flatMap { indexTask: GenerateHathorSourceIndexTask -> indexTask.indexFile })
            task.packagedAssetDirectory.set(
                project.layout.buildDirectory.dir("intermediates/assets/$variant/merge${capitalized}Assets")
            )
            task.dependsOn(validate, index)
        })
        project.tasks.findByName("merge${capitalized}Assets")?.let { mergeTask ->
            mergeTask.dependsOn(index)
            verify.configure(Action { task -> task.dependsOn(mergeTask) })
        }
        project.tasks.matching { it.name.equals("package$capitalized", ignoreCase = true) }
            .configureEach { packageTask -> packageTask.dependsOn(verify) }
    }
}
