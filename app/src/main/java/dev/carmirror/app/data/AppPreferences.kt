package dev.carmirror.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "carmirror_prefs")

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class CarCategorySlot {
    WEATHER,
    NAVIGATION
}

class AppPreferences(private val context: Context) {

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
    }

    val homeUrl: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_HOME_URL] ?: DEFAULT_HOME_URL
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setHomeUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_HOME_URL] = url
        }
    }

    companion object {
        const val DEFAULT_HOME_URL = "https://m.youtube.com"
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_HOME_URL = stringPreferencesKey("home_url")
    }
}
