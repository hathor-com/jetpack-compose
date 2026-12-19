package com.mohamed.dev.hathor.theme

import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.VariableId
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.core.hathorVariable
import com.mohamed.dev.hathor.core.themeProperty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeWithLayersTest {
    @Test
    fun `combined definition preserves parent layers and local precedence order`() {
        val property = themeProperty(PropertyId<Int>("test.value"), TypeDescriptor.of(Int::class), 0)
        val parent = theme(ThemeId("parent"), "Parent") { set(property, 1) }
        val layerParent = theme(ThemeId("layer-parent"), "Layer parent") { set(property, 2) }
        val layer = theme(ThemeId("layer"), "Layer", layerParent) { set(property, 3) }

        val combined = themeWithLayers(
            ThemeId("combined"),
            "Combined",
            parent,
            listOf(layer)
        ) { set(property, 4) }

        assertSame(parent, combined.parent)
        assertEquals(listOf(layer), combined.compositionLayers())
        assertEquals(4, combined.overrides.single().resolve(emptyVariableReader()))
    }

    @Test
    fun `registry exposes declarations by stable external ids`() {
        val property = themeProperty(PropertyId<Int>("test.value"), TypeDescriptor.of(Int::class), 0)
        val variable = hathorVariable(VariableId<Int>("test.variable"), 1, TypeDescriptor.of(Int::class))
        val component = ComponentDescriptor(ComponentId("test.component"), setOf(property)) { it.value(property) }
        val registry = hathorRegistry {
            component(component)
            variable(variable)
        }

        assertSame(property, registry.findProperty("test.value"))
        assertSame(variable, registry.findVariable("test.variable"))
        assertSame(component, registry.findComponent("test.component"))
        assertTrue(registry.findProperty("missing") == null)
    }

    private fun emptyVariableReader() = object : com.mohamed.dev.hathor.core.VariableReader {
        override fun <T : Any> read(variable: com.mohamed.dev.hathor.core.HathorVariable<T>): T = variable.defaultValue
    }
}
