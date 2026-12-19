package com.mohamed.dev.ui.hathor

import androidx.compose.animation.core.LinearEasing
import androidx.compose.material3.Text
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mohamed.dev.hathor.components.ButtonProperties
import com.mohamed.dev.hathor.components.HathorComponents
import com.mohamed.dev.hathor.components.hathorComponentAnimations
import com.mohamed.dev.hathor.compose.HathorAnimationConfig
import com.mohamed.dev.hathor.compose.HathorAnimationRegistry
import com.mohamed.dev.hathor.compose.HathorProvider
import com.mohamed.dev.hathor.compose.HathorResponsiveTheme
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.compose.HathorThemeVariant
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.constant
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.theme.theme
import com.mohamed.dev.hathor.variables.VariableStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HathorResponsiveThemeTest {
    @get:Rule val composeRule = createComposeRule()

    @After
    fun restoreClockForActivityTeardown() {
        composeRule.mainClock.autoAdvance = true
    }

    private val baseColor = Color(0xFF6750A4)
    private val mediumColor = Color(0xFFB3261E)
    private val wideColor = Color(0xFF006A6A)
    private val base = theme(ThemeId("responsive.compose.base"), "Responsive base") {
        set(ButtonProperties.Background, constant(baseColor))
    }
    private val medium = theme(ThemeId("responsive.compose.medium"), "Responsive medium") {
        set(ButtonProperties.Background, constant(mediumColor))
    }
    private val wide = theme(ThemeId("responsive.compose.wide"), "Responsive wide") {
        set(ButtonProperties.Background, constant(wideColor))
    }
    private val responsive = HathorResponsiveTheme(
        base = base,
        variants = listOf(
            HathorThemeVariant(840.dp, wide),
            HathorThemeVariant(600.dp, medium)
        )
    )
    private val registry = hathorRegistry { component(HathorComponents.Button) }
    private var latestBackground = Color.Unspecified

    private fun render(
        width: MutableState<Dp>,
        animationConfig: HathorAnimationConfig = HathorAnimationConfig(enabled = false),
        animations: HathorAnimationRegistry = HathorAnimationRegistry.empty()
    ) {
        composeRule.setContent {
            HathorProvider(
                responsiveTheme = responsive,
                width = width.value,
                variables = VariableStore(),
                registry = registry,
                animationConfig = animationConfig,
                animations = animations
            ) {
                val style = HathorTheme.style(HathorComponents.Button)
                SideEffect { latestBackground = style.background }
                Text("responsive")
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun responsive_provider_uses_base_below_first_threshold() {
        render(mutableStateOf(400.dp))

        composeRule.runOnIdle { assertEquals(baseColor, latestBackground) }
    }

    @Test
    fun responsive_provider_switches_to_matching_variant() {
        val width = mutableStateOf(400.dp)
        render(width)

        composeRule.runOnIdle { width.value = 600.dp }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals(mediumColor, latestBackground) }

        composeRule.runOnIdle { width.value = 840.dp }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals(wideColor, latestBackground) }
    }

    @Test
    fun width_inside_same_variant_keeps_selected_style() {
        val width = mutableStateOf(600.dp)
        render(width)
        composeRule.runOnIdle { assertEquals(mediumColor, latestBackground) }

        composeRule.runOnIdle { width.value = 700.dp }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals(mediumColor, latestBackground) }
    }

    @Test
    fun responsive_provider_switches_and_animates_selected_theme() {
        val width = mutableStateOf(400.dp)
        val config = HathorAnimationConfig(durationMillis = 100, easing = LinearEasing)
        val animations = hathorComponentAnimations()
        composeRule.mainClock.autoAdvance = false
        render(width, config, animations)
        composeRule.runOnIdle { assertEquals(baseColor, latestBackground) }

        composeRule.runOnIdle { width.value = 600.dp }
        composeRule.mainClock.advanceTimeBy(50)
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertTrue(latestBackground != baseColor && latestBackground != mediumColor)
        }

        composeRule.mainClock.advanceTimeBy(100)
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals(mediumColor, latestBackground) }
    }
}
