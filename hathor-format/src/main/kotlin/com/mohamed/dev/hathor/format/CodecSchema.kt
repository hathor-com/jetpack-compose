package com.mohamed.dev.hathor.format

import com.mohamed.dev.hathor.core.TypeDescriptor

@JvmInline
value class CodecId(val value: String) {
    init {
        require(value.isNotBlank()) { "A codec identifier cannot be blank." }
    }
}

enum class HathorAstShape {
    Any,
    StringValue,
    NumberValue,
    BooleanValue,
    ObjectValue,
    ArrayValue
}

data class HathorSchemaConstraint(
    val key: String,
    val value: String
) {
    init {
        require(key.isNotBlank()) { "A schema constraint key cannot be blank." }
    }
}

data class HathorCodecSchema(
    val id: CodecId,
    val version: Int,
    val shape: HathorAstShape,
    val constraints: List<HathorSchemaConstraint>
) {
    init {
        require(version > 0) { "A codec schema version must be positive." }
        require(constraints.map { it.key }.distinct().size == constraints.size) {
            "A codec schema cannot repeat a constraint key."
        }
    }

    fun canonicalText(): String = buildString {
        append(id.value)
        append('|')
        append(version)
        append('|')
        append(shape.name)
        constraints.sortedBy { it.key }.forEach {
            append('|')
            append(it.key)
            append('=')
            append(it.value)
        }
    }
}

interface HathorValueCodec<T : Any> {
    val id: CodecId
    val type: TypeDescriptor<T>
    val schema: HathorCodecSchema

    fun decode(value: HathorAstValue, location: SourceLocation): T
}
