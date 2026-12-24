package dev.carmirror.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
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
    fun fullPhoneCompanionE2EFlowAcrossThemesLanguagesBookmarksAndRecreation() {
        // Ensure English is active at start (in case device was previously switched to Persian)
        composeRule.onNodeWithText("English").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Verify main sections
        composeRule.onNodeWithText("Android Auto Status").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Phone Screen Mirroring").performScrollTo().assertIsDisplayed()

        // Toggle modes and aspect ratio
        composeRule.onNodeWithText("Phone Mirror").performScrollTo().performClick()
        composeRule.onNode(hasText("Car Browser") and hasClickAction()).performScrollTo().performClick()
        composeRule.onNodeWithText("Fill").performScrollTo().performClick()
        composeRule.onNodeWithText("Fit").performScrollTo().performClick()

        // Add and open a custom bookmark
        composeRule.onNodeWithText("Open URL on car").performScrollTo().performTextInput("example.org")
        composeRule.onNodeWithContentDescription("Save bookmark").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Example").performScrollTo().assertIsDisplayed()

        // Toggle Light -> Dark -> System themes without crashing
        composeRule.onNodeWithText("Light").performScrollTo().performClick()
        composeRule.onNodeWithText("Dark").performScrollTo().performClick()
        composeRule.onNodeWithText("System").performScrollTo().performClick()

        // Switch to Persian (RTL) and verify localized UI renders cleanly
        composeRule.onNodeWithText("فارسی").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("وضعیت Android Auto").performScrollTo().assertIsDisplayed()

        // Switch back to English
        composeRule.onNodeWithText("English").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Android Auto Status").performScrollTo().assertIsDisplayed()

        // Recreate activity to verify configuration-change stability
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Android Auto Status").performScrollTo().assertIsDisplayed()
    }
}
