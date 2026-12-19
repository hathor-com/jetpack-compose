package com.mohamed.dev.hathor.core

/** Declare once. Values must be immutable; [id] is the future serialization name, not a lookup key. */
class HathorVariable<T : Any> internal constructor(
    val id: VariableId<T>,
    val defaultValue: T,
    val type: TypeDescriptor<T>
) {
    init {
        type.requireValue(defaultValue)
    }

    fun requireValue(value: Any): T = type.requireValue(value)
}

fun <T : Any> hathorVariable(
    id: VariableId<T>,
    defaultValue: T,
    type: TypeDescriptor<T>
): HathorVariable<T> = HathorVariable(id, defaultValue, type)

interface VariableReader {
    fun <T : Any> read(variable: HathorVariable<T>): T
}
