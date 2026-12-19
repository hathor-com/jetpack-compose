package com.mohamed.dev.hathor.compose

import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.HathorRegistry
import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.core.themeProperty
import com.mohamed.dev.hathor.engine.ThemeEvaluator
import com.mohamed.dev.hathor.theme.theme
import com.mohamed.dev.hathor.variables.VariableStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HathorStyleSubscriptionCacheTest {
    private data class TestStyle(val value: Int)

    private val property = themeProperty(
        PropertyId<Int>("cache.value"),
        TypeDescriptor.of(Int::class),
        0
    )
    private val first = ComponentDescriptor(ComponentId("cache.first"), setOf(property)) {
        TestStyle(it.value(property))
    }
    private val second = ComponentDescriptor(ComponentId("cache.second"), setOf(property)) {
        TestStyle(it.value(property))
    }
    private val registry: HathorRegistry = hathorRegistry {
        component(first)
        component(second)
    }
    private val evaluator = ThemeEvaluator(theme(ThemeId("cache.theme"), "Cache"), registry)
    private val variables = VariableStore()

    private fun newCache(parentScope: CoroutineScope): HathorStyleSubscriptionCache =
        HathorStyleSubscriptionCache(evaluator, variables, parentScope)

    @Test
    fun repeated_requests_return_same_state_flow() {
        val parentJob = SupervisorJob()
        val cache = newCache(CoroutineScope(parentJob + Dispatchers.Unconfined))

        val firstState = cache.state(first)
        val secondRequest = cache.state(first)

        assertSame(firstState, secondRequest)
        cache.close()
        parentJob.cancel()
    }

    @Test
    fun different_components_get_distinct_state_flows() {
        val parentJob = SupervisorJob()
        val cache = newCache(CoroutineScope(parentJob + Dispatchers.Unconfined))

        val firstState: StateFlow<TestStyle> = cache.state(first)
        val secondState: StateFlow<TestStyle> = cache.state(second)

        assertNotSame(firstState, secondState)
        cache.close()
        parentJob.cancel()
    }

    @Test
    fun close_cancels_child_scope() {
        val parentJob = SupervisorJob()
        val cache = newCache(CoroutineScope(parentJob + Dispatchers.Unconfined))
        cache.state(first)

        assertTrue(parentJob.children.any { it.isActive })

        cache.close()

        assertFalse(parentJob.children.any { it.isActive })
        parentJob.cancel()
    }
}
