package dev.dashcast.app

import android.Manifest
import android.app.LocaleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.LocaleList
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.dashcast.app.data.AppPreferences
import dev.dashcast.app.data.AspectMode
import dev.dashcast.app.data.BrowserCommand
import dev.dashcast.app.data.ThemeMode
import dev.dashcast.app.data.WheelButtonMode
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory
import dev.dashcast.app.media.DashCastMediaListenerService
import dev.dashcast.app.mirror.MirrorConsentActivity
import dev.dashcast.app.mirror.MirrorTouchBridge
import dev.dashcast.app.mirror.ScreenMirrorService
import dev.dashcast.app.ui.AppLanguage
import dev.dashcast.app.ui.MainScreen
import dev.dashcast.app.ui.theme.DashCastTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var overlayPermissionGranted by mutableStateOf(false)
    private var notificationAccessGranted by mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        DashCastLogger.i(LogCategory.MIRROR, "notification_permission_result", mapOf("granted" to granted))
        MirrorConsentActivity.launch(this)
    }

    private val saveLogsLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/x-ndjson")
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.openOutputStream(uri)?.use { out ->
                    val written = DashCastLogger.exportTo(out)
                    DashCastLogger.i(LogCategory.UI, "logs_saved_copy", mapOf("bytes" to written))
                }
            }.onFailure { error ->
                DashCastLogger.w(LogCategory.UI, "logs_save_failed", throwable = error)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        overlayPermissionGranted = Settings.canDrawOverlays(this)
        notificationAccessGranted = DashCastMediaListenerService.isPermissionGranted(this)
        val app = application as DashCastApplication

        DashCastLogger.d(
            LogCategory.UI,
            "activity_created",
            mapOf(
                "recreated" to (savedInstanceState != null),
                "overlayGranted" to overlayPermissionGranted,
                "notificationAccess" to notificationAccessGranted,
                "accessibilityEnabled" to MirrorTouchBridge.isEnabled.value
            )
        )

        setContent {
            val themeMode by app.preferences.themeMode.collectAsStateWithLifecycle(
                initialValue = ThemeMode.SYSTEM
            )
            val aspectMode by app.preferences.aspectMode.collectAsStateWithLifecycle(
                initialValue = AspectMode.FIT
            )
            val keepAwakeDimEnabled by app.preferences.keepAwakeDimEnabled.collectAsStateWithLifecycle(
                initialValue = true
            )
            val mirrorBrightness by app.preferences.mirrorBrightness.collectAsStateWithLifecycle(
                initialValue = AppPreferences.DEFAULT_MIRROR_BRIGHTNESS
            )
            val debugLoggingEnabled by app.preferences.debugLoggingEnabled.collectAsStateWithLifecycle(
                initialValue = true
            )
            val wheelButtonMode by app.preferences.wheelButtonMode.collectAsStateWithLifecycle(
                initialValue = WheelButtonMode.TRACK_SKIP
            )
            val bookmarks by app.preferences.bookmarks.collectAsStateWithLifecycle(
                initialValue = AppPreferences.DEFAULT_BOOKMARKS
            )

            val connectionState by app.sessionRepository.connectionState.collectAsStateWithLifecycle()
            val activeMode by app.sessionRepository.activeMode.collectAsStateWithLifecycle()
            val mirrorState by app.sessionRepository.mirrorState.collectAsStateWithLifecycle()
            val currentUrl by app.sessionRepository.currentUrl.collectAsStateWithLifecycle()
            val isAccessibilityEnabled by MirrorTouchBridge.isEnabled.collectAsStateWithLifecycle()

            val scope = rememberCoroutineScope()

            var categorySlot by remember { mutableStateOf(app.categoryManager.currentSlot()) }
            var currentLanguage by remember { mutableStateOf(resolveCurrentLanguage()) }

            val isDark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            var useLightStatusBarIcons by remember { mutableStateOf(isDark) }

            LaunchedEffect(isDark, useLightStatusBarIcons) {
                enableEdgeToEdge(
                    statusBarStyle = if (useLightStatusBarIcons) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            DashCastTheme(themeMode = themeMode) {
                MainScreen(
                    connectionState = connectionState,
                    activeMode = activeMode,
                    mirrorState = mirrorState,
                    aspectMode = aspectMode,
                    keepAwakeDimEnabled = keepAwakeDimEnabled,
                    mirrorBrightness = mirrorBrightness,
                    debugLoggingEnabled = debugLoggingEnabled,
                    hasOverlayPermission = overlayPermissionGranted,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    currentUrl = currentUrl,
                    bookmarks = bookmarks,
                    themeMode = themeMode,
                    categorySlot = categorySlot,
                    wheelButtonMode = wheelButtonMode,
                    hasNotificationAccess = notificationAccessGranted,
                    currentLanguage = currentLanguage,
                    onModeSelected = { mode ->
                        DashCastLogger.i(LogCategory.UI, "mode_selected", mapOf("mode" to mode.name))
                        app.sessionRepository.setActiveMode(mode)
                    },
                    onStartMirroring = {
                        DashCastLogger.i(LogCategory.UI, "start_mirror_clicked")
                        startMirroringFlow()
                    },
                    onStopMirroring = {
                        DashCastLogger.i(LogCategory.UI, "stop_mirror_clicked")
                        ScreenMirrorService.stop(this)
                    },
                    onAspectModeSelected = { mode ->
                        DashCastLogger.i(LogCategory.UI, "aspect_selected", mapOf("aspect" to mode.name))
                        app.sessionRepository.setAspectMode(mode)
                        app.mirrorController.setAspectMode(mode)
                        scope.launch { app.preferences.setAspectMode(mode) }
                    },
                    onKeepAwakeDimChanged = { enabled ->
                        DashCastLogger.i(LogCategory.UI, "keep_awake_changed", mapOf("enabled" to enabled))
                        scope.launch { app.preferences.setKeepAwakeDimEnabled(enabled) }
                    },
                    onMirrorBrightnessChanged = { brightness ->
                        scope.launch { app.preferences.setMirrorBrightness(brightness) }
                    },
                    onMirrorBrightnessChangeFinished = { brightness ->
                        DashCastLogger.i(
                            LogCategory.UI,
                            "mirror_brightness_changed",
                            mapOf("brightness" to brightness)
                        )
                        scope.launch { app.preferences.setMirrorBrightness(brightness) }
                    },
                    onDebugLoggingChanged = { enabled ->
                        if (enabled) {
                            DashCastLogger.setEnabled(true)
                            DashCastLogger.i(LogCategory.UI, "debug_logging_enabled")
                        } else {
                            DashCastLogger.i(LogCategory.UI, "debug_logging_disabled")
                            DashCastLogger.setEnabled(false)
                        }
                        scope.launch { app.preferences.setDebugLoggingEnabled(enabled) }
                    },
                    onShareLogs = { shareDebugLogs() },
                    onSaveLogsCopy = {
                        DashCastLogger.i(LogCategory.UI, "logs_save_requested")
                        runCatching { saveLogsLauncher.launch("dashcast-logs.jsonl") }
                    },
                    onClearLogs = {
                        DashCastLogger.clear()
                        DashCastLogger.i(LogCategory.UI, "logs_cleared")
                    },
                    onOpenRepository = {
                        DashCastLogger.i(LogCategory.UI, "repository_opened")
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.about_repo_url)))
                        runCatching { startActivity(intent) }
                    },
                    onOpenInstallGuide = {
                        DashCastLogger.i(LogCategory.UI, "install_guide_opened")
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(getString(R.string.setup_install_guide_url))
                        )
                        runCatching { startActivity(intent) }
                    },
                    onRequestOverlayPermission = {
                        DashCastLogger.i(LogCategory.UI, "overlay_settings_opened")
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                        runCatching { startActivity(intent) }
                    },
                    onOpenAccessibilitySettings = {
                        DashCastLogger.i(LogCategory.UI, "accessibility_settings_opened")
                        runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                    },
                    onOpenAndroidAutoSettings = {
                        DashCastLogger.i(LogCategory.UI, "android_auto_settings_opened")
                        openAndroidAutoSettings()
                    },
                    onOpenAppInfo = {
                        DashCastLogger.i(LogCategory.UI, "app_info_opened")
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:$packageName")
                        )
                        runCatching { startActivity(intent) }
                    },
                    onOpenUrlOnCar = { url ->
                        DashCastLogger.i(
                            LogCategory.UI,
                            "open_url_on_car",
                            mapOf("url" to DashCastLogger.sanitizeUrl(url))
                        )
                        app.sessionRepository.sendCommand(BrowserCommand.LoadUrl(url))
                    },
                    onAddBookmark = { bookmark ->
                        DashCastLogger.i(
                            LogCategory.UI,
                            "bookmark_added",
                            mapOf("url" to DashCastLogger.sanitizeUrl(bookmark.url))
                        )
                        scope.launch { app.preferences.addBookmark(bookmark) }
                    },
                    onRemoveBookmark = { url ->
                        DashCastLogger.i(
                            LogCategory.UI,
                            "bookmark_removed",
                            mapOf("url" to DashCastLogger.sanitizeUrl(url))
                        )
                        scope.launch { app.preferences.removeBookmark(url) }
                    },
                    onRenameBookmark = { url, newTitle ->
                        DashCastLogger.i(
                            LogCategory.UI,
                            "bookmark_renamed",
                            mapOf("url" to DashCastLogger.sanitizeUrl(url))
                        )
                        scope.launch { app.preferences.renameBookmark(url, newTitle) }
                    },
                    onReorderBookmarks = { reordered ->
                        DashCastLogger.i(
                            LogCategory.UI,
                            "bookmarks_reordered",
                            mapOf("count" to reordered.size)
                        )
                        scope.launch { app.preferences.reorderBookmarks(reordered) }
                    },
                    onThemeModeSelected = { mode ->
                        DashCastLogger.i(LogCategory.UI, "theme_selected", mapOf("theme" to mode.name))
                        scope.launch { app.preferences.setThemeMode(mode) }
                    },
                    onCategorySlotSelected = { slot ->
                        DashCastLogger.i(LogCategory.UI, "slot_selected", mapOf("slot" to slot.name))
                        // Detach any car EGL surface owned by the outgoing CarAppService component
                        // before disabling it, avoiding EGL_BAD_SURFACE (0x300d) on next draw.
                        app.mirrorController.detachCarSurface()
                        app.categoryManager.selectSlot(slot)
                        categorySlot = slot
                    },
                    onWheelButtonModeSelected = { mode ->
                        DashCastLogger.i(LogCategory.UI, "wheel_mode_selected", mapOf("mode" to mode.name))
                        scope.launch { app.preferences.setWheelButtonMode(mode) }
                    },
                    onOpenNotificationAccessSettings = {
                        DashCastLogger.i(LogCategory.UI, "notification_access_settings_opened")
                        runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                    },
                    onLanguageSelected = { language ->
                        DashCastLogger.i(LogCategory.UI, "language_selected", mapOf("lang" to language.tag))
                        currentLanguage = language
                        applyLanguage(language)
                    },
                    onStatusBarContrastChanged = { useLightIcons ->
                        useLightStatusBarIcons = useLightIcons
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val prevOverlay = overlayPermissionGranted
        val prevNotif = notificationAccessGranted
        overlayPermissionGranted = Settings.canDrawOverlays(this)
        notificationAccessGranted = DashCastMediaListenerService.isPermissionGranted(this)
        DashCastLogger.d(
            LogCategory.UI,
            "activity_resumed",
            mapOf(
                "overlayGranted" to overlayPermissionGranted,
                "overlayChanged" to (prevOverlay != overlayPermissionGranted),
                "notificationAccess" to notificationAccessGranted,
                "notificationChanged" to (prevNotif != notificationAccessGranted),
                "accessibilityEnabled" to MirrorTouchBridge.isEnabled.value
            )
        )
        (application as DashCastApplication).wheelMediaController.onPermissionChanged()
    }

    override fun onPause() {
        DashCastLogger.d(LogCategory.UI, "activity_paused")
        super.onPause()
    }

    override fun onStop() {
        DashCastLogger.d(LogCategory.UI, "activity_stopped")
        super.onStop()
    }

    override fun onDestroy() {
        DashCastLogger.d(
            LogCategory.UI,
            "activity_destroyed",
            mapOf(
                "isFinishing" to isFinishing,
                "isChangingConfigurations" to isChangingConfigurations
            )
        )
        super.onDestroy()
    }

    private fun shareDebugLogs() {
        val file = DashCastLogger.prepareShareFile() ?: return
        DashCastLogger.i(LogCategory.UI, "logs_shared", mapOf("bytes" to file.length()))
        runCatching {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/x-ndjson"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "DashCast debug logs")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, getString(R.string.sheet_logs_share)))
        }.onFailure { error ->
            DashCastLogger.w(LogCategory.UI, "logs_share_failed", throwable = error)
        }
    }

    private fun startMirroringFlow() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            MirrorConsentActivity.launch(this)
        } else {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun openAndroidAutoSettings() {
        val candidates = listOf(
            Intent("com.google.android.projection.gearhead.SETTINGS").apply {
                setPackage("com.google.android.projection.gearhead")
            },
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:com.google.android.projection.gearhead")),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            val launched = runCatching { startActivity(intent) }.isSuccess
            if (launched) return
        }
    }

    private fun resolveCurrentLanguage(): AppLanguage {
        val localeManager = getSystemService(LocaleManager::class.java)
        val appLocales = localeManager.applicationLocales
        val locale = if (!appLocales.isEmpty) {
            appLocales[0]
        } else {
            resources.configuration.locales[0]
        }
        return AppLanguage.fromLocale(locale.language, locale.country)
    }

    private fun applyLanguage(language: AppLanguage) {
        val localeManager = getSystemService(LocaleManager::class.java)
        localeManager.applicationLocales = LocaleList.forLanguageTags(language.tag)
    }
}
