package com.mohamed.dev.hathor.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape as ComposeShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeProperty
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.themeProperty
import com.mohamed.dev.hathor.format.HathorComponent
import com.mohamed.dev.hathor.format.HathorProperty

/** All visual properties exposed by this first button adapter. Material supplies interaction behavior. */
data class ButtonStyle(
    val background: Color,
    val contentColor: Color,
    val disabledBackground: Color,
    val disabledContentColor: Color,
    val shape: ComposeShape,
    val padding: PaddingValues,
    val labelStyle: TextStyle
)

object ButtonProperties {
    @HathorProperty("components.button.background", "compose.color", "compose.color")
    val Background: ThemeProperty<Color> = themeProperty(
        PropertyId("components.button.background"),
        TypeDescriptor.of(Color::class, com.mohamed.dev.hathor.core.TypeId("compose.color"), "Color"),
        Color(0xFF6750A4)
    )
    @HathorProperty("components.button.contentColor", "compose.color", "compose.color")
    val ContentColor: ThemeProperty<Color> = themeProperty(
        PropertyId("components.button.contentColor"),
        TypeDescriptor.of(Color::class, com.mohamed.dev.hathor.core.TypeId("compose.color"), "Color"),
        Color.White
    )
    @HathorProperty("components.button.disabledBackground", "compose.color", "compose.color")
    val DisabledBackground: ThemeProperty<Color> = themeProperty(
        PropertyId("components.button.disabledBackground"),
        TypeDescriptor.of(Color::class, com.mohamed.dev.hathor.core.TypeId("compose.color"), "Color"),
        Color(0xFFE6E0E9)
    )
    @HathorProperty("components.button.disabledContentColor", "compose.color", "compose.color")
    val DisabledContentColor: ThemeProperty<Color> = themeProperty(
        PropertyId("components.button.disabledContentColor"),
        TypeDescriptor.of(Color::class, com.mohamed.dev.hathor.core.TypeId("compose.color"), "Color"),
        Color(0xFF938F99)
    )
    @HathorProperty("components.button.shape", "compose.shape", "compose.shape")
    val Shape: ThemeProperty<ComposeShape> = themeProperty(
        PropertyId("components.button.shape"),
        TypeDescriptor.of(ComposeShape::class, com.mohamed.dev.hathor.core.TypeId("compose.shape"), "Shape"),
        RoundedCornerShape(percent = 50)
    )
    @HathorProperty("components.button.padding", "compose.paddingValues", "compose.paddingValues")
    val Padding: ThemeProperty<PaddingValues> = themeProperty(
        PropertyId("components.button.padding"),
        TypeDescriptor.of(PaddingValues::class, com.mohamed.dev.hathor.core.TypeId("compose.paddingValues"), "PaddingValues"),
        PaddingValues(horizontal = 24.dp, vertical = 8.dp)
    )
    @HathorProperty("components.button.labelStyle", "compose.textStyle", "compose.textStyle")
    val LabelStyle: ThemeProperty<TextStyle> = themeProperty(
        PropertyId("components.button.labelStyle"),
        TypeDescriptor.of(TextStyle::class, com.mohamed.dev.hathor.core.TypeId("compose.textStyle"), "TextStyle"),
        TextStyle.Default
    )
}

object HathorComponents {
    @HathorComponent("components.button", "compose.components.button.style")
    val Button: ComponentDescriptor<ButtonStyle> = ComponentDescriptor(
        id = ComponentId("components.button"),
        properties = setOf(
            ButtonProperties.Background,
            ButtonProperties.ContentColor,
            ButtonProperties.DisabledBackground,
            ButtonProperties.DisabledContentColor,
            ButtonProperties.Shape,
            ButtonProperties.Padding,
            ButtonProperties.LabelStyle
        ),
        style = { resolver ->
            ButtonStyle(
                background = resolver.value(ButtonProperties.Background),
                contentColor = resolver.value(ButtonProperties.ContentColor),
                disabledBackground = resolver.value(ButtonProperties.DisabledBackground),
                disabledContentColor = resolver.value(ButtonProperties.DisabledContentColor),
                shape = resolver.value(ButtonProperties.Shape),
                padding = resolver.value(ButtonProperties.Padding),
                labelStyle = resolver.value(ButtonProperties.LabelStyle)
            )
        }
    )
    @HathorComponent("components.text", "compose.components.text.style")
    val Text: ComponentDescriptor<com.mohamed.dev.hathor.components.TextStyle> = textComponentDescriptor
    @HathorComponent("components.card", "compose.components.card.style")
    val Card: ComponentDescriptor<CardStyle> = cardComponentDescriptor
    @HathorComponent("components.textField", "compose.components.textField.style")
    val TextField: ComponentDescriptor<TextFieldStyle> = textFieldComponentDescriptor
    @HathorComponent("components.column", "compose.components.column.style")
    val Column: ComponentDescriptor<ColumnStyle> = columnComponentDescriptor
    @HathorComponent("components.row", "compose.components.row.style")
    val Row: ComponentDescriptor<RowStyle> = rowComponentDescriptor
    @HathorComponent("components.box", "compose.components.box.style")
    val Box: ComponentDescriptor<BoxStyle> = boxComponentDescriptor
    @HathorComponent("components.spacer", "compose.components.spacer.style")
    val Spacer: ComponentDescriptor<SpacerStyle> = spacerComponentDescriptor
}

/** Material 3 button with typed theme styling, ordinary click handling, and native semantics. */
@Composable
fun HathorButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val style = HathorTheme.style(HathorComponents.Button)

    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = style.shape,
        contentPadding = style.padding,
        colors = ButtonDefaults.buttonColors(
            containerColor = style.background,
            contentColor = style.contentColor,
            disabledContainerColor = style.disabledBackground,
            disabledContentColor = style.disabledContentColor
        )
    ) {
        Text(text = label, style = style.labelStyle)
    }
}
