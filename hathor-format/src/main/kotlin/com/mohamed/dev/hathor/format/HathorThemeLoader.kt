package com.mohamed.dev.hathor.format

import com.mohamed.dev.hathor.core.HathorRegistry
import com.mohamed.dev.hathor.core.ThemeExpression
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.ThemeProperty
import com.mohamed.dev.hathor.core.TypeId
import com.mohamed.dev.hathor.theme.ThemeDefinition
import com.mohamed.dev.hathor.theme.themeWithLayers

sealed interface HathorLoadResult {
    data class Success(val theme: ThemeDefinition, val warnings: List<HathorDiagnostic>) : HathorLoadResult
    data class Failure(val diagnostics: List<HathorDiagnostic>) : HathorLoadResult
}

class HathorThemeLoader(
    private val registry: HathorRegistry,
    private val codecs: HathorCodecRegistry,
    private val catalog: HathorCatalog = HathorCatalog.empty()
) {
    fun load(sourceSet: HathorSourceSet, themeId: ThemeId): HathorLoadResult {
        val diagnostics = mutableListOf<HathorDiagnostic>()
        val nodes = HathorDocumentReader.read(sourceSet, diagnostics)
        validateCatalog(diagnostics)
        val resolved = linkedMapOf<String, ThemeDefinition>()
        val activeIds = mutableListOf<String>()
        val activeEdges = mutableListOf<Boolean>()
        val reportedCycles = mutableSetOf<String>()

        fun resolve(id: String, incomingComposition: Boolean): ThemeDefinition? {
            resolved[id]?.let { return it }
            val cycleStart = activeIds.indexOf(id)
            if (cycleStart >= 0) {
                val containsComposition = incomingComposition || activeEdges.drop(cycleStart + 1).any { it }
                val code = if (containsComposition) {
                    HathorDiagnosticCode.ThemeCompositionCycle
                } else {
                    HathorDiagnosticCode.ThemeParentCycle
                }
                val cycleKey = "$code:$id:${activeIds.subList(cycleStart, activeIds.size).joinToString(",")}" 
                if (reportedCycles.add(cycleKey)) {
                    diagnostics += HathorDiagnostic(code, "Theme graph contains a cycle at '$id'.")
                }
                return null
            }
            val node = nodes[id] ?: return null
            activeIds += id
            activeEdges += incomingComposition
            val start = diagnostics.size
            val parent = node.parent?.let { parentId ->
                if (nodes[parentId] == null) {
                    diagnostics += HathorDiagnostic(
                        HathorDiagnosticCode.MissingThemeReference,
                        "Theme '$id' references missing parent '$parentId'.",
                        location = node.location,
                        fieldPath = "theme.$id.parent"
                    )
                    null
                } else {
                    resolve(parentId, false)
                }
            }
            val layers = node.layers.mapNotNull { layerId ->
                if (nodes[layerId] == null) {
                    diagnostics += HathorDiagnostic(
                        HathorDiagnosticCode.MissingThemeReference,
                        "Theme '$id' references missing layer '$layerId'.",
                        location = node.location,
                        fieldPath = "theme.$id.layers"
                    )
                    null
                } else {
                    resolve(layerId, true)
                }
            }
            val expressionDecoder = HathorExpressionDecoder(registry, codecs, catalog, diagnostics)
            val overrides = mutableListOf<DecodedOverride>()
            node.overrides.forEach { field ->
                val property = registry.findProperty(field.name)
                if (property == null) {
                    diagnostics += HathorDiagnostic(
                        HathorDiagnosticCode.UnregisteredProperty,
                        "Unknown property '${field.name}'.",
                        location = field.location,
                        fieldPath = "theme.$id.overrides.${field.name}"
                    )
                } else {
                    val expression = expressionDecoder.decode(
                        property,
                        field.value,
                        "theme.$id.overrides.${field.name}"
                    )
                    if (expression != null) overrides += DecodedOverride(property, expression)
                }
            }
            val hasLocalFailure = diagnostics.size > start || (node.parent != null && parent == null) || layers.size != node.layers.size
            val result = if (hasLocalFailure) {
                null
            } else {
                themeWithLayers(ThemeId(node.id), node.name, parent, layers) {
                    overrides.forEach { decoded ->
                        @Suppress("UNCHECKED_CAST")
                        setExpression(decoded.property as ThemeProperty<Any>, decoded.expression)
                    }
                }
            }
            activeIds.removeAt(activeIds.lastIndex)
            activeEdges.removeAt(activeEdges.lastIndex)
            if (result != null) resolved[id] = result
            return result
        }

        nodes.keys.forEach { resolve(it, false) }
        val requested = if (nodes.containsKey(themeId.value)) resolve(themeId.value, false) else null
        if (!nodes.containsKey(themeId.value)) {
            diagnostics += HathorDiagnostic(HathorDiagnosticCode.UnknownTheme, "Unknown theme '${themeId.value}'.")
        } else if (requested == null && diagnostics.none { it.code == HathorDiagnosticCode.ThemeParentCycle || it.code == HathorDiagnosticCode.ThemeCompositionCycle }) {
            diagnostics += HathorDiagnostic(HathorDiagnosticCode.UnknownTheme, "Theme '${themeId.value}' could not be resolved.")
        }
        val sortedDiagnostics = diagnostics.sortedWith(
            compareBy<HathorDiagnostic> { it.location?.sourceName.orEmpty() }
                .thenBy { it.location?.offset ?: Int.MAX_VALUE }
                .thenBy { it.code.name }
        )
        return if (sortedDiagnostics.any { it.severity == HathorDiagnosticSeverity.Error } || requested == null) {
            HathorLoadResult.Failure(sortedDiagnostics)
        } else {
            HathorLoadResult.Success(requested, sortedDiagnostics.filter { it.severity == HathorDiagnosticSeverity.Warning })
        }
    }

    private fun validateCatalog(diagnostics: MutableList<HathorDiagnostic>) {
        catalog.entries.forEach { metadata ->
            when (metadata.kind) {
                DeclarationKind.Property -> {
                    val property = registry.findProperty(metadata.id)
                    if (property == null) {
                        diagnostics += catalogMismatch(metadata, "Property is missing from the runtime registry.")
                    } else {
                        if (property.type.id != metadata.typeId) diagnostics += catalogMismatch(metadata, "Property type does not match the runtime registry.")
                        validateCodecMetadata(metadata, property.type.id, diagnostics)
                    }
                }
                DeclarationKind.Variable -> {
                    val variable = registry.findVariable(metadata.id)
                    if (variable == null) diagnostics += catalogMismatch(metadata, "Variable is missing from the runtime registry.")
                    else if (variable.type.id != metadata.typeId) diagnostics += catalogMismatch(metadata, "Variable type does not match the runtime registry.")
                }
                DeclarationKind.Component -> {
                    if (registry.findComponent(metadata.id) == null) diagnostics += catalogMismatch(metadata, "Component is missing from the runtime registry.")
                }
            }
        }
    }

    private fun validateCodecMetadata(
        metadata: HathorDeclarationMetadata,
        expectedType: TypeId,
        diagnostics: MutableList<HathorDiagnostic>
    ) {
        val codecId = metadata.codecId ?: return
        val codec = codecs.find(codecId)
        if (codec == null) {
            diagnostics += HathorDiagnostic(HathorDiagnosticCode.MissingCodec, "Codec '${codecId.value}' is not registered.")
            return
        }
        if (codec.type.id != expectedType || codec.schema.version != metadata.schemaVersion) {
            diagnostics += HathorDiagnostic(
                HathorDiagnosticCode.CodecSchemaMismatch,
                "Codec '${codecId.value}' does not match declaration '${metadata.id}'."
            )
        }
    }

    private fun catalogMismatch(metadata: HathorDeclarationMetadata, message: String) = HathorDiagnostic(
        HathorDiagnosticCode.CatalogDeclarationMismatch,
        "${metadata.kind.name} '${metadata.id}': $message"
    )

    private data class DecodedOverride(
        val property: ThemeProperty<*>,
        val expression: ThemeExpression<Any>
    )
}
