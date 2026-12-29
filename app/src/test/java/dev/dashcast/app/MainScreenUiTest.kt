package dev.dashcast.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import dev.dashcast.app.data.AppPreferences
import dev.dashcast.app.data.AspectMode
import dev.dashcast.app.data.Bookmark
import dev.dashcast.app.data.CarCategorySlot
import dev.dashcast.app.data.CarConnectionState
import dev.dashcast.app.data.CarMode
import dev.dashcast.app.data.MirrorState
import dev.dashcast.app.data.ThemeMode
import dev.dashcast.app.data.WheelButtonMode
import dev.dashcast.app.ui.AppLanguage
import dev.dashcast.app.ui.MainScreen
import dev.dashcast.app.ui.resolveSiteOrSearchUrl
import dev.dashcast.app.ui.theme.DashCastTheme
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
    fun homeBrowserSheetsMirrorSheetsSettingsAndSetupHelpFlow() {
        var modeState by mutableStateOf(CarMode.BROWSER)
        var bookmarksState by mutableStateOf(AppPreferences.DEFAULT_BOOKMARKS)
        var startMirrorClicked = false
        var selectedAspect: AspectMode? = null
        var requestedOverlay = false
        var openedAccessibility = false
        var openedAndroidAutoSettings = false
        var openedAppInfo = false
        var openedUrl: String? = null
        var addedBookmark: Bookmark? = null
        var removedBookmarkUrl: String? = null
        var renamedBookmark: Pair<String, String>? = null
        var reorderedBookmarks: List<Bookmark>? = null
        var selectedTheme: ThemeMode? = null
        var selectedSlot: CarCategorySlot? = null
        var wheelModeState by mutableStateOf(WheelButtonMode.TRACK_SKIP)
        var openedNotificationAccess = false
        var selectedLanguage: AppLanguage? = null
        var debugLoggingToggled: Boolean? = null
        var logsShared = false
        var logsSaved = false
        var logsCleared = false
        var repoOpened = false
        var installGuideOpened = false
        var mirrorBrightnessState by mutableStateOf(0.20f)

        composeRule.setContent {
            DashCastTheme(themeMode = ThemeMode.LIGHT) {
                MainScreen(
                    connectionState = CarConnectionState.DISCONNECTED,
                    activeMode = modeState,
                    mirrorState = MirrorState.STOPPED,
                    aspectMode = AspectMode.FIT,
                    keepAwakeDimEnabled = true,
                    mirrorBrightness = mirrorBrightnessState,
                    debugLoggingEnabled = true,
                    hasOverlayPermission = false,
                    isAccessibilityEnabled = false,
                    currentUrl = AppPreferences.DEFAULT_HOME_URL,
                    bookmarks = bookmarksState,
                    themeMode = ThemeMode.LIGHT,
                    categorySlot = CarCategorySlot.WEATHER,
                    wheelButtonMode = wheelModeState,
                    hasNotificationAccess = false,
                    currentLanguage = AppLanguage.ENGLISH_US,
                    onModeSelected = { modeState = it },
                    onStartMirroring = { startMirrorClicked = true },
                    onStopMirroring = {},
                    onAspectModeSelected = { selectedAspect = it },
                    onKeepAwakeDimChanged = {},
                    onMirrorBrightnessChanged = { mirrorBrightnessState = it },
                    onDebugLoggingChanged = { debugLoggingToggled = it },
                    onShareLogs = { logsShared = true },
                    onSaveLogsCopy = { logsSaved = true },
                    onClearLogs = { logsCleared = true },
                    onOpenRepository = { repoOpened = true },
                    onOpenInstallGuide = { installGuideOpened = true },
                    onRequestOverlayPermission = { requestedOverlay = true },
                    onOpenAccessibilitySettings = { openedAccessibility = true },
                    onOpenAndroidAutoSettings = { openedAndroidAutoSettings = true },
                    onOpenAppInfo = { openedAppInfo = true },
                    onOpenUrlOnCar = { openedUrl = it },
                    onAddBookmark = {
                        addedBookmark = it
                        bookmarksState = bookmarksState + it
                    },
                    onRemoveBookmark = { removedBookmarkUrl = it },
                    onRenameBookmark = { url, title -> renamedBookmark = url to title },
                    onReorderBookmarks = { reorderedBookmarks = it },
                    onThemeModeSelected = { selectedTheme = it },
                    onCategorySlotSelected = { selectedSlot = it },
                    onWheelButtonModeSelected = { wheelModeState = it },
                    onOpenNotificationAccessSettings = { openedNotificationAccess = true },
                    onLanguageSelected = { selectedLanguage = it }
                )
            }
        }

        // Home: Disconnected stage + Browser panel
        composeRule.onNodeWithText("Not connected").assertIsDisplayed()
        composeRule.onNodeWithText("Plug into your car").assertIsDisplayed()

        // Tap pinned tile -> opens site directly
        composeRule.onNodeWithText("Google").performScrollTo().performClick()
        assertEquals("https://www.google.com", openedUrl)

        // Tap Add site tile -> opens Open on your car sheet (Pin checked by default)
        composeRule.onNodeWithText("Add site").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Open on your car").assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).performTextInput("example.com")
        composeRule.onNodeWithText("Open in car").performClick()
        composeRule.waitForIdle()
        assertEquals("https://example.com", addedBookmark?.url)
        assertEquals("https://example.com", openedUrl)

        // Tap address bar -> sends a search query
        composeRule.onNodeWithText("Search or enter a site").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).performTextInput("weather radar")
        composeRule.onNodeWithText("Open in car").performClick()
        composeRule.waitForIdle()
        assertEquals("https://www.google.com/search?q=weather+radar", openedUrl)

        // Open Edit pinned sites sheet -> Done button is immediately visible without scrolling
        composeRule.onNodeWithText("Edit").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pinned sites").assertIsDisplayed()
        composeRule.onNodeWithText("Done").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Move Google").performScrollTo().performClick()
        assertTrue(reorderedBookmarks != null)
        composeRule.onNodeWithContentDescription("Remove YouTube").performScrollTo().performClick()
        assertEquals("https://m.youtube.com", removedBookmarkUrl)

        // Tap Wikipedia to rename
        composeRule.onNodeWithText("wikipedia.org").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).performTextClearance()
        composeRule.onNode(hasSetTextAction()).performTextInput("Wiki")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()
        assertEquals("https://www.wikipedia.org" to "Wiki", renamedBookmark)

        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()

        // Switch to Phone Mirror mode
        composeRule.onNodeWithText("Phone Mirror").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Start mirroring").performScrollTo().performClick()
        assertTrue(startMirrorClicked)

        composeRule.onNodeWithText("Fill").performScrollTo().performClick()
        assertEquals(AspectMode.FILL, selectedAspect)

        // Keep awake sheet -> primary action immediately visible without scrolling
        composeRule.onNodeWithText("Allow").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Dim the phone, not the car").assertIsDisplayed()
        composeRule.onNodeWithText("Open Android settings").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(requestedOverlay)

        // Car touch control sheet -> primary action immediately visible, then Restricted settings sheet
        composeRule.onNodeWithText("Car touch control").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Use your phone from the car display").assertIsDisplayed()
        composeRule.onNodeWithText("Open Android settings").assertIsDisplayed()
        composeRule.onNodeWithText("Android blocked the setting?").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("One extra step from Android").assertIsDisplayed()
        composeRule.onNode(hasText("Open app info") and hasClickAction()).assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(openedAppInfo)

        // Open Touch control sheet again -> Open Android settings
        composeRule.onNodeWithText("Car touch control").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Open Android settings").performClick()
        composeRule.waitForIdle()
        assertTrue(openedAccessibility)

        // Navigate to Settings via top-right sliders icon
        composeRule.onNodeWithContentDescription("Settings").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Place in the car").assertIsDisplayed()

        // Switch Place in the car -> Navigation shows reconnect notice
        composeRule.onNodeWithText("Navigation").performScrollTo().performClick()
        assertEquals(CarCategorySlot.NAVIGATION, selectedSlot)
        composeRule.onNodeWithText("Unplug and reconnect your phone to finish switching.")
            .performScrollTo()
            .assertIsDisplayed()

        // Verify Mirroring screen brightness section is shown with percentage readout
        composeRule.onNodeWithText("Mirroring screen brightness").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("20%").performScrollTo().assertIsDisplayed()

        // Switch Steering wheel Next / Prev -> Seek ±10 seconds shows notification access prompt
        composeRule.onNodeWithText("Seek ±10 seconds").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(WheelButtonMode.SEEK_10S, wheelModeState)
        composeRule.onNodeWithText("Allow notification access").performScrollTo().performClick()
        assertTrue(openedNotificationAccess)

        // Select Dark theme
        composeRule.onNodeWithText("Dark").performScrollTo().performClick()
        assertEquals(ThemeMode.DARK, selectedTheme)

        // Language sheet -> select Persian
        composeRule.onNodeWithText("Language").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("فارسی").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppLanguage.PERSIAN, selectedLanguage)

        // About sheet -> View on GitHub -> Close
        composeRule.onNodeWithText("About DashCast").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("https://github.com/amirhoseinsalimi/dashcast").assertIsDisplayed()
        composeRule.onNodeWithText("View on GitHub").performClick()
        assertTrue(repoOpened)
        composeRule.onNodeWithText("Close").performClick()
        composeRule.waitForIdle()

        // Navigate to Setup and help -> walk through steps + expand FAQ
        composeRule.onNodeWithText("Setup and help").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Set up Android Auto").assertIsDisplayed()
        composeRule.onNodeWithText("Open Android Auto settings").performScrollTo().performClick()
        assertTrue(openedAndroidAutoSettings)
        composeRule.onNodeWithText("I’ve done this").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2. Allow unknown sources").performScrollTo().assertIsDisplayed()

        // Tap Full installation guide (INSTALL.md) link card
        composeRule.onNodeWithText("Full installation guide").performScrollTo().performClick()
        assertTrue(installGuideOpened)

        composeRule.onNodeWithText("DashCast isn’t on the car display").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Back to Settings -> open Debug logs sheet -> toggle, share, save, clear
        composeRule.onNodeWithContentDescription("Back").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Settings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Debug logs").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Record debug logs").performClick()
        assertEquals(false, debugLoggingToggled)
        composeRule.onNodeWithText("Share logs").performClick()
        assertTrue(logsShared)
        composeRule.onNodeWithText("Save copy").performClick()
        assertTrue(logsSaved)
        composeRule.onNodeWithText("Clear logs").performClick()
        assertTrue(logsCleared)
    }

    @Test
    fun liveBrowserAndMirrorStatesRenderAcrossDarkAndLightThemes() {
        var stopMirrorClicked = false
        var keepAwakeToggled: Boolean? = null

        composeRule.setContent {
            DashCastTheme(themeMode = ThemeMode.DARK) {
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
                    currentLanguage = AppLanguage.ENGLISH_US,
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

        composeRule.onNodeWithText("Live on your car").assertIsDisplayed()
        composeRule.onNodeWithText("Mirroring your phone").assertIsDisplayed()
        composeRule.onNodeWithText("Stop mirroring").performScrollTo().performClick()
        assertTrue(stopMirrorClicked)

        composeRule.onNodeWithContentDescription("Keep awake and dim").performScrollTo().performClick()
        assertEquals(false, keepAwakeToggled)
        composeRule.onNodeWithText("Active. Taps and swipes only.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun waitingPausedReadyAndLiveBrowserStageVariantsRenderCorrectly() {
        var conn by mutableStateOf(CarConnectionState.CONNECTED_LOCKED)
        var mode by mutableStateOf(CarMode.BROWSER)
        var mirror by mutableStateOf(MirrorState.STOPPED)

        composeRule.setContent {
            DashCastTheme(themeMode = ThemeMode.SYSTEM) {
                MainScreen(
                    connectionState = conn,
                    activeMode = mode,
                    mirrorState = mirror,
                    aspectMode = AspectMode.FIT,
                    keepAwakeDimEnabled = false,
                    hasOverlayPermission = true,
                    isAccessibilityEnabled = false,
                    currentUrl = "https://m.youtube.com",
                    bookmarks = AppPreferences.DEFAULT_BOOKMARKS,
                    themeMode = ThemeMode.SYSTEM,
                    categorySlot = CarCategorySlot.WEATHER,
                    currentLanguage = AppLanguage.ENGLISH_US,
                    onModeSelected = { mode = it },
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

        // Waiting (amber)
        composeRule.onNodeWithText("Confirm on your car").assertIsDisplayed()

        // Live browser (blue)
        conn = CarConnectionState.CONNECTED_ACTIVE
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Live on your car").assertIsDisplayed()

        // Ready to mirror (gray)
        mode = CarMode.MIRROR
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Ready to mirror").assertIsDisplayed()

        // Paused by phone lock (amber)
        mirror = MirrorState.STOPPED_BY_LOCK
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Needs you").assertIsDisplayed()
        composeRule.onNodeWithText("Mirroring paused").assertIsDisplayed()
        composeRule.onNodeWithText("Start again").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun resolveSiteOrSearchUrlHandlesUrlsQueriesAndBlankInput() {
        assertEquals("https://m.youtube.com", resolveSiteOrSearchUrl("   "))
        assertEquals("https://example.com", resolveSiteOrSearchUrl("example.com"))
        assertEquals("https://www.google.com/search?q=live+news", resolveSiteOrSearchUrl("live news"))
    }

    @Test
    @Config(sdk = [35], qualifiers = "fa-ldrtl")
    fun persianRtlHomeAndSettingsRenderCleanly() {
        composeRule.setContent {
            DashCastTheme(themeMode = ThemeMode.LIGHT) {
                MainScreen(
                    connectionState = CarConnectionState.CONNECTED_ACTIVE,
                    activeMode = CarMode.BROWSER,
                    mirrorState = MirrorState.STOPPED,
                    aspectMode = AspectMode.FIT,
                    keepAwakeDimEnabled = true,
                    hasOverlayPermission = true,
                    isAccessibilityEnabled = true,
                    currentUrl = "https://m.youtube.com",
                    bookmarks = AppPreferences.DEFAULT_BOOKMARKS,
                    themeMode = ThemeMode.LIGHT,
                    categorySlot = CarCategorySlot.WEATHER,
                    currentLanguage = AppLanguage.PERSIAN,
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

        composeRule.onNodeWithText("زنده در خودرو").assertIsDisplayed()
        composeRule.onNodeWithText("مرورگر خودرو").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("تنظیمات").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("جایگاه در خودرو").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "ar-ldrtl")
    fun arabicRtlHomeAndAllLocaleMappingsWorkCorrectly() {
        assertEquals(AppLanguage.ENGLISH_US, AppLanguage.fromLocale("en", "US"))
        assertEquals(AppLanguage.ENGLISH_UK, AppLanguage.fromLocale("en", "GB"))
        assertEquals(AppLanguage.ARABIC, AppLanguage.fromLocale("ar", ""))
        assertEquals(AppLanguage.GERMAN, AppLanguage.fromLocale("de", "DE"))
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromLocale("es", "ES"))
        assertEquals(AppLanguage.PERSIAN, AppLanguage.fromLocale("fa", "IR"))
        assertEquals(AppLanguage.FRENCH, AppLanguage.fromLocale("fr", "FR"))
        assertEquals(AppLanguage.ITALIAN, AppLanguage.fromLocale("it", "IT"))
        assertEquals(AppLanguage.DUTCH, AppLanguage.fromLocale("nl", "NL"))
        assertEquals(AppLanguage.UKRAINIAN, AppLanguage.fromLocale("uk", "UA"))
        assertEquals(AppLanguage.ENGLISH_US, AppLanguage.fromLocale("zz", ""))

        composeRule.setContent {
            DashCastTheme(themeMode = ThemeMode.LIGHT) {
                MainScreen(
                    connectionState = CarConnectionState.CONNECTED_ACTIVE,
                    activeMode = CarMode.BROWSER,
                    mirrorState = MirrorState.STOPPED,
                    aspectMode = AspectMode.FIT,
                    keepAwakeDimEnabled = true,
                    hasOverlayPermission = true,
                    isAccessibilityEnabled = true,
                    currentUrl = "https://m.youtube.com",
                    bookmarks = AppPreferences.DEFAULT_BOOKMARKS,
                    themeMode = ThemeMode.LIGHT,
                    categorySlot = CarCategorySlot.WEATHER,
                    currentLanguage = AppLanguage.ARABIC,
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

        composeRule.onNodeWithText("مباشر على سيارتك").assertIsDisplayed()
        composeRule.onNodeWithText("متصفح السيارة").performScrollTo().assertIsDisplayed()
    }
}
