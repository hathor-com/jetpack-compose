package com.mohamed.dev.hathor.variables

import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.VariableId
import com.mohamed.dev.hathor.core.hathorVariable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import com.mohamed.dev.hathor.core.ThemeValidationException
import org.junit.Test

class VariableStoreTest {
    private val count = hathorVariable(
        VariableId<Int>("test.count"),
        defaultValue = 1,
        type = TypeDescriptor.of(Int::class)
    )

    @Test
    fun `updated values are available from the current snapshot`() {
        val store = VariableStore(VariableValue(count, 1))
        val previous = store.snapshot

        store.set(count, 9)

        assertEquals(9, store.snapshot.read(count))
        assertEquals(1, previous.read(count))
    }

    @Test
    fun `unchanged value preserves snapshot identity`() {
        val store = VariableStore()
        val previous = store.snapshot
        store.set(count, 1)
        assertSame(previous, store.snapshot)
    }

    @Test
    fun `defaults and different variable scopes are independent`() {
        val first = VariableStore()
        val second = VariableStore()
        first.set(count, 8)
        assertEquals(1, second.snapshot.read(count))
        assertEquals(8, first.snapshot.read(count))
    }

    @Test
    fun `duplicate initial declarations are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            VariableStore(VariableValue(count, 1), VariableValue(count, 2))
        }
    }

    @Test
    fun `different variable with same serialized id is rejected`() {
        val alias = hathorVariable(VariableId<Boolean>("test.count"), false, TypeDescriptor.of(Boolean::class))
        val store = VariableStore(VariableValue(count, 1))
        assertThrows(ThemeValidationException::class.java) { store.set(alias, true) }
    }
}
