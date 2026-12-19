package com.mohamed.dev.hathor.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.HathorRegistry
import com.mohamed.dev.hathor.engine.ThemeEvaluator
import com.mohamed.dev.hathor.theme.ThemeDefinition
import com.mohamed.dev.hathor.variables.VariableStore

private class HathorContext(
    val evaluator: ThemeEvaluator,
    val variables: VariableStore,
    val animationConfig: HathorAnimationConfig,
    val animations: HathorAnimationRegistry,
    val subscriptions: HathorStyleSubscriptionCache
)
private val LocalHathorContext = compositionLocalOf<HathorContext?> { null }

@Composable
fun HathorProvider(
    responsiveTheme: HathorResponsiveTheme,
    width: Dp,
    variables: VariableStore,
    registry: HathorRegistry,
    animationConfig: HathorAnimationConfig = HathorAnimationConfig(),
    animations: HathorAnimationRegistry = HathorAnimationRegistry.empty(),
    content: @Composable () -> Unit
) {
    HathorProvider(
        theme = responsiveTheme.resolve(width),
        variables = variables,
        registry = registry,
        animationConfig = animationConfig,
        animations = animations,
        content = content
    )
}

/** Compatibility overload for callers that pass the content lambda fourth. */
@Composable
fun HathorProvider(
    theme: ThemeDefinition,
    variables: VariableStore,
    registry: HathorRegistry,
    content: @Composable () -> Unit
) {
    HathorProvider(
        theme = theme,
        variables = variables,
        registry = registry,
        animationConfig = HathorAnimationConfig(),
        animations = HathorAnimationRegistry.empty(),
        content = content
    )
}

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
    animationConfig: HathorAnimationConfig = HathorAnimationConfig(),
    animations: HathorAnimationRegistry = HathorAnimationRegistry.empty(),
    content: @Composable () -> Unit
) {
    val evaluator = remember(theme, registry) { ThemeEvaluator(theme, registry) }
    val parentScope = rememberCoroutineScope()
    val subscriptions = remember(evaluator, variables) {
        HathorStyleSubscriptionCache(evaluator, variables, parentScope)
    }
    DisposableEffect(subscriptions) {
        onDispose { subscriptions.close() }
    }
    val context = remember(evaluator, variables, animationConfig, animations, subscriptions) {
        HathorContext(evaluator, variables, animationConfig, animations, subscriptions)
    }
    CompositionLocalProvider(LocalHathorContext provides context, content = content)
}

object HathorTheme {
    /** Returns the descriptor's style type. Outside a provider, uses component defaults. */
    @Composable
    fun <S : Any> style(component: ComponentDescriptor<S>): S {
        val context = LocalHathorContext.current ?: return remember(component) { component.defaultStyle }
        val target = key(context.evaluator, context.variables, component) {
            val updates = remember(context.subscriptions, component) {
                context.subscriptions.state(component)
            }
            val style by updates.collectAsStateWithLifecycle(initialValue = updates.value)
            style
        }
        val animator = context.animations.animatorFor(component)
        if (!context.animationConfig.enabled || animator == null) return target
        // The subscription resets on a theme/scope switch; the animator must not.
        return key(component, animator) { animator.animate(target, context.animationConfig) }
    }
}
