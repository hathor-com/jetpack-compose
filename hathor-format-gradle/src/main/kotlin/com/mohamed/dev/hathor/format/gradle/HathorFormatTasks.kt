package com.mohamed.dev.hathor.format.gradle

import com.mohamed.dev.hathor.format.DeclarationKind
import com.mohamed.dev.hathor.format.HathorCatalog
import com.mohamed.dev.hathor.format.HathorCatalogResourceCodec
import com.mohamed.dev.hathor.format.HathorDiagnostic
import com.mohamed.dev.hathor.format.HathorParser
import com.mohamed.dev.hathor.format.HathorSourceSet
import com.mohamed.dev.hathor.format.HathorSourceIndexCodec
import com.mohamed.dev.hathor.format.HathorAstValue
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

abstract class AggregateHathorCatalogTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val generatedCatalogFiles: ConfigurableFileCollection

    @get:OutputFile
    abstract val catalogFile: RegularFileProperty

    @get:OutputFile
    abstract val fingerprintFile: RegularFileProperty

    @TaskAction
    fun aggregate() {
        val resources = mutableListOf<com.mohamed.dev.hathor.format.HathorCatalogResource>()
        generatedCatalogFiles.files
            .filter { it.isFile && it.name.startsWith("catalog-") }
            .sortedBy { it.path }
            .forEach { file ->
            runCatching { HathorCatalogResourceCodec.parse(file.readText()) }
                .onSuccess { resources += it }
                .onFailure { failure ->
                    throw GradleException("Cannot read Hathor catalog '${file.path}': ${failure.message}", failure)
                }
        }
        val catalog = try {
            HathorCatalog.fromEntries(resources.sortedBy { it.moduleId }.flatMap { it.metadata })
        } catch (failure: RuntimeException) {
            throw GradleException(failure.message ?: "Hathor catalog aggregation failed.", failure)
        }
        catalogFile.get().asFile.apply {
            parentFile.mkdirs()
            writeText(HathorCatalogResourceCodec.serialize("aggregated", catalog.entries))
        }
        fingerprintFile.get().asFile.apply {
            parentFile.mkdirs()
            writeText(catalog.fingerprint + "\n")
        }
    }

}

abstract class ValidateHathorThemesTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceDirectory: DirectoryProperty

    @get:InputFile
    @get:Optional
    abstract val catalogFile: RegularFileProperty

    @TaskAction
    fun validate() {
        val sourceSet = HathorSourceSet.discover(sourceDirectory.get().asFile.toPath())
        val diagnostics = sourceSet.files.flatMap { HathorParser().parse(it).diagnostics }.toMutableList()
        val themes = linkedMapOf<String, HathorAstValue.ObjectValue>()
        sourceSet.files.forEach { source ->
            val parsed = HathorParser().parse(source).value as? HathorAstValue.ObjectValue ?: return@forEach
            val values = parsed.field("themes")?.value as? HathorAstValue.ArrayValue ?: return@forEach
            values.values.forEach { value ->
                val theme = value as? HathorAstValue.ObjectValue ?: return@forEach
                val id = (theme.field("id")?.value as? HathorAstValue.StringValue)?.value ?: return@forEach
                if (themes.putIfAbsent(id, theme) != null) {
                    diagnostics += HathorDiagnostic(
                        com.mohamed.dev.hathor.format.HathorDiagnosticCode.DuplicateThemeId,
                        "Theme id '$id' is declared more than once."
                    )
                }
            }
        }
        themes.forEach { (id, theme) ->
            listOf("parent", "layers").forEach { fieldName ->
                val field = theme.field(fieldName) ?: return@forEach
                val references = if (fieldName == "parent") {
                    listOfNotNull((field.value as? HathorAstValue.StringValue)?.value)
                } else {
                    (field.value as? HathorAstValue.ArrayValue)?.values
                        ?.mapNotNull { (it as? HathorAstValue.StringValue)?.value }
                        .orEmpty()
                }
                references.filter { it !in themes }.forEach { reference ->
                    diagnostics += HathorDiagnostic(
                        com.mohamed.dev.hathor.format.HathorDiagnosticCode.MissingThemeReference,
                        "Theme '$id' references missing theme '$reference'."
                    )
                }
            }
        }
        if (catalogFile.isPresent) {
            runCatching { HathorCatalogResourceCodec.parse(catalogFile.get().asFile.readText()) }
                .onFailure { diagnostics += HathorDiagnostic(
                    com.mohamed.dev.hathor.format.HathorDiagnosticCode.CatalogDeclarationMismatch,
                    "Aggregated catalog is invalid: ${it.message}"
                ) }
        }
        if (diagnostics.isNotEmpty()) {
            throw GradleException(diagnostics.joinToString("\n") { "${it.code}: ${it.message}" })
        }
    }
}

abstract class GenerateHathorSourceIndexTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceDirectory: DirectoryProperty

    @get:OutputFile
    abstract val indexFile: RegularFileProperty

    @get:OutputFile
    abstract val fingerprintFile: RegularFileProperty

    @TaskAction
    fun generate() {
        val index = HathorSourceSet.discover(sourceDirectory.get().asFile.toPath()).index
        indexFile.get().asFile.apply {
            parentFile.mkdirs()
            writeText(HathorSourceIndexCodec.serialize(index))
        }
        fingerprintFile.get().asFile.apply {
            parentFile.mkdirs()
            writeText(index.fingerprint + "\n")
        }
    }
}

abstract class VerifyHathorPackagingTask : DefaultTask() {
    @get:InputFile
    abstract val indexFile: RegularFileProperty

    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val packagedAssetDirectory: DirectoryProperty

    @TaskAction
    fun verify() {
        if (!packagedAssetDirectory.isPresent) return
        val root = packagedAssetDirectory.get().asFile
        val index = HathorSourceIndexCodec.parse(indexFile.get().asFile.readText())
        val missing = index.entries.map { it.logicalPath }.filter { !root.resolve(it).isFile }
        if (missing.isNotEmpty()) {
            throw GradleException("Packaged Hathor assets are missing: ${missing.joinToString(", ")}")
        }
    }
}
