package com.mohamed.dev.hathor.compose

import androidx.compose.ui.unit.Dp
import com.mohamed.dev.hathor.theme.ThemeDefinition
import java.util.Collections

data class HathorThemeVariant(
    val minWidth: Dp,
    val theme: ThemeDefinition
) {
    init {
        requireValidWidth(minWidth, "A theme variant minimum width")
    }
}

class HathorResponsiveTheme(
    val base: ThemeDefinition,
    variants: List<HathorThemeVariant>
) {
    val variants: List<HathorThemeVariant>

    init {
        require(variants.isNotEmpty()) { "A responsive theme requires at least one variant." }
        require(variants.map { it.minWidth }.toSet().size == variants.size) {
            "Responsive theme variant minimum widths must be unique."
        }
        this.variants = Collections.unmodifiableList(variants.toList().sortedBy { it.minWidth.value })
    }

    fun resolve(width: Dp): ThemeDefinition {
        requireValidWidth(width, "A responsive theme width")
        return variants.lastOrNull { it.minWidth <= width }?.theme ?: base
    }
}

private fun requireValidWidth(width: Dp, label: String) {
    require(width.value.isFinite() && width.value >= 0f) {
        "$label must be finite and non-negative."
    }
}
