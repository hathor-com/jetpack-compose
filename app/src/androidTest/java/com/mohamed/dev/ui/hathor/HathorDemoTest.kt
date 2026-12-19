package com.mohamed.dev.ui.hathor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

/** Launches the actual example activity, including its top-level declaration initialization. */
class HathorDemoTest {
    @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun example_launches_and_button_changes_accent() {
        composeRule.onNodeWithText("Hathor typed theme slice").assertIsDisplayed()
        composeRule.onNodeWithText("Accent: Violet").assertIsDisplayed()
        composeRule.onNodeWithText("Change accent").performClick()
        composeRule.onNodeWithText("Accent: Crimson").assertIsDisplayed()
        composeRule.onNodeWithText("Change accent").performClick()
        composeRule.onNodeWithText("Accent: Violet").assertIsDisplayed()
    }
}
