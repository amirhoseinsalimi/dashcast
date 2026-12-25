package dev.carmirror.app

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
    fun fullPhoneCompanionE2EFlowAcrossTabsThemesLanguagesAndRecreation() {
        // Ensure English is selected via Settings tab if needed
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("English").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Switch to Drive tab
        composeRule.onNodeWithText("Drive").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Car Browser").assertIsDisplayed()
        composeRule.onNodeWithText("Phone Mirror").assertIsDisplayed()

        // Add bookmark in Browser workspace
        composeRule.onNode(hasSetTextAction()).performScrollTo().performTextInput("example.org")
        composeRule.onNodeWithContentDescription("Save bookmark").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Example").performScrollTo().assertIsDisplayed()

        // Switch to Phone Mirror workspace and toggle Fit/Fill
        composeRule.onNodeWithText("Phone Mirror").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Fill").performScrollTo().performClick()
        composeRule.onNodeWithText("Fit").performScrollTo().performClick()

        // Settings tab: toggle themes + switch Persian RTL -> English
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Light").performScrollTo().performClick()
        composeRule.onNodeWithText("Dark").performScrollTo().performClick()
        composeRule.onNodeWithText("System").performScrollTo().performClick()

        composeRule.onNodeWithText("فارسی").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("تنظیمات").assertIsDisplayed()

        composeRule.onNodeWithText("English").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()

        // Recreate activity to verify stability
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
    }
}
