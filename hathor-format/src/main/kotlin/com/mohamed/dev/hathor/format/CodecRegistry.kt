package com.mohamed.dev.hathor.format

import com.mohamed.dev.hathor.core.TypeId
import java.util.Collections

class HathorCodecRegistry private constructor(
    codecs: List<HathorValueCodec<*>>
) {
    private val codecsById = codecs.associateBy { it.id }
    private val codecsByType = codecs.associateBy { it.type.id }

    val codecs: List<HathorValueCodec<*>> = Collections.unmodifiableList(codecs.toList())

    fun find(id: CodecId): HathorValueCodec<*>? = codecsById[id]

    fun require(id: CodecId): HathorValueCodec<*> = find(id)
        ?: throw IllegalArgumentException("No codec is registered for '${id.value}'.")

    fun findForType(typeId: TypeId): HathorValueCodec<*>? = codecsByType[typeId]

    class Builder {
        private val codecs = mutableListOf<HathorValueCodec<*>>()

        fun register(codec: HathorValueCodec<*>): Builder {
            codecs += codec
            return this
        }

        fun build(): HathorCodecRegistry {
            val diagnostics = mutableListOf<HathorDiagnostic>()
            codecs.groupBy { it.id }.filterValues { it.size > 1 }.keys.forEach { id ->
                diagnostics += HathorDiagnostic(
                    HathorDiagnosticCode.ConflictingCodec,
                    "More than one codec is registered for '${id.value}'."
                )
            }
            codecs.groupBy { it.type.id }.filterValues { it.size > 1 }.keys.forEach { typeId ->
                diagnostics += HathorDiagnostic(
                    HathorDiagnosticCode.ConflictingCodec,
                    "More than one codec is registered for type '${typeId.value}'."
                )
            }
            codecs.forEach { codec ->
                if (codec.schema.id != codec.id) {
                    diagnostics += HathorDiagnostic(
                        HathorDiagnosticCode.CodecSchemaMismatch,
                        "Codec '${codec.id.value}' returns schema '${codec.schema.id.value}'."
                    )
                }
                CanonicalCodecSchemas.find(codec.id)?.let { canonical ->
                    if (canonical != codec.schema) {
                        diagnostics += HathorDiagnostic(
                            HathorDiagnosticCode.CodecSchemaMismatch,
                            "Codec '${codec.id.value}' does not match its canonical schema."
                        )
                    }
                }
            }
            if (diagnostics.isNotEmpty()) throw HathorCodecRegistrationException(diagnostics)
            return HathorCodecRegistry(codecs.distinctBy { it.id })
        }
    }

    companion object {
        fun builder(): Builder = Builder()
    }
}
