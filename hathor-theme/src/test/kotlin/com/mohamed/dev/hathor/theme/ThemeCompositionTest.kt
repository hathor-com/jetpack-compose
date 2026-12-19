package com.mohamed.dev.hathor.theme

import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.VariableId
import com.mohamed.dev.hathor.core.ValidationCode
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.core.hathorVariable
import com.mohamed.dev.hathor.core.reference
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
    fun mixed_parent_and_composition_cycle_is_a_composition_diagnostic() {
        val layer = theme(ThemeId("mixed-layer"), "Mixed layer")
        val composed = composeThemes(ThemeId("mixed-composed"), "Mixed composed", layer)
        setField(layer, "parent", composed)

        val issues = ThemeValidator().validate(composed)

        assertTrue(issues.any { it.code == ValidationCode.ThemeCompositionCycle })
    }

    @Test
    fun reused_layer_is_validated_once() {
        val property = themeProperty(PropertyId<Int>("shared.value"), TypeDescriptor.of(Int::class), 0)
        val layer = theme(ThemeId("shared"), "Shared") {
            set(property, 1)
            set(property, 2)
        }
        val composed = composeThemes(ThemeId("reused"), "Reused", layer, layer)

        val issues = ThemeValidator().validate(composed)

        assertEquals(1, issues.count { it.code == ValidationCode.DuplicateOverride })
    }

    @Test
    fun registry_validation_reaches_composed_layers() {
        val property = themeProperty(PropertyId<Int>("registered.value"), TypeDescriptor.of(Int::class), 0)
        val missing = hathorVariable(VariableId<Int>("missing.variable"), 0, TypeDescriptor.of(Int::class))
        val component = ComponentDescriptor(ComponentId("registered.component"), setOf(property)) {
            it.value(property)
        }
        val layer = theme(ThemeId("registered-layer"), "Registered layer") {
            set(property, missing.reference())
        }
        val composed = composeThemes(ThemeId("registered-composed"), "Registered composed", layer)
        val registry = hathorRegistry { component(component) }

        val issues = ThemeValidator().validate(composed, registry)

        assertTrue(issues.any { it.code == ValidationCode.UnregisteredVariable })
    }

    private fun setField(theme: ThemeDefinition, fieldName: String, value: Any?) {
        ThemeDefinition::class.java.getDeclaredField(fieldName).apply {
            isAccessible = true
            set(theme, value)
        }
    }
}
