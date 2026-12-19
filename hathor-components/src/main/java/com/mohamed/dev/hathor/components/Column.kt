package com.mohamed.dev.hathor.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeProperty
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.themeProperty
import com.mohamed.dev.hathor.format.HathorProperty

data class ColumnStyle(
    val verticalArrangement: Arrangement.Vertical,
    val horizontalAlignment: Alignment.Horizontal
)

object ColumnProperties {
    @HathorProperty("components.column.verticalArrangement", "compose.arrangement.vertical", "compose.arrangement.vertical")
    val VerticalArrangement: ThemeProperty<Arrangement.Vertical> = themeProperty(
        PropertyId("components.column.verticalArrangement"),
        TypeDescriptor.of(Arrangement.Vertical::class, com.mohamed.dev.hathor.core.TypeId("compose.arrangement.vertical"), "VerticalArrangement"),
        Arrangement.Top
    )
    @HathorProperty("components.column.horizontalAlignment", "compose.alignment.horizontal", "compose.alignment.horizontal")
    val HorizontalAlignment: ThemeProperty<Alignment.Horizontal> = themeProperty(
        PropertyId("components.column.horizontalAlignment"),
        TypeDescriptor.of(Alignment.Horizontal::class, com.mohamed.dev.hathor.core.TypeId("compose.alignment.horizontal"), "HorizontalAlignment"),
        Alignment.Start
    )
}

internal val columnComponentDescriptor = ComponentDescriptor(
    id = ComponentId("components.column"),
    properties = setOf(ColumnProperties.VerticalArrangement, ColumnProperties.HorizontalAlignment),
    style = { resolver ->
        ColumnStyle(
            verticalArrangement = resolver.value(ColumnProperties.VerticalArrangement),
            horizontalAlignment = resolver.value(ColumnProperties.HorizontalAlignment)
        )
    }
)

@Composable
fun HathorColumn(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = HathorTheme.style(HathorComponents.Column)
    Column(
        modifier = modifier,
        verticalArrangement = style.verticalArrangement,
        horizontalAlignment = style.horizontalAlignment,
        content = content
    )
}
