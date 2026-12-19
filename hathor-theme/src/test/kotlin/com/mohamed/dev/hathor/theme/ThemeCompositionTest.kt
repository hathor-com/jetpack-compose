package com.mohamed.dev.hathor.theme

import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.ValidationCode
import com.mohamed.dev.hathor.core.themeProperty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeCompositionTest {
    @Test
    fun empty_composition_is_rejected() {
        assertThrows(IllegalArgumentException::class.java) {
            composeThemes(ThemeId("empty"), "Empty")
        }
    }

    @Test
    fun composition_does_not_mutate_input_definitions() {
        val property = themeProperty(PropertyId<Int>("test.value"), TypeDescriptor.of(Int::class), 0)
        val layer = theme(ThemeId("layer"), "Layer") { set(property, 1) }

        composeThemes(ThemeId("composed"), "Composed", layer)

        assertEquals(1, layer.overrides.size)
        ThemeValidator().requireValid(layer)
    }

    @Test
    fun composition_cycle_is_diagnosed() {
        val composed = composeThemes(ThemeId("composed"), "Composed", theme(ThemeId("layer"), "Layer"))
        setField(composed, "layers", listOf(composed))

        val issues = ThemeValidator().validate(composed)

        assertTrue(issues.any { it.code == ValidationCode.ThemeCompositionCycle })
    }

    @Test
    fun parent_cycle_keeps_parent_diagnostic() {
        val theme = theme(ThemeId("parent-cycle"), "Parent cycle")
        setField(theme, "parent", theme)

        val issues = ThemeValidator().validate(theme)

        assertTrue(issues.any { it.code == ValidationCode.ThemeParentCycle })
    }

    @Test
    fun parent_cycle_inside_composed_layer_keeps_parent_diagnostic() {
        val layer = theme(ThemeId("nested-parent-cycle"), "Nested parent cycle")
        setField(layer, "parent", layer)
        val composed = composeThemes(ThemeId("nested-composed"), "Nested composed", layer)

        val issues = ThemeValidator().validate(composed)

        assertTrue(issues.any { it.code == ValidationCode.ThemeParentCycle })
        assertTrue(issues.none { it.code == ValidationCode.ThemeCompositionCycle })
    }

    @Test
    fun reusing_a_layer_is_valid() {
        val layer = theme(ThemeId("shared"), "Shared")
        val composed = composeThemes(ThemeId("reused"), "Reused", layer, layer)

        val issues = ThemeValidator().validate(composed)

        assertTrue(issues.none { it.code == ValidationCode.ThemeCompositionCycle })
    }

    private fun setField(theme: ThemeDefinition, fieldName: String, value: Any?) {
        ThemeDefinition::class.java.getDeclaredField(fieldName).apply {
            isAccessible = true
            set(theme, value)
        }
    }
}
