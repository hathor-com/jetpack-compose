package com.mohamed.dev.hathor.variables

import com.mohamed.dev.hathor.core.HathorVariable
import com.mohamed.dev.hathor.core.VariableReader
import com.mohamed.dev.hathor.core.ThemeValidationException
import com.mohamed.dev.hathor.core.ValidationCode
import com.mohamed.dev.hathor.core.ValidationIssue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VariableValue<T : Any>(
    val variable: HathorVariable<T>,
    val value: T
) {
    init {
        variable.requireValue(value)
    }
}

class VariableSnapshot internal constructor(
    internal val values: List<VariableValue<*>>
) : VariableReader {
    override fun <T : Any> read(variable: HathorVariable<T>): T {
        val value = values.firstOrNull { it.variable === variable }?.value ?: variable.defaultValue
        return variable.requireValue(value)
    }
}

/** Thread-safe scope. Equal updates do not emit; earlier snapshots never change. */
class VariableStore(vararg initialValues: VariableValue<*>) {
    private val lock = Any()
    private val updatesInternal = MutableStateFlow(VariableSnapshot(initialValues.toList()))

    val updates: StateFlow<VariableSnapshot> = updatesInternal.asStateFlow()

    val snapshot: VariableSnapshot
        get() = updatesInternal.value

    init {
        require(initialValues.map { it.variable.id.value }.distinct().size == initialValues.size) {
            "A variable can only have one initial value in a scope."
        }
    }

    fun <T : Any> set(variable: HathorVariable<T>, value: T) {
        variable.requireValue(value)
        synchronized(lock) {
            val current = updatesInternal.value
            if (current.values.any { it.variable !== variable && it.variable.id.value == variable.id.value }) {
                throw ThemeValidationException(listOf(ValidationIssue(
                    ValidationCode.IdentifierCollision, "Different variables use identifier '${variable.id.value}'."
                )))
            }
            if (current.read(variable) == value) return
            val next = current.values.filterNot { it.variable === variable } + VariableValue(variable, value)
            updatesInternal.value = VariableSnapshot(next)
        }
    }
}
