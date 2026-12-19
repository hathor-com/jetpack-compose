package com.mohamed.dev.hathor.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape as ComposeShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeProperty
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.themeProperty
import com.mohamed.dev.hathor.format.HathorProperty

data class CardStyle(
    val background: Color,
    val contentColor: Color,
    val shape: ComposeShape
)

object CardProperties {
    @HathorProperty("components.card.background", "compose.color", "compose.color")
    val Background: ThemeProperty<Color> = themeProperty(
        PropertyId("components.card.background"),
        TypeDescriptor.of(Color::class, com.mohamed.dev.hathor.core.TypeId("compose.color"), "Color"),
        Color(0xFFFFFBFE)
    )
    @HathorProperty("components.card.contentColor", "compose.color", "compose.color")
    val ContentColor: ThemeProperty<Color> = themeProperty(
        PropertyId("components.card.contentColor"),
        TypeDescriptor.of(Color::class, com.mohamed.dev.hathor.core.TypeId("compose.color"), "Color"),
        Color(0xFF1D1B20)
    )
    @HathorProperty("components.card.shape", "compose.shape", "compose.shape")
    val Shape: ThemeProperty<ComposeShape> = themeProperty(
        PropertyId("components.card.shape"),
        TypeDescriptor.of(ComposeShape::class, com.mohamed.dev.hathor.core.TypeId("compose.shape"), "Shape"),
        RoundedCornerShape(percent = 12)
    )
}

internal val cardComponentDescriptor = ComponentDescriptor(
    id = ComponentId("components.card"),
    properties = setOf(CardProperties.Background, CardProperties.ContentColor, CardProperties.Shape),
    style = { resolver ->
        CardStyle(
            background = resolver.value(CardProperties.Background),
            contentColor = resolver.value(CardProperties.ContentColor),
            shape = resolver.value(CardProperties.Shape)
        )
    }
)

@Composable
fun HathorCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = HathorTheme.style(HathorComponents.Card)
    Card(
        modifier = modifier,
        shape = style.shape,
        colors = CardDefaults.cardColors(
            containerColor = style.background,
            contentColor = style.contentColor
        ),
        content = content
    )
}
