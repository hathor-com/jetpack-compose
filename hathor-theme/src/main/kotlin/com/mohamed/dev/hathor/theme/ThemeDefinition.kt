package com.mohamed.dev.hathor.theme

import com.mohamed.dev.hathor.core.ThemeExpression
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.ThemeOverride
import com.mohamed.dev.hathor.core.ThemeProperty
import com.mohamed.dev.hathor.core.constant
import com.mohamed.dev.hathor.core.themeOverride
import java.util.Collections

/** Snapshot of Kotlin-authored overrides. Child properties take precedence over their parent. */
class ThemeDefinition internal constructor(
    val id: ThemeId,
    val name: String,
    val parent: ThemeDefinition?,
    overrides: List<ThemeOverride>,
    internal val layers: List<ThemeDefinition>
) {
    constructor(
        id: ThemeId,
        name: String,
        parent: ThemeDefinition? = null,
        overrides: List<ThemeOverride> = emptyList()
    ) : this(id, name, parent, overrides, emptyList())

    internal constructor(id: ThemeId, name: String, layers: List<ThemeDefinition>) :
        this(id, name, null, emptyList(), Collections.unmodifiableList(ArrayList(layers)))

    val overrides: List<ThemeOverride> = Collections.unmodifiableList(ArrayList(overrides))

    fun compositionLayers(): List<ThemeDefinition> = layers
}

class ThemeBuilder internal constructor(
    private val id: ThemeId,
    private val name: String,
    private val parent: ThemeDefinition?,
    private val layers: List<ThemeDefinition> = emptyList()
) {
    private val overrides = mutableListOf<ThemeOverride>()

    fun <T : Any> set(property: ThemeProperty<T>, expression: ThemeExpression<T>) {
        setExpression(property, expression)
    }

    fun <T : Any> setExpression(property: ThemeProperty<T>, expression: ThemeExpression<T>) {
        overrides += themeOverride(property, expression)
    }

    fun <T : Any> set(property: ThemeProperty<T>, value: T) {
        set(property, constant(value))
    }

    fun build(): ThemeDefinition = ThemeDefinition(id, name, parent, overrides.toList(), layers)
}

fun theme(
    id: ThemeId,
    name: String,
    parent: ThemeDefinition? = null,
    block: ThemeBuilder.() -> Unit = {}
): ThemeDefinition = ThemeBuilder(id, name, parent).apply(block).build()

fun themeWithLayers(
    id: ThemeId,
    name: String,
    parent: ThemeDefinition? = null,
    layers: List<ThemeDefinition> = emptyList(),
    block: ThemeBuilder.() -> Unit = {}
): ThemeDefinition = ThemeBuilder(id, name, parent, layers.toList()).apply(block).build()

fun composeThemes(
    id: ThemeId,
    name: String,
    vararg layers: ThemeDefinition
): ThemeDefinition {
    require(layers.isNotEmpty()) { "A composed theme requires at least one layer." }
    return ThemeDefinition(id, name, layers.asList())
}
