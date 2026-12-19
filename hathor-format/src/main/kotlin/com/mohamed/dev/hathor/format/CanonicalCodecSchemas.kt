package com.mohamed.dev.hathor.format

object CanonicalCodecSchemas {
    val primitiveString: HathorCodecSchema = schema(
        id = CodecId("primitive.string"),
        shape = HathorAstShape.StringValue
    )

    val primitiveBoolean: HathorCodecSchema = schema(
        id = CodecId("primitive.boolean"),
        shape = HathorAstShape.BooleanValue
    )

    val primitiveInt: HathorCodecSchema = schema(
        id = CodecId("primitive.int"),
        shape = HathorAstShape.NumberValue,
        constraints = listOf(HathorSchemaConstraint("integral", "true"))
    )

    val primitiveFloat: HathorCodecSchema = schema(
        id = CodecId("primitive.float"),
        shape = HathorAstShape.NumberValue
    )

    val primitiveSchemas: List<HathorCodecSchema> = listOf(
        primitiveString,
        primitiveBoolean,
        primitiveInt,
        primitiveFloat
    )

    private val byId = primitiveSchemas.associateBy { it.id }

    fun require(id: CodecId): HathorCodecSchema = byId[id]
        ?: throw IllegalArgumentException("No canonical codec schema is registered for '${id.value}'.")

    fun find(id: CodecId): HathorCodecSchema? = byId[id]

    private fun schema(
        id: CodecId,
        shape: HathorAstShape,
        constraints: List<HathorSchemaConstraint> = emptyList()
    ): HathorCodecSchema = HathorCodecSchema(id, 1, shape, constraints)
}
