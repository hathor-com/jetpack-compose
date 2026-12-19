package com.mohamed.dev.hathor.ksp

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.google.devtools.ksp.symbol.KSValueArgument
import com.mohamed.dev.hathor.core.TypeId
import com.mohamed.dev.hathor.format.CanonicalCodecSchemas
import com.mohamed.dev.hathor.format.CodecId
import com.mohamed.dev.hathor.format.DeclarationKind
import com.mohamed.dev.hathor.format.HathorCodecSchema
import com.mohamed.dev.hathor.format.HathorCatalogResourceCodec
import com.mohamed.dev.hathor.format.HathorDeclarationMetadata

class HathorCatalogProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor = HathorCatalogProcessor(
        environment.codeGenerator,
        environment.logger,
        environment.options["hathor.moduleId"] ?: "application"
    )
}

private class HathorCatalogProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
    private val moduleId: String
) : SymbolProcessor {
    private var generated = false

    override fun process(resolver: Resolver): List<KSAnnotated> {
        if (generated) return emptyList()
        val declarations = mutableListOf<GeneratedDeclaration>()
        collectProperties(resolver, "com.mohamed.dev.hathor.format.HathorProperty", DeclarationKind.Property, declarations)
        collectProperties(resolver, "com.mohamed.dev.hathor.format.HathorVariable", DeclarationKind.Variable, declarations)
        collectComponents(resolver, declarations)
        if (declarations.isNotEmpty()) writeCatalog(declarations.sortedWith(compareBy({ it.id }, { it.kind.name })))
        generated = true
        return emptyList()
    }

    private fun collectProperties(
        resolver: Resolver,
        annotationName: String,
        kind: DeclarationKind,
        output: MutableList<GeneratedDeclaration>
    ) {
        resolver.getSymbolsWithAnnotation(annotationName).forEach { symbol ->
            val property = symbol as? KSPropertyDeclaration ?: run {
                logger.error("@$annotationName can only annotate properties.", symbol)
                return@forEach
            }
            val annotation = property.annotations.first { it.shortName.asString() == annotationName.substringAfterLast('.') }
            val values = annotation.arguments.associateBy { it.name?.asString() }
            val id = stringArgument(values, "id", property) ?: return@forEach
            val typeId = stringArgument(values, "typeId", property) ?: return@forEach
            val codecId = stringArgument(values, "codecId", property) ?: return@forEach
            val schemaVersion = intArgument(values, "schemaVersion")
            val schema = CanonicalCodecSchemas.find(CodecId(codecId))
            if (schema == null) {
                logger.error("No canonical codec schema exists for '${codecId}'.", property)
                return@forEach
            }
            if (schema.version != schemaVersion) {
                logger.error("Codec schema '${codecId}' is version ${schema.version}, not $schemaVersion.", property)
                return@forEach
            }
            output += GeneratedDeclaration(
                id,
                kind,
                TypeId(typeId),
                CodecId(codecId),
                schemaVersion,
                schema,
                accessExpression(property)
            )
        }
    }

    private fun collectComponents(resolver: Resolver, output: MutableList<GeneratedDeclaration>) {
        resolver.getSymbolsWithAnnotation("com.mohamed.dev.hathor.format.HathorComponent").forEach { symbol ->
            val declaration = symbol as? KSClassDeclaration
            val property = symbol as? KSPropertyDeclaration
            if (declaration == null && property == null) {
                logger.error("@HathorComponent can only annotate classes, objects, or component properties.", symbol)
                return@forEach
            }
            val annotated = declaration ?: property!!
            val annotation = annotated.annotations.first { it.shortName.asString() == "HathorComponent" }
            val values = annotation.arguments.associateBy { it.name?.asString() }
            val id = stringArgument(values, "id", annotated) ?: return@forEach
            val typeId = stringArgument(values, "typeId", annotated) ?: return@forEach
            output += GeneratedDeclaration(
                id,
                DeclarationKind.Component,
                TypeId(typeId),
                null,
                1,
                null,
                accessExpression(annotated)
            )
        }
    }

    private fun writeCatalog(declarations: List<GeneratedDeclaration>) {
        val className = "HathorCatalog_${moduleId.replace(Regex("[^A-Za-z0-9_]"), "_")}"
        val dependencies = Dependencies(aggregating = true)
        val file = codeGenerator.createNewFile(dependencies, "com.mohamed.dev.hathor.generated", className, "kt")
        file.writer().use { writer ->
            writer.appendLine("package com.mohamed.dev.hathor.generated")
            writer.appendLine()
            writer.appendLine("import com.mohamed.dev.hathor.core.RegistryBuilder")
            writer.appendLine("import com.mohamed.dev.hathor.core.TypeId")
            writer.appendLine("import com.mohamed.dev.hathor.format.*")
            writer.appendLine()
            writer.appendLine("object $className : HathorCatalogFragment {")
            writer.appendLine("    override val moduleId: String = \"${escape(moduleId)}\"")
            writer.appendLine("    override val metadata: List<HathorDeclarationMetadata> = listOf(")
            declarations.forEachIndexed { index, declaration ->
                val comma = if (index == declarations.lastIndex) "" else ","
                val codec = declaration.codecId?.let { "CodecId(\"${escape(it.value)}\")" } ?: "null"
                val schema = declaration.schema?.let { schemaExpression(it) } ?: "null"
                writer.appendLine(
                    "        HathorDeclarationMetadata(\"${escape(declaration.id)}\", DeclarationKind.${declaration.kind.name}, TypeId(\"${escape(declaration.typeId.value)}\"), $codec, ${declaration.schemaVersion}, $schema)$comma"
                )
            }
            writer.appendLine("    )")
            writer.appendLine("    override val fingerprint: String = HathorCatalog.fromEntries(metadata).fingerprint")
            writer.appendLine("    override fun registerInto(builder: RegistryBuilder) {")
            declarations.filter { it.kind == DeclarationKind.Component || it.kind == DeclarationKind.Variable }.forEach { declaration ->
                val method = if (declaration.kind == DeclarationKind.Component) "component" else "variable"
                writer.appendLine("        builder.$method(${declaration.accessExpression})")
            }
            writer.appendLine("    }")
            writer.appendLine("}")
        }
        val resource = codeGenerator.createNewFile(
            Dependencies(aggregating = true),
            "META-INF/hathor",
            "catalog-${moduleId.replace(Regex("[^A-Za-z0-9_.-]"), "_")}",
            "txt"
        )
        val metadata = declarations.map {
            HathorDeclarationMetadata(
                id = it.id,
                kind = it.kind,
                typeId = it.typeId,
                codecId = it.codecId,
                schemaVersion = it.schemaVersion,
                schema = it.schema
            )
        }
        resource.writer().use { it.write(HathorCatalogResourceCodec.serialize(moduleId, metadata)) }
        val service = codeGenerator.createNewFileByPath(
            Dependencies(aggregating = true),
            "META-INF/services/com.mohamed.dev.hathor.format.HathorCatalogFragment",
            ""
        )
        service.writer().use { it.write("com.mohamed.dev.hathor.generated.$className\n") }
    }

    private fun schemaExpression(schema: HathorCodecSchema): String = buildString {
        append("HathorCodecSchema(CodecId(\"")
        append(escape(schema.id.value))
        append("\"), ")
        append(schema.version)
        append(", HathorAstShape.")
        append(schema.shape.name)
        append(", listOf(")
        schema.constraints.forEachIndexed { index, constraint ->
            if (index > 0) append(", ")
            append("HathorSchemaConstraint(\"")
            append(escape(constraint.key))
            append("\", \"")
            append(escape(constraint.value))
            append("\")")
        }
        append("))")
    }

    private fun accessExpression(declaration: KSDeclaration): String {
        val packageName = declaration.packageName.asString()
        val parents = generateSequence(declaration.parentDeclaration) { it.parentDeclaration }
            .toList().asReversed().map { it.simpleName.asString() }
        return (listOf(packageName) + parents + declaration.simpleName.asString())
            .filter { it.isNotBlank() }
            .joinToString(".")
    }

    private fun stringArgument(values: Map<String?, KSValueArgument>, name: String, declaration: KSAnnotated): String? {
        val value = values[name]?.value as? String
        if (value.isNullOrBlank()) logger.error("Annotation argument '$name' must be nonblank.", declaration)
        return value
    }

    private fun intArgument(values: Map<String?, KSValueArgument>, name: String): Int =
        (values[name]?.value as? Int) ?: 1

    private fun escape(value: String): String = value.replace("\\", "\\\\").replace("\"", "\\\"")
}

private data class GeneratedDeclaration(
    val id: String,
    val kind: DeclarationKind,
    val typeId: TypeId,
    val codecId: CodecId?,
    val schemaVersion: Int,
    val schema: HathorCodecSchema?,
    val accessExpression: String
)
