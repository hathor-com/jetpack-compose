package com.mohamed.dev.hathor.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeProperty
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.TypeId
import com.mohamed.dev.hathor.core.themeProperty
import com.mohamed.dev.hathor.format.HathorProperty

data class BoxStyle(val contentAlignment: Alignment)

object BoxProperties {
    @HathorProperty("components.box.contentAlignment", "compose.alignment.box", "compose.alignment.box")
    val ContentAlignment: ThemeProperty<Alignment> = themeProperty(
        PropertyId("components.box.contentAlignment"),
        TypeDescriptor.of(Alignment::class, TypeId("compose.alignment.box"), "Alignment"),
        Alignment.TopStart
    )
}

internal val boxComponentDescriptor = ComponentDescriptor(
    id = ComponentId("components.box"),
    properties = setOf(BoxProperties.ContentAlignment),
    style = { resolver -> BoxStyle(resolver.value(BoxProperties.ContentAlignment)) }
)

@Composable
fun HathorBox(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val style = HathorTheme.style(HathorComponents.Box)
    Box(
        modifier = modifier,
        contentAlignment = style.contentAlignment,
        content = content
    )
}
