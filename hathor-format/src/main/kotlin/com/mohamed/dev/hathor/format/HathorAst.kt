package com.mohamed.dev.hathor.format

import java.math.BigDecimal

sealed interface HathorAstValue {
    val location: SourceLocation

    data class ObjectValue(
        val fields: List<Field>,
        override val location: SourceLocation
    ) : HathorAstValue {
        init {
            require(fields.all { it.value.location.sourceName == location.sourceName })
        }

        fun field(name: String): Field? = fields.firstOrNull { it.name == name }
    }

    data class Field(
        val name: String,
        val value: HathorAstValue,
        val location: SourceLocation
    )

    data class ArrayValue(
        val values: List<HathorAstValue>,
        override val location: SourceLocation
    ) : HathorAstValue

    data class StringValue(
        val value: String,
        override val location: SourceLocation
    ) : HathorAstValue

    data class NumberValue(
        val value: BigDecimal,
        val lexeme: String,
        override val location: SourceLocation
    ) : HathorAstValue

    data class BooleanValue(
        val value: Boolean,
        override val location: SourceLocation
    ) : HathorAstValue

    data class NullValue(
        override val location: SourceLocation
    ) : HathorAstValue
}
