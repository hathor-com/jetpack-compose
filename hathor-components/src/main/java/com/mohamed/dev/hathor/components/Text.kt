package com.mohamed.dev.hathor.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeProperty
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.themeProperty
import com.mohamed.dev.hathor.format.HathorProperty

data class TextStyle(
    val color: Color,
    val textStyle: ComposeTextStyle,
    val maxLines: Int
)

object TextProperties {
    @HathorProperty("components.text.color", "compose.color", "compose.color")
    val Color: ThemeProperty<androidx.compose.ui.graphics.Color> = themeProperty(
        PropertyId("components.text.color"),
        TypeDescriptor.of(androidx.compose.ui.graphics.Color::class, com.mohamed.dev.hathor.core.TypeId("compose.color"), "Color"),
        androidx.compose.ui.graphics.Color.Unspecified
    )
    @HathorProperty("components.text.style", "compose.textStyle", "compose.textStyle")
    val Style: ThemeProperty<ComposeTextStyle> = themeProperty(
        PropertyId("components.text.style"),
        TypeDescriptor.of(ComposeTextStyle::class, com.mohamed.dev.hathor.core.TypeId("compose.textStyle"), "TextStyle"),
        ComposeTextStyle.Default
    )
    @HathorProperty("components.text.maxLines", "hathor.int", "primitive.int")
    val MaxLines: ThemeProperty<Int> = themeProperty(
        PropertyId("components.text.maxLines"),
        TypeDescriptor.of(Int::class, com.mohamed.dev.hathor.core.TypeId("hathor.int"), "Int"),
        Int.MAX_VALUE
    )
}

internal val textComponentDescriptor = ComponentDescriptor(
    id = ComponentId("components.text"),
    properties = setOf(TextProperties.Color, TextProperties.Style, TextProperties.MaxLines),
    style = { resolver ->
        TextStyle(
            color = resolver.value(TextProperties.Color),
            textStyle = resolver.value(TextProperties.Style),
            maxLines = resolver.value(TextProperties.MaxLines)
        )
    }
)

@Composable
fun HathorText(text: String, modifier: Modifier = Modifier) {
    val style = HathorTheme.style(HathorComponents.Text)
    Text(
        text = text,
        modifier = modifier,
        color = style.color,
        style = style.textStyle,
        maxLines = style.maxLines
    )
}
