package com.mohamed.dev.hathor.core

import org.junit.Assert.*
import org.junit.Test

class RegistryTest {
    private val type = TypeDescriptor.of(Int::class)
    private fun property() = themeProperty(PropertyId<Int>("button.background"), type, 0)
    private fun component(property: ThemeProperty<Int>) = ComponentDescriptor(ComponentId("button"), setOf(property)) { it.value(property) }

    @Test
    fun `same references may be registered idempotently`() {
        val button = component(property())
        val registry = hathorRegistry { component(button); component(button) }
        assertTrue(registry.contains(button))
    }

    @Test
    fun `different components with same serialized id fail`() {
        val error = assertThrows(ThemeValidationException::class.java) {
            hathorRegistry { component(component(property())); component(component(property())) }
        }
        assertEquals(ValidationCode.IdentifierCollision, error.issues.single().code)
    }

    @Test
    fun `different properties with same serialized id fail`() {
        val first = property()
        val second = property()
        assertThrows(ThemeValidationException::class.java) {
            hathorRegistry { component(ComponentDescriptor(ComponentId("button"), setOf(first, second)) { it.value(first) }) }
        }
    }

    @Test
    fun `variable id collisions are detected even for different types`() {
        assertThrows(ThemeValidationException::class.java) {
            hathorRegistry {
                variable(hathorVariable(VariableId<Int>("app.accent"), 0, type))
                variable(hathorVariable(VariableId<Boolean>("app.accent"), false, TypeDescriptor.of(Boolean::class)))
            }
        }
    }
}
