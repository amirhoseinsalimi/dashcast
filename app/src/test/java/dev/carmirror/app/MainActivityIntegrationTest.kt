package dev.carmirror.app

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
@Config(sdk = [35])
class MainActivityIntegrationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivityExercisesDriveAndSettingsTabsThemesAndLanguages() {
        val app = ApplicationProvider.getApplicationContext<CarMirrorApplication>()
        ShadowSettings.setCanDrawOverlays(true)
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        // Drive tab
        composeRule.onNodeWithText("Ready to connect").assertIsDisplayed()

        // URL input, bookmark save, and open
        composeRule.onNode(hasSetTextAction()).performScrollTo().performTextInput("example.com")
        composeRule.onNodeWithContentDescription("Save bookmark").performClick()
        composeRule.onNodeWithContentDescription("Open on Car").performClick()

        // Switch to Phone Mirror workspace & trigger Start Mirroring + Fit/Fill
        composeRule.onNodeWithText("Phone Mirror").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Fill").performScrollTo().performClick()
        composeRule.onNodeWithText("Fit").performScrollTo().performClick()
        composeRule.onNodeWithText("Start Mirroring").performScrollTo().performClick()

        // Switch to Settings tab
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.waitForIdle()

        // Category slot toggle
        composeRule.onNodeWithText("Navigation").performScrollTo().performClick()
        composeRule.onNodeWithText("Weather").performScrollTo().performClick()

        // Accessibility shortcut
        composeRule.onNodeWithText("Configure").performScrollTo().performClick()

        // Themes: Light -> Dark -> System
        composeRule.onNodeWithText("Light").performScrollTo().performClick()
        composeRule.onNodeWithText("Dark").performScrollTo().performClick()
        composeRule.onNodeWithText("System").performScrollTo().performClick()

        // Languages: Persian -> English
        composeRule.onNodeWithText("فارسی").performScrollTo().performClick()
        composeRule.onNodeWithText("English").performScrollTo().performClick()

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
    }
}
