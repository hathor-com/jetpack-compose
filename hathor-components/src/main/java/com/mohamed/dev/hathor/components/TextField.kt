package com.mohamed.dev.hathor.components

import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape as ComposeShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeProperty
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.themeProperty
import com.mohamed.dev.hathor.format.HathorProperty

data class TextFieldStyle(
    val containerColor: Color,
    val contentColor: Color,
    val disabledContainerColor: Color,
    val disabledContentColor: Color,
    val shape: ComposeShape,
    val textStyle: ComposeTextStyle
)

object TextFieldProperties {
    @HathorProperty("components.textField.containerColor", "compose.color", "compose.color")
    val ContainerColor: ThemeProperty<Color> = themeProperty(
        PropertyId("components.textField.containerColor"),
        TypeDescriptor.of(Color::class, com.mohamed.dev.hathor.core.TypeId("compose.color"), "Color"),
        Color(0xFFE6E0E9)
    )
    @HathorProperty("components.textField.contentColor", "compose.color", "compose.color")
    val ContentColor: ThemeProperty<Color> = themeProperty(
        PropertyId("components.textField.contentColor"),
        TypeDescriptor.of(Color::class, com.mohamed.dev.hathor.core.TypeId("compose.color"), "Color"),
        Color(0xFF1D1B20)
    )
    @HathorProperty("components.textField.disabledContainerColor", "compose.color", "compose.color")
    val DisabledContainerColor: ThemeProperty<Color> = themeProperty(
        PropertyId("components.textField.disabledContainerColor"),
        TypeDescriptor.of(Color::class, com.mohamed.dev.hathor.core.TypeId("compose.color"), "Color"),
        Color(0xFFE6E0E9).copy(alpha = 0.38f)
    )
    @HathorProperty("components.textField.disabledContentColor", "compose.color", "compose.color")
    val DisabledContentColor: ThemeProperty<Color> = themeProperty(
        PropertyId("components.textField.disabledContentColor"),
        TypeDescriptor.of(Color::class, com.mohamed.dev.hathor.core.TypeId("compose.color"), "Color"),
        Color(0xFF1D1B20).copy(alpha = 0.38f)
    )
    @HathorProperty("components.textField.shape", "compose.shape", "compose.shape")
    val Shape: ThemeProperty<ComposeShape> = themeProperty(
        PropertyId("components.textField.shape"),
        TypeDescriptor.of(ComposeShape::class, com.mohamed.dev.hathor.core.TypeId("compose.shape"), "Shape"),
        RoundedCornerShape(percent = 4)
    )
    @HathorProperty("components.textField.style", "compose.textStyle", "compose.textStyle")
    val Style: ThemeProperty<ComposeTextStyle> = themeProperty(
        PropertyId("components.textField.style"),
        TypeDescriptor.of(ComposeTextStyle::class, com.mohamed.dev.hathor.core.TypeId("compose.textStyle"), "TextStyle"),
        ComposeTextStyle.Default
    )
}

internal val textFieldComponentDescriptor = ComponentDescriptor(
    id = ComponentId("components.textField"),
    properties = setOf(
        TextFieldProperties.ContainerColor,
        TextFieldProperties.ContentColor,
        TextFieldProperties.DisabledContainerColor,
        TextFieldProperties.DisabledContentColor,
        TextFieldProperties.Shape,
        TextFieldProperties.Style
    ),
    style = { resolver ->
        TextFieldStyle(
            containerColor = resolver.value(TextFieldProperties.ContainerColor),
            contentColor = resolver.value(TextFieldProperties.ContentColor),
            disabledContainerColor = resolver.value(TextFieldProperties.DisabledContainerColor),
            disabledContentColor = resolver.value(TextFieldProperties.DisabledContentColor),
            shape = resolver.value(TextFieldProperties.Shape),
            textStyle = resolver.value(TextFieldProperties.Style)
        )
    }
)

@Composable
fun HathorTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = false
) {
    val style = HathorTheme.style(HathorComponents.TextField)
    val labelContent: (@Composable () -> Unit)? = label?.let { value -> { androidx.compose.material3.Text(value) } }
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = labelContent,
        shape = style.shape,
        textStyle = style.textStyle,
        singleLine = singleLine,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = style.containerColor,
            unfocusedContainerColor = style.containerColor,
            disabledContainerColor = style.disabledContainerColor,
            focusedTextColor = style.contentColor,
            unfocusedTextColor = style.contentColor,
            disabledTextColor = style.disabledContentColor
        )
    )
}
