package com.mohamed.dev.hathor.theme

import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.themeProperty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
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
}
