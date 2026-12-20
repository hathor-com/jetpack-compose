package com.mohamed.dev.hathor.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeProperty
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.TypeId
import com.mohamed.dev.hathor.core.themeProperty
import com.mohamed.dev.hathor.format.HathorProperty

data class SpacerStyle(val width: Dp, val height: Dp) {
    init {
        require(width.value.isFinite() && width.value >= 0f) { "Spacer width must be finite and nonnegative." }
        require(height.value.isFinite() && height.value >= 0f) { "Spacer height must be finite and nonnegative." }
    }
}

object SpacerProperties {
    @HathorProperty("components.spacer.width", "compose.dp", "compose.dp")
    val Width: ThemeProperty<Dp> = themeProperty(
        PropertyId("components.spacer.width"),
        TypeDescriptor.of(Dp::class, TypeId("compose.dp"), "Dp"),
        0.dp
    )

    @HathorProperty("components.spacer.height", "compose.dp", "compose.dp")
    val Height: ThemeProperty<Dp> = themeProperty(
        PropertyId("components.spacer.height"),
        TypeDescriptor.of(Dp::class, TypeId("compose.dp"), "Dp"),
        0.dp
    )
}

internal val spacerComponentDescriptor = ComponentDescriptor(
    id = ComponentId("components.spacer"),
    properties = setOf(SpacerProperties.Width, SpacerProperties.Height),
    style = { resolver ->
        SpacerStyle(
            width = resolver.value(SpacerProperties.Width),
            height = resolver.value(SpacerProperties.Height)
        )
    }
)

@Composable
fun HathorSpacer(modifier: Modifier = Modifier) {
    val style = HathorTheme.style(HathorComponents.Spacer)
    Spacer(
        modifier = modifier
            .width(style.width)
            .height(style.height)
    )
}
