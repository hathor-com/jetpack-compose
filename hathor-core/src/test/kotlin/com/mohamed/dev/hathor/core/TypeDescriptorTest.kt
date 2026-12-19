package com.mohamed.dev.hathor.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TypeDescriptorTest {
    private val integerType = TypeDescriptor.of(Int::class)

    @Test
    fun `explicit type identity is stable and source compatible overload remains available`() {
        val explicit = TypeDescriptor.of(String::class, TypeId("hathor.string"), "String")
        val sourceCompatible = TypeDescriptor.of(Int::class, "hathor.integer")

        assertEquals(TypeId("hathor.string"), explicit.id)
        assertEquals(TypeId("hathor.integer"), sourceCompatible.id)
    }

    @Test
    fun `blank type identities are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { TypeId(" ") }
    }

    @Test
    fun `erased generic classes are rejected rather than claiming to check their elements`() {
        assertThrows(IllegalArgumentException::class.java) { TypeDescriptor.of(List::class) }
    }

    @Test
    fun `typed property rejects values from the wrong runtime boundary`() {
        val property = themeProperty(PropertyId<Int>("test.integer"), integerType, 1)

        assertEquals(3, property.requireValue(3))
        assertThrows(IllegalArgumentException::class.java) {
            property.requireValue("three")
        }
    }
}
