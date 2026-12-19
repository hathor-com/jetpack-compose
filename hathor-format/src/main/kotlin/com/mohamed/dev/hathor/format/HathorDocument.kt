package com.mohamed.dev.hathor.format

internal data class HathorThemeNode(
    val id: String,
    val name: String,
    val parent: String?,
    val layers: List<String>,
    val overrides: List<HathorAstValue.Field>,
    val location: SourceLocation
)

internal object HathorDocumentReader {
    fun read(sourceSet: HathorSourceSet, diagnostics: MutableList<HathorDiagnostic>): Map<String, HathorThemeNode> {
        val nodes = linkedMapOf<String, HathorThemeNode>()
        sourceSet.files.forEach { source ->
            val parsed = HathorParser().parse(source)
            diagnostics += parsed.diagnostics
            if (parsed.value == null || parsed.diagnostics.any { it.severity == HathorDiagnosticSeverity.Error }) return@forEach
            val root = parsed.value as? HathorAstValue.ObjectValue ?: return@forEach
            val themes = root.field("themes")?.value as? HathorAstValue.ArrayValue ?: return@forEach
            themes.values.forEachIndexed { index, value ->
                val theme = value as? HathorAstValue.ObjectValue ?: return@forEachIndexed
                val path = "$.themes[$index]"
                val id = requiredString(theme, "id", path, diagnostics) ?: return@forEachIndexed
                val name = optionalString(theme, "name", id, path, diagnostics) ?: return@forEachIndexed
                val parent = optionalString(theme, "parent", null, path, diagnostics)
                val layers = stringArray(theme, "layers", path, diagnostics)
                val overrides = objectField(theme, "overrides", path, diagnostics)?.fields.orEmpty()
                val node = HathorThemeNode(id, name, parent, layers, overrides, value.location)
                if (nodes.putIfAbsent(id, node) != null) {
                    diagnostics += HathorDiagnostic(
                        HathorDiagnosticCode.DuplicateThemeId,
                        "Theme id '$id' is declared more than once.",
                        location = theme.field("id")?.location ?: value.location,
                        fieldPath = "$.themes[$index].id"
                    )
                }
            }
        }
        return nodes
    }

    private fun requiredString(
        objectValue: HathorAstValue.ObjectValue,
        name: String,
        path: String,
        diagnostics: MutableList<HathorDiagnostic>
    ): String? {
        val field = objectValue.field(name)
        if (field == null) {
            diagnostics += HathorDiagnostic(
                HathorDiagnosticCode.SyntaxError,
                "Required field '$name' is missing.",
                location = objectValue.location,
                fieldPath = "$path.$name"
            )
            return null
        }
        return (field.value as? HathorAstValue.StringValue)?.value ?: run {
            diagnostics += HathorDiagnostic(
                HathorDiagnosticCode.TypeMismatch,
                "Field '$name' must be a string.",
                location = field.value.location,
                fieldPath = "$path.$name"
            )
            null
        }
    }

    private fun optionalString(
        objectValue: HathorAstValue.ObjectValue,
        name: String,
        default: String?,
        path: String,
        diagnostics: MutableList<HathorDiagnostic>
    ): String? {
        val field = objectValue.field(name) ?: return default
        return (field.value as? HathorAstValue.StringValue)?.value ?: run {
            diagnostics += HathorDiagnostic(
                HathorDiagnosticCode.TypeMismatch,
                "Field '$name' must be a string.",
                location = field.value.location,
                fieldPath = "$path.$name"
            )
            null
        }
    }

    private fun stringArray(
        objectValue: HathorAstValue.ObjectValue,
        name: String,
        path: String,
        diagnostics: MutableList<HathorDiagnostic>
    ): List<String> {
        val field = objectValue.field(name) ?: return emptyList()
        val array = field.value as? HathorAstValue.ArrayValue
        if (array == null) {
            diagnostics += HathorDiagnostic(
                HathorDiagnosticCode.TypeMismatch,
                "Field '$name' must be an array of strings.",
                location = field.value.location,
                fieldPath = "$path.$name"
            )
            return emptyList()
        }
        return array.values.mapIndexedNotNull { index, value ->
            (value as? HathorAstValue.StringValue)?.value ?: run {
                diagnostics += HathorDiagnostic(
                    HathorDiagnosticCode.TypeMismatch,
                    "Layer references must be strings.",
                    location = value.location,
                    fieldPath = "$path.$name[$index]"
                )
                null
            }
        }
    }

    private fun objectField(
        objectValue: HathorAstValue.ObjectValue,
        name: String,
        path: String,
        diagnostics: MutableList<HathorDiagnostic>
    ): HathorAstValue.ObjectValue? {
        val field = objectValue.field(name) ?: return null
        return (field.value as? HathorAstValue.ObjectValue) ?: run {
            diagnostics += HathorDiagnostic(
                HathorDiagnosticCode.TypeMismatch,
                "Field '$name' must be an object.",
                location = field.value.location,
                fieldPath = "$path.$name"
            )
            null
        }
    }
}
