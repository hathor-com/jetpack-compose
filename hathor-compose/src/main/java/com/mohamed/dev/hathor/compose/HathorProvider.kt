package com.mohamed.dev.hathor.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.compositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.HathorRegistry
import com.mohamed.dev.hathor.engine.ThemeEvaluator
import com.mohamed.dev.hathor.theme.ThemeDefinition
import com.mohamed.dev.hathor.variables.VariableStore

private class HathorContext(val evaluator: ThemeEvaluator, val variables: VariableStore)
private val LocalHathorContext = compositionLocalOf<HathorContext?> { null }

/**
 * Installs a validated theme and variable scope. Switching either replaces the
 * context; ordinary variable updates are observed at individual style call sites.
 * Nested providers use their explicitly supplied theme and scope.
 */
@Composable
fun HathorProvider(
    theme: ThemeDefinition,
    variables: VariableStore,
    registry: HathorRegistry,
    content: @Composable () -> Unit
) {
    val evaluator = remember(theme, registry) { ThemeEvaluator(theme, registry) }
    val context = remember(evaluator, variables) { HathorContext(evaluator, variables) }
    CompositionLocalProvider(LocalHathorContext provides context, content = content)
}

object HathorTheme {
    /** Returns the descriptor's style type. Outside a provider, uses component defaults. */
    @Composable
    fun <S : Any> style(component: ComponentDescriptor<S>): S {
        val context = LocalHathorContext.current ?: return remember(component) { component.defaultStyle }
        return key(context, component) {
            val initial = remember { context.evaluator.style(component, context.variables.snapshot) }
            val updates = remember { context.evaluator.observe(component, context.variables) }
            val style by updates.collectAsStateWithLifecycle(initialValue = initial)
            style
        }
    }
}
