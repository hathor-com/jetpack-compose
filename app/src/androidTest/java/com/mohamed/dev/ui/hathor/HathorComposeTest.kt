package com.mohamed.dev.ui.hathor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mohamed.dev.hathor.components.ButtonProperties
import com.mohamed.dev.hathor.components.HathorButton
import com.mohamed.dev.hathor.components.HathorComponents
import com.mohamed.dev.hathor.compose.HathorProvider
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.TypeDescriptor
import com.mohamed.dev.hathor.core.VariableId
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.core.hathorVariable
import com.mohamed.dev.hathor.core.reference
import com.mohamed.dev.hathor.theme.composeThemes
import com.mohamed.dev.hathor.theme.theme
import com.mohamed.dev.hathor.variables.VariableStore
import com.mohamed.dev.hathor.variables.VariableValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HathorComposeTest {
    @get:Rule val composeRule = createComposeRule()
    private val cool = Color(0xFF6750A4)
    private val warm = Color(0xFFB3261E)
    private val accent = hathorVariable(VariableId<Color>("test.accent"), cool, TypeDescriptor.of(Color::class))
    private val unrelated = hathorVariable(VariableId<Int>("test.unrelated"), 0, TypeDescriptor.of(Int::class))
    private val definition = theme(ThemeId("test"), "Test") {
        set(ButtonProperties.Background, accent.reference())
    }
    private val registry = hathorRegistry {
        component(HathorComponents.Button)
        variable(accent)
        variable(unrelated)
    }

    @Test
    fun changing_variable_updates_its_actual_rendered_background() {
        val store = VariableStore()
        composeRule.setContent {
            MaterialTheme {
                HathorProvider(definition, store, registry) {
                    Column {
                        AccentLabel("accent")
                        HathorButton(
                            label = "Change",
                            onClick = { store.set(accent, warm) },
                            modifier = Modifier.size(240.dp, 64.dp).testTag("button")
                        )
                    }
                }
            }
        }

        assertBackground(cool)
        composeRule.runOnIdle { store.set(accent, warm) }
        waitForLabel("accent:warm")
        assertBackground(warm)
    }

    @Test
    fun composed_theme_resolves_through_provider() {
        val base = theme(ThemeId("compose.base"), "Compose base") {
            set(ButtonProperties.Background, cool)
        }
        val top = theme(ThemeId("compose.top"), "Compose top") {
            set(ButtonProperties.Background, warm)
        }
        val composed = composeThemes(ThemeId("compose.result"), "Compose result", base, top)

        composeRule.setContent {
            HathorProvider(composed, VariableStore(), registry) {
                AccentLabel("composed")
            }
        }

        composeRule.onNodeWithText("composed:warm").assertIsDisplayed()
    }

    @Test
    fun replacing_theme_and_variable_scope_updates_current_style() {
        val currentTheme = mutableStateOf(definition)
        val currentStore = mutableStateOf(VariableStore())
        val fixed = theme(ThemeId("fixed"), "Fixed") { set(ButtonProperties.Background, warm) }
        composeRule.setContent {
            HathorProvider(currentTheme.value, currentStore.value, registry) { AccentLabel("accent") }
        }
        composeRule.onNodeWithText("accent:cool").assertIsDisplayed()
        composeRule.runOnIdle { currentTheme.value = fixed }
        waitForLabel("accent:warm")
        composeRule.runOnIdle {
            currentTheme.value = definition
            currentStore.value = VariableStore(VariableValue(accent, warm))
        }
        waitForLabel("accent:warm")
        composeRule.runOnIdle { currentStore.value = VariableStore() }
        waitForLabel("accent:cool")
    }

    @Test
    fun nested_provider_keeps_its_explicit_variable_scope() {
        val outer = VariableStore()
        val inner = VariableStore(VariableValue(accent, warm))
        composeRule.setContent {
            Column {
                HathorProvider(definition, outer, registry) {
                    AccentLabel("outer")
                    HathorProvider(definition, inner, registry) { AccentLabel("inner") }
                }
            }
        }
        composeRule.onNodeWithText("outer:cool").assertIsDisplayed()
        composeRule.onNodeWithText("inner:warm").assertIsDisplayed()
        composeRule.runOnIdle { outer.set(accent, warm) }
        waitForLabel("outer:warm")
        composeRule.runOnIdle { inner.set(accent, cool) }
        waitForLabel("inner:cool")
        composeRule.onNodeWithText("outer:warm").assertIsDisplayed()
    }

    @Test
    fun unrelated_variable_update_does_not_recompose_style_consumer() {
        val store = VariableStore()
        var compositions = 0
        composeRule.setContent {
            HathorProvider(definition, store, registry) {
                val style = HathorTheme.style(HathorComponents.Button)
                SideEffect { compositions++ }
                Text(if (style.background == cool) "cool" else "warm")
            }
        }
        composeRule.waitForIdle()
        val before = composeRule.runOnIdle { compositions }
        composeRule.runOnIdle { store.set(unrelated, 8) }
        // Flush the main loop twice so the lifecycle-aware Flow collector processes the update.
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals(before, compositions) }
        composeRule.runOnIdle { store.set(accent, warm) }
        waitForLabel("warm")
    }

    @Test
    fun component_defaults_work_without_provider_and_disabled_state_remains_accessible() {
        composeRule.setContent {
            MaterialTheme {
                Column {
                    AccentLabel("default")
                    HathorButton("Disabled", onClick = { error("Disabled click") }, enabled = false)
                }
            }
        }
        composeRule.onNodeWithText("default:cool").assertIsDisplayed()
        composeRule.onNodeWithText("Disabled").assertIsNotEnabled()
    }

    @Test
    fun boxed_compose_color_is_checked_at_runtime_boundary() {
        assertEquals(cool, ButtonProperties.Background.requireValue(cool))
        assertThrows(IllegalArgumentException::class.java) { ButtonProperties.Background.requireValue(12.dp) }
    }

    @Composable
    private fun AccentLabel(prefix: String) {
        val style = HathorTheme.style(HathorComponents.Button)
        Text("$prefix:${if (style.background == cool) "cool" else "warm"}")
    }

    private fun waitForLabel(label: String) {
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(hasText(label)).fetchSemanticsNodes().isNotEmpty() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(label).assertIsDisplayed()
    }

    private fun assertBackground(expected: Color) {
        val image = composeRule.onNodeWithTag("button").captureToImage()
        // Wide button, away from its rounded edge, label, and antialiasing.
        val actual = image.toPixelMap()[image.width / 4, image.height / 2].toArgb()
        val expectedArgb = expected.toArgb()
        val redDifference = kotlin.math.abs((actual shr 16 and 0xFF) - (expectedArgb shr 16 and 0xFF))
        val greenDifference = kotlin.math.abs((actual shr 8 and 0xFF) - (expectedArgb shr 8 and 0xFF))
        val blueDifference = kotlin.math.abs((actual and 0xFF) - (expectedArgb and 0xFF))
        assertEquals(expectedArgb ushr 24, actual ushr 24)
        assertTrue("Rendered color $actual is not close to configured color $expectedArgb", maxOf(
            redDifference,
            greenDifference,
            blueDifference
        ) <= 12)
    }
}
