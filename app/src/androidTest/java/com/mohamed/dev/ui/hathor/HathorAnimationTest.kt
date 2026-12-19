package com.mohamed.dev.ui.hathor

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mohamed.dev.hathor.components.ButtonProperties
import com.mohamed.dev.hathor.components.HathorComponents
import com.mohamed.dev.hathor.components.hathorComponentAnimations
import com.mohamed.dev.hathor.compose.HathorAnimationConfig
import com.mohamed.dev.hathor.compose.HathorAnimationRegistry
import com.mohamed.dev.hathor.compose.HathorProvider
import com.mohamed.dev.hathor.compose.HathorStyleAnimator
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.core.ComponentDescriptor
import com.mohamed.dev.hathor.core.ComponentId
import com.mohamed.dev.hathor.core.PropertyId
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.VariableId
import com.mohamed.dev.hathor.core.constant
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.core.hathorVariable
import com.mohamed.dev.hathor.core.reference
import com.mohamed.dev.hathor.core.themeProperty
import com.mohamed.dev.hathor.theme.theme
import com.mohamed.dev.hathor.variables.VariableStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HathorAnimationTest {
    @get:Rule val composeRule = createComposeRule()

    @After
    fun restoreClockForActivityTeardown() {
        composeRule.mainClock.autoAdvance = true
    }
    private data class TestStyle(val color: Color, val snapValue: Int)
    private val color = themeProperty(PropertyId<Color>("animation.color"), TypeDescriptor.of(Color::class), Color.Black)
    private val snap = themeProperty(PropertyId<Int>("animation.snap"), TypeDescriptor.of(Int::class), 0)
    private val component = ComponentDescriptor(ComponentId("animation.component"), setOf(color, snap)) {
        TestStyle(it.value(color), it.value(snap))
    }
    private val accent = hathorVariable(VariableId<Color>("animation.accent"), Color.Black, TypeDescriptor.of(Color::class))
    private val unrelated = hathorVariable(VariableId<Int>("animation.unrelated"), 0, TypeDescriptor.of(Int::class))
    private val registry = hathorRegistry { component(component); variable(accent); variable(unrelated) }
    private val black = theme(ThemeId("animation.black"), "Black") { set(color, Color.Black) }
    private val white = theme(ThemeId("animation.white"), "White") { set(color, Color.White); set(snap, 1) }
    private val dynamic = theme(ThemeId("animation.dynamic"), "Dynamic") { set(color, accent.reference()) }
    private val currentTheme = mutableStateOf(black)
    private val config = mutableStateOf(HathorAnimationConfig(durationMillis = 100, easing = LinearEasing))
    private val store = VariableStore()
    private var latest = TestStyle(Color.Black, 0)
    private var target = latest
    private var compositions = 0
    private val policies = HathorAnimationRegistry.Builder().register(component, HathorStyleAnimator { value, settings ->
        val animated = animateColorAsState(value.color, settings.spec(), label = "test color").value
        SideEffect { target = value }
        value.copy(color = animated)
    }).build()

    private fun render(animations: HathorAnimationRegistry = policies) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            HathorProvider(currentTheme.value, store, registry, config.value, animations) {
                val style = HathorTheme.style(component)
                SideEffect { latest = style; compositions++ }
                Text("${style.color}: ${style.snapValue}")
            }
        }
        composeRule.waitForIdle()
    }

    private fun assertColor(expected: Color) = composeRule.runOnIdle { assertEquals(expected, latest.color) }

    private fun awaitTarget(expected: Color) {
        repeat(20) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
            if (composeRule.runOnIdle { target.color == expected }) return
        }
        error("Policy did not receive target $expected")
    }

    private fun finish() {
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.waitForIdle()
    }

    @Test
    fun theme_switch_animates_between_typed_targets() {
        render()
        assertColor(Color.Black)
        composeRule.runOnIdle { currentTheme.value = white }
        awaitTarget(Color.White)
        composeRule.mainClock.advanceTimeBy(50)
        composeRule.runOnIdle {
            assertTrue(latest.color != Color.Black && latest.color != Color.White)
            assertEquals(1, latest.snapValue)
        }
        finish()
        assertColor(Color.White)
    }

    @Test
    fun variable_update_animates_dependency_target() {
        currentTheme.value = dynamic
        render()
        composeRule.runOnIdle { store.set(accent, Color.White) }
        awaitTarget(Color.White)
        composeRule.mainClock.advanceTimeBy(50)
        composeRule.runOnIdle { assertTrue(latest.color != Color.Black && latest.color != Color.White) }
        finish()
        assertColor(Color.White)
    }

    @Test
    fun unrelated_variable_does_not_start_animation() {
        currentTheme.value = dynamic
        render()
        val before = composeRule.runOnIdle { compositions }
        composeRule.runOnIdle { store.set(unrelated, 8) }
        finish()
        composeRule.runOnIdle { assertEquals(before, compositions) }
        assertColor(Color.Black)
    }

    @Test
    fun retargeting_active_animation_uses_current_value_as_start() {
        render()
        composeRule.runOnIdle { currentTheme.value = white }
        awaitTarget(Color.White)
        composeRule.mainClock.advanceTimeBy(32)
        val intermediate = composeRule.runOnIdle { latest.color }
        assertTrue(intermediate != Color.Black && intermediate != Color.White)
        composeRule.runOnIdle { currentTheme.value = black }
        awaitTarget(Color.Black)
        composeRule.runOnIdle { assertTrue(latest.color != Color.Black && latest.color != Color.White) }
        finish()
        assertColor(Color.Black)
    }

    @Test
    fun disabled_animation_returns_new_target_and_reenables_at_current_value() {
        render()
        composeRule.runOnIdle { config.value = config.value.copy(enabled = false); currentTheme.value = white }
        composeRule.mainClock.advanceTimeByFrame()
        assertColor(Color.White)
        composeRule.runOnIdle { config.value = config.value.copy(enabled = true) }
        composeRule.mainClock.advanceTimeByFrame()
        assertColor(Color.White)
    }

    @Test
    fun missing_policy_returns_new_target() {
        render(HathorAnimationRegistry.empty())
        composeRule.runOnIdle { currentTheme.value = white }
        composeRule.mainClock.advanceTimeByFrame()
        assertColor(Color.White)
    }

    @Test
    fun built_in_button_policy_animates_supported_colors_and_snaps_other_fields() {
        val oldColor = Color(0xFF6750A4)
        val newColor = Color(0xFFB3261E)
        val oldShape = RoundedCornerShape(4.dp)
        val newShape = RoundedCornerShape(20.dp)
        val oldTheme = theme(ThemeId("animation.button.old"), "Old button") {
            set(ButtonProperties.Background, constant(oldColor))
            set(ButtonProperties.Shape, constant(oldShape))
        }
        val newTheme = theme(ThemeId("animation.button.new"), "New button") {
            set(ButtonProperties.Background, constant(newColor))
            set(ButtonProperties.Shape, constant(newShape))
        }
        val current = mutableStateOf(oldTheme)
        val buttonRegistry = hathorRegistry { component(HathorComponents.Button) }
        val buttonConfig = HathorAnimationConfig(durationMillis = 300, easing = LinearEasing)
        var latest = HathorComponents.Button.defaultStyle
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val animations = remember { hathorComponentAnimations() }
            HathorProvider(
                theme = current.value,
                variables = VariableStore(),
                registry = buttonRegistry,
                animationConfig = buttonConfig,
                animations = animations
            ) {
                val style = HathorTheme.style(HathorComponents.Button)
                SideEffect { latest = style }
                Text("button")
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(oldColor, latest.background)
            assertEquals(oldShape, latest.shape)
        }

        composeRule.runOnIdle { current.value = newTheme }
        composeRule.mainClock.advanceTimeBy(150)
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertTrue(latest.background != oldColor && latest.background != newColor)
            assertEquals(newShape, latest.shape)
        }

        composeRule.mainClock.advanceTimeBy(200)
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals(newColor, latest.background) }
    }
}
