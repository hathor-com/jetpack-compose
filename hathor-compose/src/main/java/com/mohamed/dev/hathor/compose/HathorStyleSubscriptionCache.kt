package com.mohamed.dev.hathor.compose

import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.engine.ThemeEvaluator
import com.mohamed.dev.hathor.variables.VariableStore
import java.util.IdentityHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

internal class HathorStyleSubscriptionCache(
    private val evaluator: ThemeEvaluator,
    private val variables: VariableStore,
    parentScope: CoroutineScope
) {
    private val scope = CoroutineScope(
        parentScope.coroutineContext.minusKey(Job) +
            SupervisorJob(parentScope.coroutineContext[Job])
    )
    private val states = IdentityHashMap<ComponentDescriptor<*>, StateFlow<*>>()
    private var closed = false

    fun <S : Any> state(component: ComponentDescriptor<S>): StateFlow<S> {
        synchronized(states) {
            check(!closed) { "The style subscription cache is closed." }
            @Suppress("UNCHECKED_CAST")
            return (states[component] ?: createState(component).also { states[component] = it }) as StateFlow<S>
        }
    }

    fun close() {
        synchronized(states) {
            if (closed) return
            closed = true
            states.clear()
        }
        scope.cancel()
    }

    private fun <S : Any> createState(component: ComponentDescriptor<S>): StateFlow<S> {
        val initial = evaluator.style(component, variables.snapshot)
        return evaluator.observe(component, variables).stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(),
            initialValue = initial
        )
    }
}
