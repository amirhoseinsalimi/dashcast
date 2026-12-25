package dev.carmirror.app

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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.carmirror.app.data.AppPreferences
import dev.carmirror.app.data.AspectMode
import dev.carmirror.app.data.BrowserCommand
import dev.carmirror.app.data.ThemeMode
import dev.carmirror.app.mirror.MirrorConsentActivity
import dev.carmirror.app.mirror.MirrorTouchBridge
import dev.carmirror.app.mirror.ScreenMirrorService
import dev.carmirror.app.ui.AppLanguage
import dev.carmirror.app.ui.MainScreen
import dev.carmirror.app.ui.theme.CarMirrorTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var overlayPermissionGranted by mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        MirrorConsentActivity.launch(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        overlayPermissionGranted = Settings.canDrawOverlays(this)
        val app = application as CarMirrorApplication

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

            CarMirrorTheme(themeMode = themeMode) {
                MainScreen(
                    connectionState = connectionState,
                    activeMode = activeMode,
                    mirrorState = mirrorState,
                    aspectMode = aspectMode,
                    keepAwakeDimEnabled = keepAwakeDimEnabled,
                    hasOverlayPermission = overlayPermissionGranted,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    currentUrl = currentUrl,
                    bookmarks = bookmarks,
                    themeMode = themeMode,
                    categorySlot = categorySlot,
                    currentLanguage = currentLanguage,
                    onModeSelected = { mode ->
                        app.sessionRepository.setActiveMode(mode)
                    },
                    onStartMirroring = { startMirroringFlow() },
                    onStopMirroring = { ScreenMirrorService.stop(this) },
                    onAspectModeSelected = { mode ->
                        app.sessionRepository.setAspectMode(mode)
                        app.mirrorController.setAspectMode(mode)
                        scope.launch { app.preferences.setAspectMode(mode) }
                    },
                    onKeepAwakeDimChanged = { enabled ->
                        scope.launch { app.preferences.setKeepAwakeDimEnabled(enabled) }
                    },
                    onRequestOverlayPermission = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                        runCatching { startActivity(intent) }
                    },
                    onOpenAccessibilitySettings = {
                        runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                    },
                    onOpenAndroidAutoSettings = { openAndroidAutoSettings() },
                    onOpenAppInfo = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:$packageName")
                        )
                        runCatching { startActivity(intent) }
                    },
                    onOpenUrlOnCar = { url ->
                        app.sessionRepository.sendCommand(BrowserCommand.LoadUrl(url))
                    },
                    onAddBookmark = { bookmark ->
                        scope.launch { app.preferences.addBookmark(bookmark) }
                    },
                    onRemoveBookmark = { url ->
                        scope.launch { app.preferences.removeBookmark(url) }
                    },
                    onRenameBookmark = { url, newTitle ->
                        scope.launch { app.preferences.renameBookmark(url, newTitle) }
                    },
                    onReorderBookmarks = { reordered ->
                        scope.launch { app.preferences.reorderBookmarks(reordered) }
                    },
                    onThemeModeSelected = { mode ->
                        scope.launch { app.preferences.setThemeMode(mode) }
                    },
                    onCategorySlotSelected = { slot ->
                        app.categoryManager.selectSlot(slot)
                        categorySlot = slot
                    },
                    onLanguageSelected = { language ->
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
        overlayPermissionGranted = Settings.canDrawOverlays(this)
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
        val primaryTag = if (!appLocales.isEmpty) {
            appLocales[0].language
        } else {
            resources.configuration.locales[0].language
        }
        return if (primaryTag.equals("fa", ignoreCase = true)) {
            AppLanguage.PERSIAN
        } else {
            AppLanguage.ENGLISH
        }
    }

    private fun applyLanguage(language: AppLanguage) {
        val localeManager = getSystemService(LocaleManager::class.java)
        localeManager.applicationLocales = LocaleList.forLanguageTags(language.tag)
    }
}
