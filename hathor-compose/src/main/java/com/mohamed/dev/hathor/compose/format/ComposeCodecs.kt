package com.mohamed.dev.hathor.compose.format

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.TypeId
import com.mohamed.dev.hathor.format.CanonicalCodecSchemas
import com.mohamed.dev.hathor.format.HathorAstShape
import com.mohamed.dev.hathor.format.HathorAstValue
import com.mohamed.dev.hathor.format.HathorCodecSchema
import com.mohamed.dev.hathor.format.HathorValueCodec
import com.mohamed.dev.hathor.format.HathorValueDecodeException
import com.mohamed.dev.hathor.format.SourceLocation
import com.mohamed.dev.hathor.format.HathorDiagnostic
import com.mohamed.dev.hathor.format.HathorDiagnosticCode
import java.math.BigDecimal

internal object ComposeColorCodec : HathorValueCodec<Color> {
    override val id = ComposeCodecIds.Color
    override val type = TypeDescriptor.of(Color::class, TypeId("compose.color"), "Color")
    override val schema = CanonicalCodecSchemas.composeColor

    override fun decode(value: HathorAstValue, location: SourceLocation): Color {
        val text = value.stringValue(location)
        if (!text.startsWith('#') || (text.length != 7 && text.length != 9) || text.drop(1).any { it.digitToIntOrNull(16) == null }) {
            fail("Color must use #RRGGBB or #AARRGGBB.", location)
        }
        val digits = text.substring(1).toLong(16)
        val alpha = if (text.length == 7) 0xFF else (digits shr 24) and 0xFF
        val red = if (text.length == 7) (digits shr 16) and 0xFF else (digits shr 16) and 0xFF
        val green = if (text.length == 7) (digits shr 8) and 0xFF else (digits shr 8) and 0xFF
        val blue = digits and 0xFF
        return Color(red / 255f, green / 255f, blue / 255f, alpha / 255f)
    }
}

internal object ComposeShapeCodec : HathorValueCodec<Shape> {
    override val id = ComposeCodecIds.Shape
    override val type = TypeDescriptor.of(Shape::class, TypeId("compose.shape"), "Shape")
    override val schema = CanonicalCodecSchemas.composeShape

    override fun decode(value: HathorAstValue, location: SourceLocation): Shape {
        val objectValue = value.objectValue(location)
        val allowedFields = setOf("kind", "radius", "topStart", "topEnd", "bottomEnd", "bottomStart")
        objectValue.fields.firstOrNull { it.name !in allowedFields }?.let {
            fail("Unknown shape field '${it.name}'.", it.location)
        }
        val kind = objectValue.requiredString("kind", location)
        val radius = objectValue.optionalDimension("radius", location)
        val corners = listOf("topStart", "topEnd", "bottomEnd", "bottomStart")
            .map { it to objectValue.optionalDimension(it, location) }
        if (radius != null && corners.any { it.second != null }) fail("Shape radius cannot be combined with individual corners.", location)
        if (radius != null) return when (kind) {
            "rounded" -> RoundedCornerShape(radius)
            "cut" -> CutCornerShape(radius)
            else -> fail("Shape kind '$kind' does not accept radius.", location)
        }
        if (kind == "circle" && corners.all { it.second == null }) return CircleShape
        if (corners.any { it.second == null }) fail("Shape corners require all four corner values.", location)
        val values = corners.map { it.second!! }
        return when (kind) {
            "rounded" -> RoundedCornerShape(values[0], values[1], values[2], values[3])
            "cut" -> CutCornerShape(values[0], values[1], values[2], values[3])
            else -> fail("Unknown shape kind '$kind'.", location)
        }
    }
}

internal object ComposePaddingValuesCodec : HathorValueCodec<PaddingValues> {
    override val id = ComposeCodecIds.PaddingValues
    override val type = TypeDescriptor.of(PaddingValues::class, TypeId("compose.paddingValues"), "PaddingValues")
    override val schema = CanonicalCodecSchemas.composePaddingValues

    override fun decode(value: HathorAstValue, location: SourceLocation): PaddingValues {
        val objectValue = value.objectValue(location)
        val allowedFields = setOf("all", "horizontal", "vertical", "start", "top", "end", "bottom")
        objectValue.fields.firstOrNull { it.name !in allowedFields }?.let {
            fail("Unknown padding field '${it.name}'.", it.location)
        }
        val all = objectValue.optionalDimension("all", location)
        val horizontal = objectValue.optionalDimension("horizontal", location)
        val vertical = objectValue.optionalDimension("vertical", location)
        val start = objectValue.optionalDimension("start", location)
        val top = objectValue.optionalDimension("top", location)
        val end = objectValue.optionalDimension("end", location)
        val bottom = objectValue.optionalDimension("bottom", location)
        if (all != null && listOf(horizontal, vertical, start, top, end, bottom).any { it != null }) {
            fail("Padding 'all' conflicts with every other field.", location)
        }
        if (horizontal != null && (start != null || end != null)) fail("Padding horizontal conflicts with start/end.", location)
        if (vertical != null && (top != null || bottom != null)) fail("Padding vertical conflicts with top/bottom.", location)
        if (all != null) return PaddingValues(all)
        if (horizontal != null || vertical != null) {
            return PaddingValues(horizontal ?: 0.dp, vertical ?: 0.dp)
        }
        return PaddingValues(start ?: 0.dp, top ?: 0.dp, end ?: 0.dp, bottom ?: 0.dp)
    }
}

internal object ComposeTextStyleCodec : HathorValueCodec<TextStyle> {
    override val id = ComposeCodecIds.TextStyle
    override val type = TypeDescriptor.of(TextStyle::class, TypeId("compose.textStyle"), "TextStyle")
    override val schema = CanonicalCodecSchemas.composeTextStyle

    override fun decode(value: HathorAstValue, location: SourceLocation): TextStyle {
        val objectValue = value.objectValue(location)
        var result = TextStyle.Default
        objectValue.fields.forEach { field ->
            result = when (field.name) {
                "color" -> result.copy(color = ComposeColorCodec.decode(field.value, field.value.location))
                "fontSize" -> result.copy(fontSize = field.value.spDimension(field.value.location).value.sp)
                "fontWeight" -> result.copy(fontWeight = parseFontWeight(field.value, field.value.location))
                "fontStyle" -> result.copy(fontStyle = parseFontStyle(field.value, field.value.location))
                "textDecoration" -> result.copy(textDecoration = parseTextDecoration(field.value, field.value.location))
                "lineHeight" -> result.copy(lineHeight = field.value.spDimension(field.value.location).value.sp)
                "letterSpacing" -> result.copy(letterSpacing = field.value.spDimension(field.value.location).value.sp)
                else -> fail("Unknown TextStyle field '${field.name}'.", field.location)
            }
        }
        return result
    }

    private fun parseFontWeight(value: HathorAstValue, location: SourceLocation): FontWeight {
        val number = (value as? HathorAstValue.NumberValue)?.value?.intValueExactOrNull()
        if (number != null) {
            if (number !in 100..900) fail("Font weight must be between 100 and 900.", location)
            return FontWeight(number)
        }
        return when (value.stringValue(location)) {
            "normal" -> FontWeight.Normal
            "medium" -> FontWeight.Medium
            "semiBold" -> FontWeight.SemiBold
            "bold" -> FontWeight.Bold
            else -> fail("Unknown font weight.", location)
        }
    }

    private fun parseFontStyle(value: HathorAstValue, location: SourceLocation): FontStyle = when (value.stringValue(location)) {
        "normal" -> FontStyle.Normal
        "italic" -> FontStyle.Italic
        else -> fail("Unknown font style.", location)
    }

    private fun parseTextDecoration(value: HathorAstValue, location: SourceLocation): TextDecoration = when (value.stringValue(location)) {
        "none" -> TextDecoration.None
        "underline" -> TextDecoration.Underline
        "lineThrough" -> TextDecoration.LineThrough
        else -> fail("Unknown text decoration.", location)
    }
}

internal object ComposeVerticalArrangementCodec : HathorValueCodec<Arrangement.Vertical> {
    override val id = ComposeCodecIds.VerticalArrangement
    override val type = TypeDescriptor.of(Arrangement.Vertical::class, TypeId("compose.arrangement.vertical"), "VerticalArrangement")
    override val schema = CanonicalCodecSchemas.composeVerticalArrangement

    override fun decode(value: HathorAstValue, location: SourceLocation): Arrangement.Vertical = when (value.stringValue(location)) {
        "top" -> Arrangement.Top
        "center" -> Arrangement.Center
        "bottom" -> Arrangement.Bottom
        "spaceEvenly" -> Arrangement.SpaceEvenly
        "spaceBetween" -> Arrangement.SpaceBetween
        "spaceAround" -> Arrangement.SpaceAround
        else -> fail("Unknown vertical arrangement.", location)
    }
}

internal object ComposeHorizontalAlignmentCodec : HathorValueCodec<Alignment.Horizontal> {
    override val id = ComposeCodecIds.HorizontalAlignment
    override val type = TypeDescriptor.of(Alignment.Horizontal::class, TypeId("compose.alignment.horizontal"), "HorizontalAlignment")
    override val schema = CanonicalCodecSchemas.composeHorizontalAlignment

    override fun decode(value: HathorAstValue, location: SourceLocation): Alignment.Horizontal = when (value.stringValue(location)) {
        "start" -> Alignment.Start
        "center" -> Alignment.CenterHorizontally
        "end" -> Alignment.End
        else -> fail("Unknown horizontal alignment.", location)
    }
}

internal object ComposeHorizontalArrangementCodec : HathorValueCodec<Arrangement.Horizontal> {
    override val id = ComposeCodecIds.HorizontalArrangement
    override val type = TypeDescriptor.of(Arrangement.Horizontal::class, TypeId("compose.arrangement.horizontal"), "HorizontalArrangement")
    override val schema = CanonicalCodecSchemas.composeHorizontalArrangement

    override fun decode(value: HathorAstValue, location: SourceLocation): Arrangement.Horizontal = when (value.stringValue(location)) {
        "start" -> Arrangement.Start
        "center" -> Arrangement.Center
        "end" -> Arrangement.End
        "spaceEvenly" -> Arrangement.SpaceEvenly
        "spaceBetween" -> Arrangement.SpaceBetween
        "spaceAround" -> Arrangement.SpaceAround
        else -> fail("Unknown horizontal arrangement.", location)
    }
}

internal object ComposeVerticalAlignmentCodec : HathorValueCodec<Alignment.Vertical> {
    override val id = ComposeCodecIds.VerticalAlignment
    override val type = TypeDescriptor.of(Alignment.Vertical::class, TypeId("compose.alignment.vertical"), "VerticalAlignment")
    override val schema = CanonicalCodecSchemas.composeVerticalAlignment

    override fun decode(value: HathorAstValue, location: SourceLocation): Alignment.Vertical = when (value.stringValue(location)) {
        "top" -> Alignment.Top
        "center" -> Alignment.CenterVertically
        "bottom" -> Alignment.Bottom
        else -> fail("Unknown vertical alignment.", location)
    }
}

internal object ComposeBoxAlignmentCodec : HathorValueCodec<Alignment> {
    override val id = ComposeCodecIds.BoxAlignment
    override val type = TypeDescriptor.of(Alignment::class, TypeId("compose.alignment.box"), "Alignment")
    override val schema = CanonicalCodecSchemas.composeBoxAlignment

    override fun decode(value: HathorAstValue, location: SourceLocation): Alignment = when (value.stringValue(location)) {
        "topStart" -> Alignment.TopStart
        "topCenter" -> Alignment.TopCenter
        "topEnd" -> Alignment.TopEnd
        "centerStart" -> Alignment.CenterStart
        "center" -> Alignment.Center
        "centerEnd" -> Alignment.CenterEnd
        "bottomStart" -> Alignment.BottomStart
        "bottomCenter" -> Alignment.BottomCenter
        "bottomEnd" -> Alignment.BottomEnd
        else -> fail("Unknown box alignment.", location)
    }
}

internal object ComposeDpCodec : HathorValueCodec<Dp> {
    override val id = ComposeCodecIds.Dp
    override val type = TypeDescriptor.of(Dp::class, TypeId("compose.dp"), "Dp")
    override val schema = CanonicalCodecSchemas.composeDp

    override fun decode(value: HathorAstValue, location: SourceLocation): Dp = value.dimension(location)
}

private fun HathorAstValue.stringValue(location: SourceLocation): String =
    (this as? HathorAstValue.StringValue)?.value ?: fail("Expected a string.", location)

private fun HathorAstValue.objectValue(location: SourceLocation): HathorAstValue.ObjectValue =
    (this as? HathorAstValue.ObjectValue) ?: fail("Expected an object.", location)

private fun HathorAstValue.ObjectValue.requiredString(name: String, location: SourceLocation): String =
    field(name)?.value?.stringValue(location) ?: fail("Missing '$name'.", location)

private fun HathorAstValue.ObjectValue.optionalDimension(name: String, location: SourceLocation): Dp? =
    field(name)?.value?.dimension(location)

private fun HathorAstValue.dimension(location: SourceLocation): Dp {
    return dimension(location, "dp").dp
}

private fun HathorAstValue.spDimension(location: SourceLocation): Dp {
    return dimension(location, "sp").dp
}

private fun HathorAstValue.dimension(location: SourceLocation, unit: String): Float {
    val text = stringValue(location)
    if (!text.endsWith(unit)) fail("Dimension '$text' must use $unit.", location)
    val number = text.removeSuffix(unit).toFloatOrNull() ?: fail("Invalid $unit dimension.", location)
    if (!number.isFinite() || number < 0f) fail("Dimension must be finite and nonnegative.", location)
    return number
}

private fun BigDecimal.intValueExactOrNull(): Int? = runCatching { intValueExact() }.getOrNull()

private fun fail(message: String, location: SourceLocation): Nothing = throw HathorValueDecodeException(
    HathorDiagnostic(HathorDiagnosticCode.TypeMismatch, message, location = location)
)
