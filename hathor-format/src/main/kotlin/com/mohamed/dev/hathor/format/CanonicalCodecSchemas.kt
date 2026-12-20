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

    val composeColor: HathorCodecSchema = schema(
        CodecId("compose.color"),
        HathorAstShape.StringValue,
        listOf(HathorSchemaConstraint("formats", "#RRGGBB,#AARRGGBB"))
    )
    val composeShape: HathorCodecSchema = schema(
        CodecId("compose.shape"),
        HathorAstShape.ObjectValue,
        listOf(HathorSchemaConstraint("units", "dp"))
    )
    val composePaddingValues: HathorCodecSchema = schema(
        CodecId("compose.paddingValues"),
        HathorAstShape.ObjectValue,
        listOf(HathorSchemaConstraint("units", "dp"))
    )
    val composeTextStyle: HathorCodecSchema = schema(
        CodecId("compose.textStyle"),
        HathorAstShape.ObjectValue,
        listOf(HathorSchemaConstraint("units", "sp"))
    )
    val composeVerticalArrangement: HathorCodecSchema = schema(
        CodecId("compose.arrangement.vertical"),
        HathorAstShape.StringValue,
        listOf(HathorSchemaConstraint("values", "top,center,bottom,spaceEvenly,spaceBetween,spaceAround"))
    )
    val composeHorizontalAlignment: HathorCodecSchema = schema(
        CodecId("compose.alignment.horizontal"),
        HathorAstShape.StringValue,
        listOf(HathorSchemaConstraint("values", "start,center,end"))
    )
    val composeHorizontalArrangement: HathorCodecSchema = schema(
        CodecId("compose.arrangement.horizontal"),
        HathorAstShape.StringValue,
        listOf(HathorSchemaConstraint("values", "start,center,end,spaceEvenly,spaceBetween,spaceAround"))
    )
    val composeVerticalAlignment: HathorCodecSchema = schema(
        CodecId("compose.alignment.vertical"),
        HathorAstShape.StringValue,
        listOf(HathorSchemaConstraint("values", "top,center,bottom"))
    )
    val composeBoxAlignment: HathorCodecSchema = schema(
        CodecId("compose.alignment.box"),
        HathorAstShape.StringValue,
        listOf(HathorSchemaConstraint("values", "topStart,topCenter,topEnd,centerStart,center,centerEnd,bottomStart,bottomCenter,bottomEnd"))
    )
    val composeDp: HathorCodecSchema = schema(
        CodecId("compose.dp"),
        HathorAstShape.StringValue,
        listOf(HathorSchemaConstraint("units", "dp"))
    )

    val allSchemas: List<HathorCodecSchema> = primitiveSchemas + listOf(
        composeColor,
        composeShape,
        composePaddingValues,
        composeTextStyle,
        composeVerticalArrangement,
        composeHorizontalAlignment,
        composeHorizontalArrangement,
        composeVerticalAlignment,
        composeBoxAlignment,
        composeDp
    )

    private val byId = allSchemas.associateBy { it.id }

    fun require(id: CodecId): HathorCodecSchema = byId[id]
        ?: throw IllegalArgumentException("No canonical codec schema is registered for '${id.value}'.")

    fun find(id: CodecId): HathorCodecSchema? = byId[id]

    private fun schema(
        id: CodecId,
        shape: HathorAstShape,
        constraints: List<HathorSchemaConstraint> = emptyList()
    ): HathorCodecSchema = HathorCodecSchema(id, 1, shape, constraints)
}
