package dev.dashcast.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityE2ETest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun fullPhoneCompanionE2EFlowAcrossHomeSettingsSetupThemesLanguagesAndRecreation() {
        // Home: check mode switcher
        composeRule.onNodeWithText("Car Browser").assertIsDisplayed()
        composeRule.onNodeWithText("Phone Mirror").assertIsDisplayed()

        // Add pinned site via sheet
        composeRule.onNodeWithText("Add site").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).performTextInput("example.org")
        composeRule.onNodeWithText("Open in car").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Example").performScrollTo().assertIsDisplayed()

        // Switch to Phone Mirror and toggle Fit/Fill
        composeRule.onNodeWithText("Phone Mirror").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Fill").performScrollTo().performClick()
        composeRule.onNodeWithText("Fit").performScrollTo().performClick()

        // Navigate to Settings: toggle themes + Setup and help + Persian RTL -> English
        composeRule.onNodeWithContentDescription("Settings").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Light").performScrollTo().performClick()
        composeRule.onNodeWithText("Dark").performScrollTo().performClick()
        composeRule.onNodeWithText("System").performScrollTo().performClick()

        composeRule.onNodeWithText("Setup and help").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Set up Android Auto").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Language").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("فارسی").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("تنظیمات").assertIsDisplayed()

        composeRule.onNodeWithText("زبان").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("English (US)").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()

        // Recreate activity to verify stability
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
    }
}
