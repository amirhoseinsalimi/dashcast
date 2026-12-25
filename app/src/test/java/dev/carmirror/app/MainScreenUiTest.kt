package dev.carmirror.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import dev.carmirror.app.data.AppPreferences
import dev.carmirror.app.data.AspectMode
import dev.carmirror.app.data.Bookmark
import dev.carmirror.app.data.CarCategorySlot
import dev.carmirror.app.data.CarConnectionState
import dev.carmirror.app.data.CarMode
import dev.carmirror.app.data.MirrorState
import dev.carmirror.app.data.ThemeMode
import dev.carmirror.app.ui.AppLanguage
import dev.carmirror.app.ui.MainScreen
import dev.carmirror.app.ui.theme.CarMirrorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MainScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun driveAndSettingsTabsExerciseBrowserMirrorAndAllPreferences() {
        var modeState by mutableStateOf(CarMode.BROWSER)
        var startMirrorClicked = false
        var selectedAspect: AspectMode? = null
        var requestedOverlay = false
        var openedAccessibility = false
        var openedUrl: String? = null
        var addedBookmark: Bookmark? = null
        var removedBookmarkUrl: String? = null
        var selectedTheme: ThemeMode? = null
        var selectedSlot: CarCategorySlot? = null
        var selectedLanguage: AppLanguage? = null

        composeRule.setContent {
            CarMirrorTheme(themeMode = ThemeMode.LIGHT) {
                MainScreen(
                    connectionState = CarConnectionState.DISCONNECTED,
                    activeMode = modeState,
                    mirrorState = MirrorState.STOPPED,
                    aspectMode = AspectMode.FIT,
                    keepAwakeDimEnabled = true,
                    hasOverlayPermission = false,
                    isAccessibilityEnabled = false,
                    currentUrl = AppPreferences.DEFAULT_HOME_URL,
                    bookmarks = AppPreferences.DEFAULT_BOOKMARKS,
                    themeMode = ThemeMode.LIGHT,
                    categorySlot = CarCategorySlot.WEATHER,
                    currentLanguage = AppLanguage.ENGLISH,
                    onModeSelected = { modeState = it },
                    onStartMirroring = { startMirrorClicked = true },
                    onStopMirroring = {},
                    onAspectModeSelected = { selectedAspect = it },
                    onKeepAwakeDimChanged = {},
                    onRequestOverlayPermission = { requestedOverlay = true },
                    onOpenAccessibilitySettings = { openedAccessibility = true },
                    onOpenUrlOnCar = { openedUrl = it },
                    onAddBookmark = { addedBookmark = it },
                    onRemoveBookmark = { removedBookmarkUrl = it },
                    onThemeModeSelected = { selectedTheme = it },
                    onCategorySlotSelected = { selectedSlot = it },
                    onLanguageSelected = { selectedLanguage = it }
                )
            }
        }

        // Drive tab: Disconnected + Browser workspace
        composeRule.onNodeWithText("Ready to connect").assertIsDisplayed()

        // Tap pinned bookmark -> opens directly
        composeRule.onNodeWithText("Google").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("https://www.google.com", openedUrl)

        // Toggle Edit bookmarks -> remove first bookmark -> Done
        composeRule.onNodeWithText("Edit").performScrollTo().performClick()
        composeRule.onAllNodesWithContentDescription("Remove bookmark")[0].performClick()
        assertEquals("https://m.youtube.com", removedBookmarkUrl)
        composeRule.onNodeWithText("Done").performClick()

        // Pill URL input -> save bookmark & open on car
        composeRule.onNode(hasSetTextAction()).performScrollTo().performTextInput("example.com")
        composeRule.onNodeWithContentDescription("Save bookmark").performClick()
        assertEquals("https://example.com", addedBookmark?.url)
        composeRule.onNodeWithContentDescription("Open on Car").performClick()
        assertEquals("example.com", openedUrl)

        // Switch to Phone Mirror tile -> contextual Mirror workspace appears
        composeRule.onNodeWithText("Phone Mirror").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Start Mirroring").performScrollTo().performClick()
        assertTrue(startMirrorClicked)

        composeRule.onNodeWithText("Fill").performScrollTo().performClick()
        assertEquals(AspectMode.FILL, selectedAspect)

        composeRule.onNodeWithText("Enable OLED Dim").performScrollTo().performClick()
        assertTrue(requestedOverlay)

        composeRule.onNodeWithText("Enable Car Touch").performScrollTo().performClick()
        assertTrue(openedAccessibility)

        // Switch to Settings tab
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Navigation").performScrollTo().performClick()
        assertEquals(CarCategorySlot.NAVIGATION, selectedSlot)

        composeRule.onNodeWithText("Grant Overlay Permission").performScrollTo().performClick()
        composeRule.onNodeWithText("Configure").performScrollTo().performClick()

        composeRule.onNodeWithText("Dark").performScrollTo().performClick()
        assertEquals(ThemeMode.DARK, selectedTheme)

        composeRule.onNodeWithText("فارسی").performScrollTo().performClick()
        assertEquals(AppLanguage.PERSIAN, selectedLanguage)
    }

    @Test
    fun activeMirrorAndConnectedUnlockedStatesRenderInDarkTheme() {
        var stopMirrorClicked = false
        var keepAwakeToggled: Boolean? = null

        composeRule.setContent {
            CarMirrorTheme(themeMode = ThemeMode.DARK) {
                MainScreen(
                    connectionState = CarConnectionState.CONNECTED_ACTIVE,
                    activeMode = CarMode.MIRROR,
                    mirrorState = MirrorState.ACTIVE,
                    aspectMode = AspectMode.FILL,
                    keepAwakeDimEnabled = true,
                    hasOverlayPermission = true,
                    isAccessibilityEnabled = true,
                    currentUrl = "https://m.youtube.com",
                    bookmarks = listOf(Bookmark("YouTube", "https://m.youtube.com")),
                    themeMode = ThemeMode.DARK,
                    categorySlot = CarCategorySlot.NAVIGATION,
                    currentLanguage = AppLanguage.ENGLISH,
                    onModeSelected = {},
                    onStartMirroring = {},
                    onStopMirroring = { stopMirrorClicked = true },
                    onAspectModeSelected = {},
                    onKeepAwakeDimChanged = { keepAwakeToggled = it },
                    onRequestOverlayPermission = {},
                    onOpenAccessibilitySettings = {},
                    onOpenUrlOnCar = {},
                    onAddBookmark = {},
                    onRemoveBookmark = {},
                    onThemeModeSelected = {},
                    onCategorySlotSelected = {},
                    onLanguageSelected = {}
                )
            }
        }

        composeRule.onNodeWithText("Connected • Active").assertIsDisplayed()
        composeRule.onNodeWithText("Mirroring live to car").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Stop Mirroring").performScrollTo().performClick()
        assertTrue(stopMirrorClicked)

        composeRule.onNodeWithText("OLED Dim On").performScrollTo().performClick()
        assertEquals(false, keepAwakeToggled)
        composeRule.onNodeWithText("Car Touch On").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun lockedMirrorAndConnectedLockedStatesRenderInSystemTheme() {
        composeRule.setContent {
            CarMirrorTheme(themeMode = ThemeMode.SYSTEM) {
                MainScreen(
                    connectionState = CarConnectionState.CONNECTED_LOCKED,
                    activeMode = CarMode.MIRROR,
                    mirrorState = MirrorState.STOPPED_BY_LOCK,
                    aspectMode = AspectMode.FIT,
                    keepAwakeDimEnabled = false,
                    hasOverlayPermission = true,
                    isAccessibilityEnabled = false,
                    currentUrl = "https://m.youtube.com",
                    bookmarks = AppPreferences.DEFAULT_BOOKMARKS,
                    themeMode = ThemeMode.SYSTEM,
                    categorySlot = CarCategorySlot.WEATHER,
                    currentLanguage = AppLanguage.ENGLISH,
                    onModeSelected = {},
                    onStartMirroring = {},
                    onStopMirroring = {},
                    onAspectModeSelected = {},
                    onKeepAwakeDimChanged = {},
                    onRequestOverlayPermission = {},
                    onOpenAccessibilitySettings = {},
                    onOpenUrlOnCar = {},
                    onAddBookmark = {},
                    onRemoveBookmark = {},
                    onThemeModeSelected = {},
                    onCategorySlotSelected = {},
                    onLanguageSelected = {}
                )
            }
        }

        composeRule.onNodeWithText("Connected • Confirm on car display").assertIsDisplayed()
        composeRule.onNodeWithText("Paused — phone was locked").performScrollTo().assertIsDisplayed()
    }
}
