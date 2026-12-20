package com.mohamed.dev.hathor.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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

data class RowStyle(
    val horizontalArrangement: Arrangement.Horizontal,
    val verticalAlignment: Alignment.Vertical
)

object RowProperties {
    @HathorProperty("components.row.horizontalArrangement", "compose.arrangement.horizontal", "compose.arrangement.horizontal")
    val HorizontalArrangement: ThemeProperty<Arrangement.Horizontal> = themeProperty(
        PropertyId("components.row.horizontalArrangement"),
        TypeDescriptor.of(Arrangement.Horizontal::class, TypeId("compose.arrangement.horizontal"), "HorizontalArrangement"),
        Arrangement.Start
    )

    @HathorProperty("components.row.verticalAlignment", "compose.alignment.vertical", "compose.alignment.vertical")
    val VerticalAlignment: ThemeProperty<Alignment.Vertical> = themeProperty(
        PropertyId("components.row.verticalAlignment"),
        TypeDescriptor.of(Alignment.Vertical::class, TypeId("compose.alignment.vertical"), "VerticalAlignment"),
        Alignment.Top
    )
}

internal val rowComponentDescriptor = ComponentDescriptor(
    id = ComponentId("components.row"),
    properties = setOf(RowProperties.HorizontalArrangement, RowProperties.VerticalAlignment),
    style = { resolver ->
        RowStyle(
            horizontalArrangement = resolver.value(RowProperties.HorizontalArrangement),
            verticalAlignment = resolver.value(RowProperties.VerticalAlignment)
        )
    }
)

@Composable
fun HathorRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val style = HathorTheme.style(HathorComponents.Row)
    Row(
        modifier = modifier,
        horizontalArrangement = style.horizontalArrangement,
        verticalAlignment = style.verticalAlignment,
        content = content
    )
}
