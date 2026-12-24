package dev.carmirror.app

import androidx.compose.ui.test.assertIsDisplayed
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
    fun mainScreenDisplaysDisconnectedStateAndHandlesAllUserInteractions() {
        var selectedMode: CarMode? = null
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
                    activeMode = CarMode.BROWSER,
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
                    onModeSelected = { selectedMode = it },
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

        composeRule.onNodeWithText("Not connected to Android Auto").assertIsDisplayed()

        composeRule.onNodeWithText("Phone Mirror").performScrollTo().performClick()
        assertEquals(CarMode.MIRROR, selectedMode)

        composeRule.onNodeWithText("Start Mirroring").performScrollTo().performClick()
        assertTrue(startMirrorClicked)

        composeRule.onNodeWithText("Fill").performScrollTo().performClick()
        assertEquals(AspectMode.FILL, selectedAspect)

        composeRule.onNodeWithText("Grant Overlay Permission").performScrollTo().performClick()
        assertTrue(requestedOverlay)

        composeRule.onNodeWithText("Settings").performScrollTo().performClick()
        assertTrue(openedAccessibility)

        composeRule.onNodeWithText("Google").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("https://www.google.com", openedUrl)

        composeRule.onAllNodesWithContentDescription("Remove bookmark", useUnmergedTree = true)[0]
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertEquals("https://m.youtube.com", removedBookmarkUrl)

        composeRule.onNodeWithText("Open URL on car").performScrollTo().performTextInput("example.com")
        composeRule.onNodeWithContentDescription("Save bookmark").performClick()
        assertEquals("https://example.com", addedBookmark?.url)

        composeRule.onNodeWithText("Open on Car").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("example.com", openedUrl)

        composeRule.onNodeWithText("Navigation").performScrollTo().performClick()
        assertEquals(CarCategorySlot.NAVIGATION, selectedSlot)

        composeRule.onNodeWithText("Dark").performScrollTo().performClick()
        assertEquals(ThemeMode.DARK, selectedTheme)

        composeRule.onNodeWithText("فارسی").performScrollTo().performClick()
        assertEquals(AppLanguage.PERSIAN, selectedLanguage)
    }

    @Test
    fun mainScreenDisplaysActiveMirrorAndConnectedUnlockedStatesInDarkTheme() {
        var stopMirrorClicked = false
        var keepAwakeToggled: Boolean? = null

        composeRule.setContent {
            CarMirrorTheme(themeMode = ThemeMode.DARK) {
                MainScreen(
                    connectionState = CarConnectionState.CONNECTED_ACTIVE,
                    activeMode = CarMode.BROWSER,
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
        composeRule.onNodeWithText("Mirroring active").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Stop Mirroring").performScrollTo().performClick()
        assertTrue(stopMirrorClicked)
        composeRule.onNodeWithText("Enabled — tap and scroll from your car display")
            .performScrollTo()
            .assertIsDisplayed()
        assertEquals(null, keepAwakeToggled)
    }

    @Test
    fun mainScreenDisplaysLockedMirrorAndConnectedLockedStatesInSystemTheme() {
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

        composeRule.onNodeWithText("Connected • Waiting for safety confirmation on car")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Stopped because phone was locked")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
