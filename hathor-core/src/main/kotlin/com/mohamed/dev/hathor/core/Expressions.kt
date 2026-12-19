package com.mohamed.dev.hathor.core

import java.util.Collections

/** Closed, declarative expression tree; serialized themes cannot supply executable callbacks. */
sealed interface ThemeExpression<T : Any> {
    val dependencies: Set<HathorVariable<*>>

    fun evaluate(variables: VariableReader): T
}

data class LiteralExpression<T : Any>(val value: T) : ThemeExpression<T> {
    override val dependencies: Set<HathorVariable<*>> = emptySet()

    override fun evaluate(variables: VariableReader): T = value
}

data class VariableReference<T : Any>(val variable: HathorVariable<T>) : ThemeExpression<T> {
    override val dependencies: Set<HathorVariable<*>> = setOf(variable)

    override fun evaluate(variables: VariableReader): T = variables.read(variable)
}

data class ConditionalExpression<T : Any>(
    val condition: ThemeExpression<Boolean>,
    val whenTrue: ThemeExpression<T>,
    val whenFalse: ThemeExpression<T>
) : ThemeExpression<T> {
    override val dependencies: Set<HathorVariable<*>> =
        Collections.unmodifiableSet(condition.dependencies + whenTrue.dependencies + whenFalse.dependencies)

    override fun evaluate(variables: VariableReader): T =
        if (condition.evaluate(variables)) whenTrue.evaluate(variables) else whenFalse.evaluate(variables)
}

fun <T : Any> constant(value: T): ThemeExpression<T> = LiteralExpression(value)

fun <T : Any> HathorVariable<T>.reference(): ThemeExpression<T> = VariableReference(this)

fun <T : Any> choose(
    condition: ThemeExpression<Boolean>,
    whenTrue: ThemeExpression<T>,
    whenFalse: ThemeExpression<T>
): ThemeExpression<T> = ConditionalExpression(condition, whenTrue, whenFalse)
