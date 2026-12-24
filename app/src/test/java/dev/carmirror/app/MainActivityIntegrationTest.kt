package dev.carmirror.app

import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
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
    fun mainActivityExercisesAllSettingsMirrorFlowThemesAndLanguages() {
        val app = ApplicationProvider.getApplicationContext<CarMirrorApplication>()
        ShadowSettings.setCanDrawOverlays(true)
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        composeRule.onNodeWithText("Android Auto Status").performScrollTo().assertIsDisplayed()

        // Mode & Aspect
        composeRule.onNodeWithText("Phone Mirror").performScrollTo().performClick()
        composeRule.onNode(hasText("Car Browser") and hasClickAction()).performScrollTo().performClick()
        composeRule.onNodeWithText("Fill").performScrollTo().performClick()
        composeRule.onNodeWithText("Fit").performScrollTo().performClick()

        // Mirror start flow (launches MirrorConsentActivity) & Accessibility / Overlay actions
        composeRule.onNodeWithText("Start Mirroring").performScrollTo().performClick()
        composeRule.onNodeWithText("Settings").performScrollTo().performClick()

        // URL input, bookmark save, and open
        composeRule.onNodeWithText("Open URL on car").performScrollTo().performTextInput("example.com")
        composeRule.onNodeWithContentDescription("Save bookmark").performClick()
        composeRule.onNodeWithText("Open on Car").performScrollTo().performClick()

        // Category slot toggle
        composeRule.onNodeWithText("Navigation").performScrollTo().performClick()
        composeRule.onNodeWithText("Weather").performScrollTo().performClick()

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
