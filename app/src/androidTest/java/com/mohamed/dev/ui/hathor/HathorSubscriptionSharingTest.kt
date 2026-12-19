package com.mohamed.dev.ui.hathor

import androidx.compose.animation.core.LinearEasing
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mohamed.dev.hathor.components.ButtonProperties
import com.mohamed.dev.hathor.components.HathorComponents
import com.mohamed.dev.hathor.components.hathorComponentAnimations
import com.mohamed.dev.hathor.compose.HathorAnimationConfig
import com.mohamed.dev.hathor.compose.HathorAnimationRegistry
import com.mohamed.dev.hathor.compose.HathorStyleAnimator
import com.mohamed.dev.hathor.compose.HathorProvider
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.VariableId
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.core.hathorVariable
import com.mohamed.dev.hathor.core.reference
import com.mohamed.dev.hathor.core.themeProperty
import com.mohamed.dev.hathor.theme.theme
import com.mohamed.dev.hathor.variables.VariableStore
import com.mohamed.dev.hathor.variables.VariableValue
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HathorSubscriptionSharingTest {
    @get:Rule val composeRule = createComposeRule()

    @After
    fun restoreClockForActivityTeardown() {
        composeRule.mainClock.autoAdvance = true
    }

    private val baseColor = Color(0xFF6750A4)
    private val targetColor = Color(0xFFB3261E)
    private val accent = hathorVariable(
        VariableId<Color>("sharing.accent"),
        baseColor,
        TypeDescriptor.of(Color::class)
    )
    private val unrelated = hathorVariable(
        VariableId<Int>("sharing.unrelated"),
        0,
        TypeDescriptor.of(Int::class)
    )
    private val theme = theme(ThemeId("sharing.dynamic"), "Sharing dynamic") {
        set(ButtonProperties.Background, accent.reference())
    }
    private val registry = hathorRegistry {
        component(HathorComponents.Button)
        variable(accent)
        variable(unrelated)
    }
    private data class EvaluationStyle(val value: Int)
    private val evaluationProperty = themeProperty(
        PropertyId<Int>("sharing.evaluation"),
        TypeDescriptor.of(Int::class),
        0
    )
    private val evaluationVariable = hathorVariable(
        VariableId<Int>("sharing.evaluationVariable"),
        0,
        TypeDescriptor.of(Int::class)
    )
    private var evaluations = 0
    private val evaluationComponent = ComponentDescriptor(
        ComponentId("sharing.evaluationComponent"),
        setOf(evaluationProperty)
    ) {
        evaluations++
        EvaluationStyle(it.value(evaluationProperty))
    }
    private val evaluationTheme = theme(ThemeId("sharing.evaluationTheme"), "Evaluation") {
        set(evaluationProperty, evaluationVariable.reference())
    }
    private val evaluationRegistry = hathorRegistry {
        component(evaluationComponent)
        variable(evaluationVariable)
    }

    @Test
    fun repeated_consumers_share_one_style_evaluation() {
        evaluations = 0

        composeRule.setContent {
            HathorProvider(evaluationTheme, VariableStore(), evaluationRegistry) {
                EvaluationMarker()
                EvaluationMarker()
            }
        }

        composeRule.waitForIdle()
        // One direct initial evaluation and one shared observation initial emission.
        composeRule.runOnIdle { assertEquals(2, evaluations) }
    }

    @Test
    fun removing_last_consumer_stops_old_store_evaluation() {
        evaluations = 0
        val store = VariableStore()
        val visible = mutableStateOf(true)
        var latest = -1

        composeRule.setContent {
            HathorProvider(evaluationTheme, store, evaluationRegistry) {
                if (visible.value) {
                    EvaluationMarker { latest = it }
                    EvaluationMarker()
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { store.set(evaluationVariable, 1) }
        composeRule.waitUntil(5_000) { latest == 1 }

        composeRule.runOnIdle { visible.value = false }
        composeRule.waitForIdle()
        val afterRemoval = composeRule.runOnIdle { evaluations }

        composeRule.runOnIdle { store.set(evaluationVariable, 2) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { assertEquals(afterRemoval, evaluations) }

        composeRule.runOnIdle { visible.value = true }
        composeRule.waitUntil(5_000) { latest == 2 }
    }

    @Test
    fun replacing_scope_stops_old_store_evaluation() {
        evaluations = 0
        val oldStore = VariableStore()
        val currentStore = mutableStateOf(oldStore)
        var latest = -1

        composeRule.setContent {
            HathorProvider(evaluationTheme, currentStore.value, evaluationRegistry) {
                EvaluationMarker { latest = it }
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { oldStore.set(evaluationVariable, 1) }
        composeRule.waitUntil(5_000) { latest == 1 }

        composeRule.runOnIdle {
            currentStore.value = VariableStore(VariableValue(evaluationVariable, 2))
        }
        composeRule.waitUntil(5_000) { latest == 2 }
        composeRule.waitForIdle()
        val afterReplacement = composeRule.runOnIdle { evaluations }

        composeRule.runOnIdle { oldStore.set(evaluationVariable, 3) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { assertEquals(afterReplacement, evaluations) }

        composeRule.runOnIdle { currentStore.value.set(evaluationVariable, 4) }
        composeRule.waitUntil(5_000) { latest == 4 }
        composeRule.runOnIdle { assertEquals(afterReplacement + 1, evaluations) }
    }

    @Test
    fun shared_style_updates_both_consumers() {
        val store = VariableStore()
        var first = Color.Unspecified
        var second = Color.Unspecified

        composeRule.setContent {
            HathorProvider(theme, store, registry) {
                Marker("first") { first = it }
                Marker("second") { second = it }
            }
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle { store.set(accent, targetColor) }
        composeRule.waitUntil(5_000) { first == targetColor && second == targetColor }
    }

    @Test
    fun unrelated_variable_update_does_not_recompose_repeated_consumers() {
        val store = VariableStore()
        var firstCompositions = 0
        var secondCompositions = 0

        composeRule.setContent {
            HathorProvider(theme, store, registry) {
                Marker("first") { firstCompositions++ }
                Marker("second") { secondCompositions++ }
            }
        }
        composeRule.waitForIdle()
        val initial = composeRule.runOnIdle { firstCompositions to secondCompositions }

        composeRule.runOnIdle { store.set(unrelated, 1) }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertEquals(initial.first, firstCompositions)
            assertEquals(initial.second, secondCompositions)
        }
    }

    @Test
    fun provider_scope_replacement_uses_the_new_style() {
        val currentStore = mutableStateOf(VariableStore())
        var first = Color.Unspecified
        var second = Color.Unspecified

        composeRule.setContent {
            HathorProvider(theme, currentStore.value, registry) {
                Marker("first") { first = it }
                Marker("second") { second = it }
            }
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            currentStore.value = VariableStore(VariableValue(accent, targetColor))
        }
        composeRule.waitUntil(5_000) { first == targetColor && second == targetColor }
    }

    @Test
    fun repeated_consumers_keep_animation_transitions() {
        val store = VariableStore()
        var first = Color.Unspecified
        var second = Color.Unspecified
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            HathorProvider(
                theme = theme,
                variables = store,
                registry = registry,
                animationConfig = HathorAnimationConfig(durationMillis = 100, easing = LinearEasing),
                animations = hathorComponentAnimations()
            ) {
                Marker("first") { first = it }
                Marker("second") { second = it }
            }
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle { store.set(accent, targetColor) }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(50)
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertTrue(first != baseColor && first != targetColor)
            assertTrue(second != baseColor && second != targetColor)
        }

        composeRule.mainClock.advanceTimeBy(100)
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(targetColor, first)
            assertEquals(targetColor, second)
        }
    }

    @Test
    fun repeated_consumers_keep_separate_animation_state() {
        val identities = mutableSetOf<Any>()
        val store = VariableStore()
        var first = Color.Unspecified
        var second = Color.Unspecified
        val animations = HathorAnimationRegistry.Builder()
            .register(HathorComponents.Button, HathorStyleAnimator { target, _ ->
                val identity = remember { Any() }
                SideEffect { identities += identity }
                target
            })
            .build()

        composeRule.setContent {
            HathorProvider(
                theme = theme,
                variables = store,
                registry = registry,
                animations = animations
            ) {
                Marker("first") { first = it }
                Marker("second") { second = it }
            }
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle { assertEquals(2, identities.size) }

        composeRule.runOnIdle { store.set(accent, targetColor) }
        composeRule.waitUntil(5_000) { first == targetColor && second == targetColor }
        composeRule.runOnIdle { assertEquals(2, identities.size) }
    }

    @Composable
    private fun Marker(label: String, onBackground: (Color) -> Unit = {}) {
        val style = HathorTheme.style(HathorComponents.Button)
        SideEffect { onBackground(style.background) }
        Text("$label:${style.background}")
    }

    @Composable
    private fun EvaluationMarker(onValue: (Int) -> Unit = {}) {
        val style = HathorTheme.style(evaluationComponent)
        SideEffect { onValue(style.value) }
        Text("evaluation:${style.value}")
    }
}
