package com.mohamed.dev.hathor.format

import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.TypeId

private const val STRING_TYPE = "hathor.string"
private const val BOOLEAN_TYPE = "hathor.boolean"
private const val INT_TYPE = "hathor.int"
private const val FLOAT_TYPE = "hathor.float"

fun primitiveHathorCodecs(): HathorCodecRegistry = HathorCodecRegistry.builder()
    .register(StringCodec)
    .register(BooleanCodec)
    .register(IntCodec)
    .register(FloatCodec)
    .build()

private object StringCodec : HathorValueCodec<String> {
    override val id = CodecId("primitive.string")
    override val type = TypeDescriptor.of(String::class, TypeId(STRING_TYPE), "String")
    override val schema = CanonicalCodecSchemas.primitiveString

    override fun decode(value: HathorAstValue, location: SourceLocation): String =
        (value as? HathorAstValue.StringValue)?.value
            ?: decodeFailure(id, HathorAstShape.StringValue, value, location)
}

private object BooleanCodec : HathorValueCodec<Boolean> {
    override val id = CodecId("primitive.boolean")
    override val type = TypeDescriptor.of(Boolean::class, TypeId(BOOLEAN_TYPE), "Boolean")
    override val schema = CanonicalCodecSchemas.primitiveBoolean

    override fun decode(value: HathorAstValue, location: SourceLocation): Boolean =
        (value as? HathorAstValue.BooleanValue)?.value
            ?: decodeFailure(id, HathorAstShape.BooleanValue, value, location)
}

private object IntCodec : HathorValueCodec<Int> {
    override val id = CodecId("primitive.int")
    override val type = TypeDescriptor.of(Int::class, TypeId(INT_TYPE), "Int")
    override val schema = CanonicalCodecSchemas.primitiveInt

    override fun decode(value: HathorAstValue, location: SourceLocation): Int {
        val number = value as? HathorAstValue.NumberValue
            ?: decodeFailure(id, HathorAstShape.NumberValue, value, location)
        return runCatching { number.value.intValueExact() }.getOrElse {
            throw HathorValueDecodeException(
                HathorDiagnostic(
                    HathorDiagnosticCode.TypeMismatch,
                    "Codec '${id.value}' requires an integral number.",
                    location = location
                )
            )
        }
    }
}

private object FloatCodec : HathorValueCodec<Float> {
    override val id = CodecId("primitive.float")
    override val type = TypeDescriptor.of(Float::class, TypeId(FLOAT_TYPE), "Float")
    override val schema = CanonicalCodecSchemas.primitiveFloat

    override fun decode(value: HathorAstValue, location: SourceLocation): Float =
        (value as? HathorAstValue.NumberValue)?.value?.toFloat()
            ?: decodeFailure(id, HathorAstShape.NumberValue, value, location)
}

private fun decodeFailure(
    id: CodecId,
    expected: HathorAstShape,
    actual: HathorAstValue,
    location: SourceLocation
): Nothing = throw HathorValueDecodeException(
    HathorDiagnostic(
        HathorDiagnosticCode.TypeMismatch,
        "Codec '${id.value}' expects ${expected.name} but received ${actual::class.simpleName}.",
        location = location
    )
)
