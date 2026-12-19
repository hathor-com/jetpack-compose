package com.mohamed.dev.hathor.core

@JvmInline
value class TypeId(val value: String) {
    init {
        require(value.isNotBlank()) { "A type identifier cannot be blank." }
    }
}

/** Stable external theme identity. Human-readable metadata uses separate labels. */
@JvmInline
value class ThemeId(val value: String) {
    init {
        require(value.isNotBlank()) { "A theme identifier cannot be blank." }
    }
}

@JvmInline
value class ComponentId(val value: String) {
    init {
        require(value.isNotBlank()) { "A component identifier cannot be blank." }
    }
}

@JvmInline
value class PropertyId<T : Any>(val value: String) {
    init {
        require(value.isNotBlank()) { "A property identifier cannot be blank." }
    }
}

@JvmInline
value class VariableId<T : Any>(val value: String) {
    init {
        require(value.isNotBlank()) { "A variable identifier cannot be blank." }
    }
}
