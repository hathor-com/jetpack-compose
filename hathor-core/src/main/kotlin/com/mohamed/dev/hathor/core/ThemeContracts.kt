package com.mohamed.dev.hathor.core

import java.util.Collections

/** Declare once and reuse by reference. [id] is reserved for serialization. */
class ThemeProperty<T : Any> internal constructor(
    val id: PropertyId<T>,
    val type: TypeDescriptor<T>,
    val defaultValue: T
) {
    init {
        type.requireValue(defaultValue)
    }

    fun requireValue(value: Any): T = type.requireValue(value)
}

fun <T : Any> themeProperty(
    id: PropertyId<T>,
    type: TypeDescriptor<T>,
    defaultValue: T
): ThemeProperty<T> = ThemeProperty(id, type, defaultValue)

interface ThemeValueResolver {
    fun <T : Any> value(property: ThemeProperty<T>): T
}

/** Associates a component with its style type and an explicit set of supported properties. */
class ComponentDescriptor<S : Any>(
    val id: ComponentId,
    properties: Set<ThemeProperty<*>>,
    private val style: (ThemeValueResolver) -> S
) {
    val properties: Set<ThemeProperty<*>> = Collections.unmodifiableSet(LinkedHashSet(properties))

    val defaultStyle: S
        get() = resolve(object : ThemeValueResolver {
            override fun <T : Any> value(property: ThemeProperty<T>): T = property.defaultValue
        })

    fun resolve(resolver: ThemeValueResolver): S = style(object : ThemeValueResolver {
        override fun <T : Any> value(property: ThemeProperty<T>): T {
            if (property !in properties) {
                throw ThemeValidationException(listOf(ValidationIssue(
                    ValidationCode.UnsupportedProperty,
                    "Component '${id.value}' does not expose '${property.id.value}'."
                )))
            }
            return resolver.value(property)
        }
    })
}

sealed interface ComponentState {
    data object Normal : ComponentState
    data object Pressed : ComponentState
    data object Focused : ComponentState
    data object Disabled : ComponentState
    data object Selected : ComponentState
}
