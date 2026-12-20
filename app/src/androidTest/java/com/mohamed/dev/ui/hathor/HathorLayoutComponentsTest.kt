package com.mohamed.dev.ui.hathor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box as LayoutBox
import androidx.compose.foundation.layout.Column as LayoutColumn
import androidx.compose.foundation.layout.Row as LayoutRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mohamed.dev.hathor.components.BoxProperties
import com.mohamed.dev.hathor.components.HathorBox
import com.mohamed.dev.hathor.components.HathorComponents
import com.mohamed.dev.hathor.components.HathorRow
import com.mohamed.dev.hathor.components.HathorSpacer
import com.mohamed.dev.hathor.components.RowProperties
import com.mohamed.dev.hathor.components.SpacerStyle
import com.mohamed.dev.hathor.components.SpacerProperties
import com.mohamed.dev.hathor.compose.HathorProvider
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.constant
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.theme.theme
import com.mohamed.dev.hathor.variables.VariableStore
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test

class HathorLayoutComponentsTest {
    @get:Rule val composeRule = createComposeRule()

    private val registry = hathorRegistry {
        component(HathorComponents.Row)
        component(HathorComponents.Box)
        component(HathorComponents.Spacer)
    }
    private val themed = theme(ThemeId("layout.test"), "Layout test") {
        set(RowProperties.HorizontalArrangement, constant(Arrangement.SpaceBetween))
        set(RowProperties.VerticalAlignment, constant(Alignment.Bottom))
        set(BoxProperties.ContentAlignment, constant(Alignment.BottomEnd))
        set(SpacerProperties.Width, constant(24.dp))
        set(SpacerProperties.Height, constant(12.dp))
    }

    @Test
    fun row_uses_themed_arrangement_and_vertical_alignment() {
        composeRule.setContent {
            MaterialTheme {
                HathorProvider(themed, VariableStore(), registry) {
                    HathorRow(modifier = Modifier.size(200.dp, 80.dp)) {
                        LayoutBox(Modifier.size(20.dp).testTag("row-first"))
                        LayoutBox(Modifier.size(20.dp).testTag("row-second"))
                    }
                }
            }
        }

        composeRule.onNodeWithTag("row-first")
            .assertLeftPositionInRootIsEqualTo(0.dp)
            .assertTopPositionInRootIsEqualTo(60.dp)
        composeRule.onNodeWithTag("row-second")
            .assertLeftPositionInRootIsEqualTo(180.dp)
            .assertTopPositionInRootIsEqualTo(60.dp)
    }

    @Test
    fun box_uses_themed_content_alignment() {
        composeRule.setContent {
            MaterialTheme {
                HathorProvider(themed, VariableStore(), registry) {
                    HathorBox(modifier = Modifier.size(100.dp, 80.dp)) {
                        LayoutBox(Modifier.size(20.dp).testTag("box-child"))
                    }
                }
            }
        }

        composeRule.onNodeWithTag("box-child")
            .assertLeftPositionInRootIsEqualTo(80.dp)
            .assertTopPositionInRootIsEqualTo(60.dp)
    }

    @Test
    fun spacer_uses_themed_dimensions_and_caller_weight() {
        composeRule.setContent {
            MaterialTheme {
                HathorProvider(themed, VariableStore(), registry) {
                    LayoutColumn {
                        HathorSpacer(Modifier.testTag("themed-spacer"))
                        HathorSpacer(Modifier.size(40.dp).testTag("caller-sized-spacer"))
                        LayoutRow(modifier = Modifier.width(200.dp).height(20.dp)) {
                            HathorSpacer(Modifier.weight(1f).testTag("weighted-spacer"))
                            LayoutBox(Modifier.size(20.dp).testTag("weight-anchor"))
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithTag("themed-spacer")
            .assertWidthIsEqualTo(24.dp)
            .assertHeightIsEqualTo(12.dp)
        composeRule.onNodeWithTag("caller-sized-spacer")
            .assertWidthIsEqualTo(40.dp)
            .assertHeightIsEqualTo(40.dp)
        composeRule.onNodeWithTag("weighted-spacer")
            .assertWidthIsEqualTo(180.dp)
            .assertHeightIsEqualTo(12.dp)
    }

    @Test
    fun adapters_use_compose_defaults() {
        composeRule.setContent {
            MaterialTheme {
                val row = HathorTheme.style(HathorComponents.Row)
                val box = HathorTheme.style(HathorComponents.Box)
                val spacer = HathorTheme.style(HathorComponents.Spacer)
                Text(
                    if (
                        row.horizontalArrangement == Arrangement.Start &&
                        row.verticalAlignment == Alignment.Top &&
                        box.contentAlignment == Alignment.TopStart &&
                        spacer.width == 0.dp && spacer.height == 0.dp
                    ) "layout defaults" else "wrong defaults"
                )
            }
        }

        composeRule.onNodeWithText("layout defaults").assertTextEquals("layout defaults")
    }

    @Test
    fun spacer_style_rejects_invalid_dimensions() {
        listOf(
            -1.dp to 0.dp,
            0.dp to -1.dp,
            Dp.Unspecified to 0.dp,
            0.dp to Dp.Unspecified,
            Dp(Float.NaN) to 0.dp,
            0.dp to Dp(Float.POSITIVE_INFINITY)
        ).forEach { (width, height) ->
            assertThrows(IllegalArgumentException::class.java) { SpacerStyle(width, height) }
        }
    }
}
