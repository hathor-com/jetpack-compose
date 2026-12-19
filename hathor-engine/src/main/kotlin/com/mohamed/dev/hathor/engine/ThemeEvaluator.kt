package com.mohamed.dev.hathor.engine

import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.HathorRegistry
import com.mohamed.dev.hathor.core.HathorVariable
import com.mohamed.dev.hathor.core.ThemeOverride
import com.mohamed.dev.hathor.core.ThemeProperty
import com.mohamed.dev.hathor.core.ThemeValidationException
import com.mohamed.dev.hathor.core.ThemeValueResolver
import com.mohamed.dev.hathor.core.ValidationCode
import com.mohamed.dev.hathor.core.ValidationIssue
import com.mohamed.dev.hathor.core.VariableReader
import com.mohamed.dev.hathor.theme.ThemeDefinition
import com.mohamed.dev.hathor.theme.ThemeValidator
import com.mohamed.dev.hathor.variables.VariableStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Validates once, flattens inheritance once, and evaluates by declaration identity. */
class ThemeEvaluator(theme: ThemeDefinition, private val registry: HathorRegistry) {
    private val overrides: Map<ThemeProperty<*>, ThemeOverride>

    init {
        ThemeValidator().requireValid(theme, registry)
        val active = linkedMapOf<ThemeProperty<*>, ThemeOverride>()
        collectOverrides(theme, active)
        overrides = active.toMap()
    }

    fun <S : Any> style(component: ComponentDescriptor<S>, variables: VariableReader): S {
        requireRegistered(component)
        return component.resolve(object : ThemeValueResolver {
            override fun <T : Any> value(property: ThemeProperty<T>): T =
                overrides[property]?.let { property.requireValue(it.resolve(variables)) } ?: property.defaultValue
        })
    }

    /** Only effective overrides contribute dependencies; a shadowed parent does not. */
    fun dependenciesFor(component: ComponentDescriptor<*>): Set<HathorVariable<*>> {
        requireRegistered(component)
        return component.properties.flatMap { overrides[it]?.dependencies.orEmpty() }.toSet()
    }

    /** Unrelated variable updates neither re-evaluate this style nor emit to its consumer. */
    fun <S : Any> observe(component: ComponentDescriptor<S>, variables: VariableStore): Flow<S> {
        val dependencies = dependenciesFor(component)
        return variables.updates
            .distinctUntilChanged { previous, next ->
                dependencies.all { previous.read(it) == next.read(it) }
            }
            .map { style(component, it) }
            .distinctUntilChanged()
    }

    private fun requireRegistered(component: ComponentDescriptor<*>) {
        if (!registry.contains(component)) {
            throw ThemeValidationException(listOf(ValidationIssue(
                ValidationCode.UnregisteredComponent, "Unknown component '${component.id.value}'."
            )))
        }
    }

    private fun collectOverrides(
        theme: ThemeDefinition,
        active: MutableMap<ThemeProperty<*>, ThemeOverride>
    ) {
        theme.parent?.let { collectOverrides(it, active) }
        theme.compositionLayers().forEach { collectOverrides(it, active) }
        theme.overrides.forEach { active[it.property] = it }
    }
}
