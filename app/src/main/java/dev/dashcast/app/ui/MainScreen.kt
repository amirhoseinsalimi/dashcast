package dev.dashcast.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.dashcast.app.data.AppPreferences
import dev.dashcast.app.data.AspectMode
import dev.dashcast.app.data.Bookmark
import dev.dashcast.app.data.CarCategorySlot
import dev.dashcast.app.data.CarConnectionState
import dev.dashcast.app.data.CarMode
import dev.dashcast.app.data.MirrorState
import dev.dashcast.app.data.ThemeMode
import dev.dashcast.app.data.WheelButtonMode
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory
import dev.dashcast.app.ui.theme.LocalDashCastColors

enum class AppLanguage(val tag: String, val nativeLabel: String) {
    ENGLISH_US("en-US", "English (US)"),
    ENGLISH_UK("en-GB", "English (UK)"),
    ARABIC("ar", "العربية"),
    GERMAN("de", "Deutsch"),
    SPANISH("es", "Español"),
    PERSIAN("fa", "فارسی"),
    FRENCH("fr", "Français"),
    ITALIAN("it", "Italiano"),
    DUTCH("nl", "Nederlands"),
    UKRAINIAN("uk", "Українська");

    companion object {
        fun fromLocale(language: String, country: String): AppLanguage {
            return when (language.lowercase()) {
                "en" -> if (country.equals("GB", ignoreCase = true)) ENGLISH_UK else ENGLISH_US
                "ar" -> ARABIC
                "de" -> GERMAN
                "es" -> SPANISH
                "fa" -> PERSIAN
                "fr" -> FRENCH
                "it" -> ITALIAN
                "nl" -> DUTCH
                "uk" -> UKRAINIAN
                else -> ENGLISH_US
            }
        }
    }
}

private enum class AppRoute {
    HOME,
    SETTINGS,
    SETUP_HELP
}

private enum class ActiveSheet {
    NONE,
    SEND_SITE,
    ADD_SITE,
    EDIT_PINNED,
    KEEP_AWAKE,
    TOUCH_CONTROL,
    RESTRICTED_SETTINGS,
    LANGUAGE,
    DEBUG_LOGS,
    ABOUT
}

@Composable
fun MainScreen(
    connectionState: CarConnectionState,
    activeMode: CarMode,
    mirrorState: MirrorState,
    aspectMode: AspectMode,
    keepAwakeDimEnabled: Boolean,
    mirrorBrightness: Float = AppPreferences.DEFAULT_MIRROR_BRIGHTNESS,
    debugLoggingEnabled: Boolean = true,
    hasOverlayPermission: Boolean,
    isAccessibilityEnabled: Boolean,
    currentUrl: String,
    bookmarks: List<Bookmark>,
    themeMode: ThemeMode,
    categorySlot: CarCategorySlot,
    wheelButtonMode: WheelButtonMode = WheelButtonMode.TRACK_SKIP,
    hasNotificationAccess: Boolean = false,
    currentLanguage: AppLanguage,
    onModeSelected: (CarMode) -> Unit,
    onStartMirroring: () -> Unit,
    onStopMirroring: () -> Unit,
    onAspectModeSelected: (AspectMode) -> Unit,
    onKeepAwakeDimChanged: (Boolean) -> Unit,
    onMirrorBrightnessChanged: (Float) -> Unit = {},
    onMirrorBrightnessChangeFinished: (Float) -> Unit = {},
    onDebugLoggingChanged: (Boolean) -> Unit = {},
    onShareLogs: () -> Unit = {},
    onSaveLogsCopy: () -> Unit = {},
    onClearLogs: () -> Unit = {},
    onOpenRepository: () -> Unit = {},
    onOpenInstallGuide: () -> Unit = {},
    onRequestOverlayPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAndroidAutoSettings: () -> Unit = {},
    onOpenAppInfo: () -> Unit = {},
    onOpenUrlOnCar: (String) -> Unit,
    onAddBookmark: (Bookmark) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onRenameBookmark: (url: String, newTitle: String) -> Unit = { _, _ -> },
    onReorderBookmarks: (List<Bookmark>) -> Unit = {},
    onThemeModeSelected: (ThemeMode) -> Unit,
    onCategorySlotSelected: (CarCategorySlot) -> Unit,
    onWheelButtonModeSelected: (WheelButtonMode) -> Unit = {},
    onOpenNotificationAccessSettings: () -> Unit = {},
    onLanguageSelected: (AppLanguage) -> Unit,
    onStatusBarContrastChanged: (useLightStatusBarIcons: Boolean) -> Unit = {}
) {
    var route by rememberSaveable { mutableStateOf(AppRoute.HOME) }
    var activeSheet by rememberSaveable { mutableStateOf(ActiveSheet.NONE) }
    var logSizeRefreshKey by remember { mutableLongStateOf(0L) }

    val ext = LocalDashCastColors.current
    val stageStatus = resolveStageStatus(connectionState, activeMode, mirrorState)
    val isLiveStageOnHome = route == AppRoute.HOME &&
        (stageStatus == StageStatus.BROWSER || stageStatus == StageStatus.MIRROR)
    val useLightStatusBarIcons = ext.isDark || isLiveStageOnHome

    LaunchedEffect(useLightStatusBarIcons) {
        onStatusBarContrastChanged(useLightStatusBarIcons)
    }

    LaunchedEffect(route) {
        DashCastLogger.d(LogCategory.UI, "route_changed", mapOf("route" to route.name))
    }

    LaunchedEffect(activeSheet) {
        if (activeSheet != ActiveSheet.NONE) {
            DashCastLogger.d(LogCategory.UI, "sheet_opened", mapOf("sheet" to activeSheet.name))
        }
    }

    BackHandler(enabled = route != AppRoute.HOME) {
        route = when (route) {
            AppRoute.SETUP_HELP -> AppRoute.SETTINGS
            AppRoute.SETTINGS -> AppRoute.HOME
            AppRoute.HOME -> AppRoute.HOME
        }
    }

    AnimatedContent(
        targetState = route,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
        label = "screen_route",
        modifier = Modifier.fillMaxSize()
    ) { currentRoute ->
        when (currentRoute) {
            AppRoute.HOME -> HomeScreen(
                connectionState = connectionState,
                activeMode = activeMode,
                mirrorState = mirrorState,
                aspectMode = aspectMode,
                keepAwakeDimEnabled = keepAwakeDimEnabled,
                hasOverlayPermission = hasOverlayPermission,
                isAccessibilityEnabled = isAccessibilityEnabled,
                currentUrl = currentUrl,
                bookmarks = bookmarks,
                onModeSelected = onModeSelected,
                onOpenSettings = { route = AppRoute.SETTINGS },
                onOpenBookmark = { bookmark -> onOpenUrlOnCar(bookmark.url) },
                onOpenAddSiteSheet = { activeSheet = ActiveSheet.ADD_SITE },
                onOpenSendSiteSheet = { activeSheet = ActiveSheet.SEND_SITE },
                onOpenEditPinnedSheet = { activeSheet = ActiveSheet.EDIT_PINNED },
                onStartMirroring = onStartMirroring,
                onStopMirroring = onStopMirroring,
                onAspectModeSelected = onAspectModeSelected,
                onKeepAwakeDimChanged = onKeepAwakeDimChanged,
                onOpenKeepAwakeSheet = { activeSheet = ActiveSheet.KEEP_AWAKE },
                onOpenTouchControlSheet = { activeSheet = ActiveSheet.TOUCH_CONTROL }
            )

            AppRoute.SETTINGS -> SettingsScreen(
                categorySlot = categorySlot,
                mirrorBrightness = mirrorBrightness,
                wheelButtonMode = wheelButtonMode,
                hasNotificationAccess = hasNotificationAccess,
                themeMode = themeMode,
                currentLanguage = currentLanguage,
                debugLoggingEnabled = debugLoggingEnabled,
                onBack = { route = AppRoute.HOME },
                onCategorySlotSelected = onCategorySlotSelected,
                onMirrorBrightnessChanged = onMirrorBrightnessChanged,
                onMirrorBrightnessChangeFinished = onMirrorBrightnessChangeFinished,
                onWheelButtonModeSelected = onWheelButtonModeSelected,
                onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                onThemeModeSelected = onThemeModeSelected,
                onOpenLanguageSheet = { activeSheet = ActiveSheet.LANGUAGE },
                onOpenSetupHelp = { route = AppRoute.SETUP_HELP },
                onOpenDebugLogsSheet = {
                    logSizeRefreshKey++
                    activeSheet = ActiveSheet.DEBUG_LOGS
                },
                onOpenAboutSheet = { activeSheet = ActiveSheet.ABOUT }
            )

            AppRoute.SETUP_HELP -> SetupHelpScreen(
                onBack = { route = AppRoute.SETTINGS },
                onOpenAndroidAutoSettings = onOpenAndroidAutoSettings,
                onOpenInstallGuide = onOpenInstallGuide
            )
        }
    }

    when (activeSheet) {
        ActiveSheet.NONE -> Unit

        ActiveSheet.SEND_SITE, ActiveSheet.ADD_SITE -> OpenSiteSheet(
            pinByDefault = activeSheet == ActiveSheet.ADD_SITE,
            onDismiss = { activeSheet = ActiveSheet.NONE },
            onOpenSite = { url, pin ->
                if (pin) {
                    onAddBookmark(Bookmark(title = extractBookmarkTitle(url), url = url))
                }
                onOpenUrlOnCar(url)
            }
        )

        ActiveSheet.EDIT_PINNED -> EditPinnedSitesSheet(
            bookmarks = bookmarks,
            onDismiss = { activeSheet = ActiveSheet.NONE },
            onAddSite = { activeSheet = ActiveSheet.ADD_SITE },
            onRemoveBookmark = onRemoveBookmark,
            onRenameBookmark = onRenameBookmark,
            onReorderBookmarks = onReorderBookmarks
        )

        ActiveSheet.KEEP_AWAKE -> KeepAwakeSheet(
            onDismiss = { activeSheet = ActiveSheet.NONE },
            onOpenSettings = onRequestOverlayPermission
        )

        ActiveSheet.TOUCH_CONTROL -> TouchControlSheet(
            onDismiss = { activeSheet = ActiveSheet.NONE },
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onOpenRestrictedSettingsGuide = { activeSheet = ActiveSheet.RESTRICTED_SETTINGS }
        )

        ActiveSheet.RESTRICTED_SETTINGS -> RestrictedSettingsSheet(
            onDismiss = { activeSheet = ActiveSheet.NONE },
            onOpenAppInfo = onOpenAppInfo
        )

        ActiveSheet.LANGUAGE -> LanguageSheet(
            currentLanguage = currentLanguage,
            onDismiss = { activeSheet = ActiveSheet.NONE },
            onLanguageSelected = onLanguageSelected
        )

        ActiveSheet.DEBUG_LOGS -> {
            val bytes = remember(logSizeRefreshKey) { DashCastLogger.totalLogBytes() }
            val sizeKb = if (bytes == 0L) 0L else ((bytes + 1023L) / 1024L)
            DebugLogsSheet(
                debugLoggingEnabled = debugLoggingEnabled,
                logSizeKb = sizeKb,
                logPath = DashCastLogger.displayPath(),
                onDismiss = { activeSheet = ActiveSheet.NONE },
                onDebugLoggingChanged = onDebugLoggingChanged,
                onShareLogs = onShareLogs,
                onSaveLogsCopy = onSaveLogsCopy,
                onClearLogs = {
                    onClearLogs()
                    logSizeRefreshKey++
                }
            )
        }

        ActiveSheet.ABOUT -> AboutSheet(
            onDismiss = { activeSheet = ActiveSheet.NONE },
            onOpenRepository = onOpenRepository
        )
    }
}
