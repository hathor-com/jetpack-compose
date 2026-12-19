package com.mohamed.dev.hathor.core

sealed interface ThemeOverride {
    val property: ThemeProperty<*>
    val dependencies: Set<HathorVariable<*>>

    fun resolve(variables: VariableReader): Any
}

private class TypedThemeOverride<T : Any>(
    override val property: ThemeProperty<T>,
    private val expression: ThemeExpression<T>
) : ThemeOverride {
    override val dependencies: Set<HathorVariable<*>> = expression.dependencies

    override fun resolve(variables: VariableReader): Any =
        property.requireValue(expression.evaluate(variables))
}

fun <T : Any> themeOverride(
    property: ThemeProperty<T>,
    expression: ThemeExpression<T>
): ThemeOverride = TypedThemeOverride(property, expression)
