package com.mohamed.dev.ui.hathor

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.mohamed.dev.hathor.components.CardProperties
import com.mohamed.dev.hathor.components.HathorCard
import com.mohamed.dev.hathor.components.HathorColumn
import com.mohamed.dev.hathor.components.HathorComponents
import com.mohamed.dev.hathor.components.HathorText
import com.mohamed.dev.hathor.components.HathorTextField
import com.mohamed.dev.hathor.components.TextFieldProperties
import com.mohamed.dev.hathor.components.TextProperties
import com.mohamed.dev.hathor.compose.HathorProvider
import com.mohamed.dev.hathor.compose.HathorTheme
import com.mohamed.dev.hathor.core.ThemeId
import com.mohamed.dev.hathor.core.constant
import com.mohamed.dev.hathor.core.hathorRegistry
import com.mohamed.dev.hathor.theme.theme
import com.mohamed.dev.hathor.variables.VariableStore
import org.junit.Rule
import org.junit.Test

class HathorComponentsTest {
    @get:Rule val composeRule = createComposeRule()
    private val accent = Color(0xFFB3261E)
    private val registry = hathorRegistry {
        component(HathorComponents.Text)
        component(HathorComponents.Card)
        component(HathorComponents.TextField)
        component(HathorComponents.Column)
    }
    private val themed = theme(ThemeId("components.test"), "Components test") {
        set(TextProperties.Color, constant(accent))
        set(CardProperties.Background, constant(accent))
        set(TextFieldProperties.ContainerColor, constant(accent))
    }

    @Test
    fun adapters_render_with_typed_theme_overrides_and_native_semantics() {
        composeRule.setContent {
            MaterialTheme {
                HathorProvider(themed, VariableStore(), registry) {
                    HathorColumn(modifier = Modifier.testTag("column")) {
                        HathorText("Themed text", Modifier.testTag("text"))
                        HathorCard(modifier = Modifier.size(160.dp).testTag("card")) {
                            HathorText("Card content")
                        }
                        HathorTextField(
                            value = "Ada",
                            onValueChange = {},
                            modifier = Modifier.fillMaxWidth().testTag("field"),
                            label = "Name",
                            singleLine = true
                        )
                        StyleMarker()
                    }
                }
            }
        }

        composeRule.onNodeWithTag("column").assertIsDisplayed()
        composeRule.onNodeWithTag("text").assertIsDisplayed()
        composeRule.onNodeWithTag("card").assertIsDisplayed()
        composeRule.onNodeWithTag("field").assertIsDisplayed()
        composeRule.onNodeWithText("Name").assertIsDisplayed()
        composeRule.onNodeWithText("Themed text").assertIsDisplayed()
        composeRule.onNodeWithText("text:red card:red field:red").assertTextEquals("text:red card:red field:red")
    }

    @Test
    fun adapters_use_defaults_without_a_provider() {
        composeRule.setContent {
            MaterialTheme {
                HathorColumn {
                    HathorText("Default text")
                    HathorCard {
                        HathorText("Default card")
                    }
                    HathorTextField(value = "", onValueChange = {}, label = "Default field")
                }
            }
        }

        composeRule.onNodeWithText("Default text").assertIsDisplayed()
        composeRule.onNodeWithText("Default card").assertIsDisplayed()
        composeRule.onNodeWithText("Default field").assertIsDisplayed()
    }

    @Composable
    private fun StyleMarker() {
        val text = HathorTheme.style(HathorComponents.Text)
        val card = HathorTheme.style(HathorComponents.Card)
        val field = HathorTheme.style(HathorComponents.TextField)
        androidx.compose.material3.Text(
            "text:${if (text.color == accent) "red" else "other"} " +
                "card:${if (card.background == accent) "red" else "other"} " +
                "field:${if (field.containerColor == accent) "red" else "other"}"
        )
    }
}
