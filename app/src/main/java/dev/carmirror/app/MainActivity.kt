package dev.carmirror.app

import android.app.LocaleManager
import android.os.Bundle
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.carmirror.app.data.BrowserCommand
import dev.carmirror.app.data.ThemeMode
import dev.carmirror.app.ui.AppLanguage
import dev.carmirror.app.ui.MainScreen
import dev.carmirror.app.ui.theme.CarMirrorTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val app = application as CarMirrorApplication

        setContent {
            val themeMode by app.preferences.themeMode.collectAsStateWithLifecycle(
                initialValue = ThemeMode.SYSTEM
            )
            val connectionState by app.sessionRepository.connectionState.collectAsStateWithLifecycle()
            val currentUrl by app.sessionRepository.currentUrl.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()

            var categorySlot by remember { mutableStateOf(app.categoryManager.currentSlot()) }
            var currentLanguage by remember { mutableStateOf(resolveCurrentLanguage()) }

            val isDark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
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
                    currentUrl = currentUrl,
                    themeMode = themeMode,
                    categorySlot = categorySlot,
                    currentLanguage = currentLanguage,
                    onOpenUrlOnCar = { url ->
                        app.sessionRepository.sendCommand(BrowserCommand.LoadUrl(url))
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
                    }
                )
            }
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
