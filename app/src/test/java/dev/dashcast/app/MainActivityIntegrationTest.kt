package dev.dashcast.app

import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 35])
class MainActivityIntegrationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivityExercisesHomeSheetsSettingsSetupThemesAndLanguages() {
        val app = ApplicationProvider.getApplicationContext<DashCastApplication>()
        ShadowSettings.setCanDrawOverlays(true)
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        // Home screen
        composeRule.onNodeWithText("Plug into your car").assertIsDisplayed()

        // Open site sheet -> pin and open URL
        composeRule.onNodeWithText("Add site").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).performTextInput("example.com")
        composeRule.onNodeWithText("Open in car").performClick()
        composeRule.waitForIdle()

        // Switch to Phone Mirror -> toggle Fit/Fill & Start mirroring
        composeRule.onNodeWithText("Phone Mirror").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Fill").performScrollTo().performClick()
        composeRule.onNodeWithText("Fit").performScrollTo().performClick()
        composeRule.onNodeWithText("Start mirroring").performScrollTo().performClick()

        // Navigate to Settings
        composeRule.onNodeWithContentDescription("Settings").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Category slot toggle
        composeRule.onNodeWithText("Navigation").performScrollTo().performClick()
        composeRule.onNodeWithText("Weather (recommended)").performScrollTo().performClick()

        // Themes: Light -> Dark -> System
        composeRule.onNodeWithText("Light").performScrollTo().performClick()
        composeRule.onNodeWithText("Dark").performScrollTo().performClick()
        composeRule.onNodeWithText("System").performScrollTo().performClick()

        // Setup and help
        composeRule.onNodeWithText("Setup and help").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Open Android Auto settings").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()

        // Language picker: Persian -> English
        composeRule.onNodeWithText("Language").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("فارسی").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
    }
}
