package com.mohamed.dev.hathor.format

import com.mohamed.dev.hathor.core.HathorRegistry
import com.mohamed.dev.hathor.core.HathorVariable
import com.mohamed.dev.hathor.core.ThemeExpression
import com.mohamed.dev.hathor.core.ThemeProperty
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.TypeId
import com.mohamed.dev.hathor.core.choose
import com.mohamed.dev.hathor.core.reference

internal class HathorExpressionDecoder(
    private val registry: HathorRegistry,
    private val codecs: HathorCodecRegistry,
    private val catalog: HathorCatalog,
    private val diagnostics: MutableList<HathorDiagnostic>
) {
    fun decode(
        property: ThemeProperty<*>,
        value: HathorAstValue,
        path: String
    ): ThemeExpression<Any>? {
        val metadata = catalog.find(property.id.value, DeclarationKind.Property)
        return decodeForType(property.type, value, value.location, path, metadata)
    }

    private fun decodeForType(
        expectedType: TypeDescriptor<*>,
        value: HathorAstValue,
        location: SourceLocation,
        path: String,
        metadata: HathorDeclarationMetadata? = null
    ): ThemeExpression<Any>? {
        val objectValue = value as? HathorAstValue.ObjectValue
        if (objectValue != null && objectValue.fields.any { it.name.startsWith("$") }) {
            val names = objectValue.fields.map { it.name }.toSet()
            if (names == setOf("${'$'}variable")) {
                val nameValue = objectValue.field("${'$'}variable")!!.value as? HathorAstValue.StringValue
                if (nameValue == null) {
                    add(HathorDiagnosticCode.TypeMismatch, "A variable expression requires a string id.", location, path)
                    return null
                }
                val variable = registry.findVariable(nameValue.value)
                if (variable == null) {
                    add(HathorDiagnosticCode.UnregisteredVariable, "Unknown variable '${nameValue.value}'.", nameValue.location, path)
                    return null
                }
                validateVariableMetadata(variable, nameValue.location)
                if (variable.type.id != expectedType.id) {
                    add(HathorDiagnosticCode.TypeMismatch, "Variable '${nameValue.value}' has type '${variable.type.id.value}', expected '${expectedType.id.value}'.", nameValue.location, path)
                    return null
                }
                @Suppress("UNCHECKED_CAST")
                return (variable as HathorVariable<Any>).reference()
            }
            if (names == setOf("${'$'}if", "${'$'}then", "${'$'}else")) {
                val booleanType = TypeDescriptor.of(Boolean::class, TypeId("hathor.boolean"), "Boolean")
                val condition = decodeForType(
                    booleanType,
                    objectValue.field("${'$'}if")!!.value,
                    objectValue.field("${'$'}if")!!.value.location,
                    "$path.${'$'}if"
                ) ?: return null
                val whenTrue = decodeForType(
                    expectedType,
                    objectValue.field("${'$'}then")!!.value,
                    objectValue.field("${'$'}then")!!.value.location,
                    "$path.${'$'}then",
                    metadata
                ) ?: return null
                val whenFalse = decodeForType(
                    expectedType,
                    objectValue.field("${'$'}else")!!.value,
                    objectValue.field("${'$'}else")!!.value.location,
                    "$path.${'$'}else",
                    metadata
                ) ?: return null
                @Suppress("UNCHECKED_CAST")
                return choose(
                    condition as ThemeExpression<Boolean>,
                    whenTrue,
                    whenFalse
                )
            }
            add(HathorDiagnosticCode.UnknownField, "Unknown expression form.", location, path)
            return null
        }

        val codec = selectCodec(expectedType, metadata, location, path) ?: return null
        return try {
            @Suppress("UNCHECKED_CAST")
            com.mohamed.dev.hathor.core.constant(codec.decode(value, location)) as ThemeExpression<Any>
        } catch (exception: HathorValueDecodeException) {
            diagnostics += exception.diagnostic.copy(fieldPath = path)
            null
        } catch (exception: IllegalArgumentException) {
            add(HathorDiagnosticCode.TypeMismatch, exception.message ?: "Value could not be decoded.", location, path)
            null
        }
    }

    private fun selectCodec(
        expectedType: TypeDescriptor<*>,
        metadata: HathorDeclarationMetadata?,
        location: SourceLocation,
        path: String
    ): HathorValueCodec<*>? {
        val codec = metadata?.codecId?.let { codecs.find(it) } ?: codecs.findForType(expectedType.id)
        if (codec == null) {
            add(HathorDiagnosticCode.MissingCodec, "No codec is registered for type '${expectedType.id.value}'.", location, path)
            return null
        }
        if (codec.type.id != expectedType.id) {
            add(HathorDiagnosticCode.TypeMismatch, "Codec '${codec.id.value}' has type '${codec.type.id.value}', expected '${expectedType.id.value}'.", location, path)
            return null
        }
        return codec
    }

    private fun validateVariableMetadata(variable: HathorVariable<*>, location: SourceLocation) {
        val metadata = catalog.find(variable.id.value, DeclarationKind.Variable) ?: return
        if (metadata.typeId != variable.type.id) {
            add(HathorDiagnosticCode.CatalogDeclarationMismatch, "Variable '${variable.id.value}' has a catalog type mismatch.", location, variable.id.value)
        }
    }

    private fun add(code: HathorDiagnosticCode, message: String, location: SourceLocation, path: String) {
        diagnostics += HathorDiagnostic(code, message, location = location, fieldPath = path)
    }
}
