package com.mohamed.dev.hathor.compose

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.theme.ThemeDefinition
import com.mohamed.dev.hathor.theme.theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class HathorResponsiveThemeTest {
    private val base = theme(ThemeId("responsive.base"), "Base")
    private val medium = theme(ThemeId("responsive.medium"), "Medium")
    private val wide = theme(ThemeId("responsive.wide"), "Wide")

    @Test
    fun empty_variants_are_rejected() {
        assertThrows(IllegalArgumentException::class.java) {
            HathorResponsiveTheme(base, emptyList())
        }
    }

    @Test
    fun duplicate_min_widths_are_rejected() {
        assertThrows(IllegalArgumentException::class.java) {
            HathorResponsiveTheme(
                base,
                listOf(
                    HathorThemeVariant(600.dp, medium),
                    HathorThemeVariant(600.dp, wide)
                )
            )
        }
    }

    @Test
    fun invalid_variant_widths_are_rejected() {
        listOf(
            Dp(-1f),
            Dp.Unspecified,
            Dp(Float.NaN),
            Dp(Float.POSITIVE_INFINITY)
        ).forEach { width ->
            assertThrows(IllegalArgumentException::class.java) {
                HathorResponsiveTheme(base, listOf(HathorThemeVariant(width, medium)))
            }
        }
    }

    @Test
    fun invalid_resolve_widths_are_rejected() {
        val responsive = HathorResponsiveTheme(base, listOf(HathorThemeVariant(600.dp, medium)))

        listOf(
            Dp(-1f),
            Dp.Unspecified,
            Dp(Float.NaN),
            Dp(Float.POSITIVE_INFINITY)
        ).forEach { width ->
            assertThrows(IllegalArgumentException::class.java) { responsive.resolve(width) }
        }
    }

    @Test
    fun variants_are_sorted_and_highest_matching_wins() {
        val responsive = HathorResponsiveTheme(
            base,
            listOf(
                HathorThemeVariant(840.dp, wide),
                HathorThemeVariant(600.dp, medium)
            )
        )

        assertEquals(listOf(600.dp, 840.dp), responsive.variants.map { it.minWidth })
        assertSame(medium, responsive.resolve(700.dp))
        assertSame(wide, responsive.resolve(900.dp))
    }

    @Test
    fun thresholds_are_inclusive_and_base_is_the_fallback() {
        val responsive = HathorResponsiveTheme(
            base,
            listOf(
                HathorThemeVariant(600.dp, medium),
                HathorThemeVariant(840.dp, wide)
            )
        )

        assertSame(base, responsive.resolve(599.dp))
        assertSame(medium, responsive.resolve(600.dp))
        assertSame(medium, responsive.resolve(839.dp))
        assertSame(wide, responsive.resolve(840.dp))
    }

    @Test
    fun variant_input_is_copied() {
        val input = mutableListOf(HathorThemeVariant(600.dp, medium))
        val responsive = HathorResponsiveTheme(base, input)

        input += HathorThemeVariant(840.dp, wide)

        assertEquals(1, responsive.variants.size)
        assertSame(medium, responsive.resolve(900.dp))
    }
}
