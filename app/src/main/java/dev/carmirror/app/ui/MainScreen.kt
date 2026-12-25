package dev.carmirror.app.ui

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.carmirror.app.data.AspectMode
import dev.carmirror.app.data.Bookmark
import dev.carmirror.app.data.CarCategorySlot
import dev.carmirror.app.data.CarConnectionState
import dev.carmirror.app.data.CarMode
import dev.carmirror.app.data.MirrorState
import dev.carmirror.app.data.ThemeMode
import dev.carmirror.app.ui.theme.LocalCarMirrorColors

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    PERSIAN("fa")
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
    ABOUT
}

@Composable
fun MainScreen(
    connectionState: CarConnectionState,
    activeMode: CarMode,
    mirrorState: MirrorState,
    aspectMode: AspectMode,
    keepAwakeDimEnabled: Boolean,
    hasOverlayPermission: Boolean,
    isAccessibilityEnabled: Boolean,
    currentUrl: String,
    bookmarks: List<Bookmark>,
    themeMode: ThemeMode,
    categorySlot: CarCategorySlot,
    currentLanguage: AppLanguage,
    onModeSelected: (CarMode) -> Unit,
    onStartMirroring: () -> Unit,
    onStopMirroring: () -> Unit,
    onAspectModeSelected: (AspectMode) -> Unit,
    onKeepAwakeDimChanged: (Boolean) -> Unit,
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
    onLanguageSelected: (AppLanguage) -> Unit,
    onStatusBarContrastChanged: (useLightStatusBarIcons: Boolean) -> Unit = {}
) {
    var route by rememberSaveable { mutableStateOf(AppRoute.HOME) }
    var activeSheet by rememberSaveable { mutableStateOf(ActiveSheet.NONE) }

    val ext = LocalCarMirrorColors.current
    val stageStatus = resolveStageStatus(connectionState, activeMode, mirrorState)
    val isLiveStageOnHome = route == AppRoute.HOME &&
        (stageStatus == StageStatus.BROWSER || stageStatus == StageStatus.MIRROR)
    val useLightStatusBarIcons = ext.isDark || isLiveStageOnHome

    LaunchedEffect(useLightStatusBarIcons) {
        onStatusBarContrastChanged(useLightStatusBarIcons)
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
                themeMode = themeMode,
                currentLanguage = currentLanguage,
                onBack = { route = AppRoute.HOME },
                onCategorySlotSelected = onCategorySlotSelected,
                onThemeModeSelected = onThemeModeSelected,
                onOpenLanguageSheet = { activeSheet = ActiveSheet.LANGUAGE },
                onOpenSetupHelp = { route = AppRoute.SETUP_HELP },
                onOpenAboutSheet = { activeSheet = ActiveSheet.ABOUT }
            )

            AppRoute.SETUP_HELP -> SetupHelpScreen(
                onBack = { route = AppRoute.SETTINGS },
                onOpenAndroidAutoSettings = onOpenAndroidAutoSettings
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

        ActiveSheet.ABOUT -> AboutSheet(
            onDismiss = { activeSheet = ActiveSheet.NONE }
        )
    }
}
