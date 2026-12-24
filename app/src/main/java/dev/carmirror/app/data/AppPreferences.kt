package dev.carmirror.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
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

enum class AspectMode {
    FIT,
    FILL
}

data class Bookmark(
    val title: String,
    val url: String
)

class AppPreferences(private val context: Context) {

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
    }

    val aspectMode: Flow<AspectMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_ASPECT_MODE] ?: AspectMode.FIT.name
        runCatching { AspectMode.valueOf(raw) }.getOrDefault(AspectMode.FIT)
    }

    val keepAwakeDimEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_KEEP_AWAKE_DIM] ?: true
    }

    val homeUrl: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_HOME_URL] ?: DEFAULT_HOME_URL
    }

    val bookmarks: Flow<List<Bookmark>> = context.dataStore.data.map { prefs ->
        val encoded = prefs[KEY_BOOKMARKS]
        if (encoded.isNullOrBlank()) DEFAULT_BOOKMARKS else decodeBookmarks(encoded)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setAspectMode(mode: AspectMode) {
        context.dataStore.edit { it[KEY_ASPECT_MODE] = mode.name }
    }

    suspend fun setKeepAwakeDimEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_KEEP_AWAKE_DIM] = enabled }
    }

    suspend fun setHomeUrl(url: String) {
        context.dataStore.edit { it[KEY_HOME_URL] = url }
    }

    suspend fun addBookmark(bookmark: Bookmark) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_BOOKMARKS]?.let(::decodeBookmarks) ?: DEFAULT_BOOKMARKS
            val updated = (current.filterNot { it.url == bookmark.url } + bookmark).take(MAX_BOOKMARKS)
            prefs[KEY_BOOKMARKS] = encodeBookmarks(updated)
        }
    }

    suspend fun removeBookmark(url: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_BOOKMARKS]?.let(::decodeBookmarks) ?: DEFAULT_BOOKMARKS
            val updated = current.filterNot { it.url == url }
            prefs[KEY_BOOKMARKS] = encodeBookmarks(updated.ifEmpty { DEFAULT_BOOKMARKS })
        }
    }

    companion object {
        const val DEFAULT_HOME_URL = "https://m.youtube.com"
        private const val MAX_BOOKMARKS = 12
        private const val ENTRY_SEPARATOR = "\n"
        private const val FIELD_SEPARATOR = "\t"

        val DEFAULT_BOOKMARKS = listOf(
            Bookmark("YouTube", "https://m.youtube.com"),
            Bookmark("Google", "https://www.google.com"),
            Bookmark("Wikipedia", "https://www.wikipedia.org")
        )

        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_ASPECT_MODE = stringPreferencesKey("aspect_mode")
        private val KEY_KEEP_AWAKE_DIM = booleanPreferencesKey("keep_awake_dim")
        private val KEY_HOME_URL = stringPreferencesKey("home_url")
        private val KEY_BOOKMARKS = stringPreferencesKey("bookmarks")

        fun encodeBookmarks(list: List<Bookmark>): String =
            list.joinToString(ENTRY_SEPARATOR) { bookmark ->
                val cleanTitle = bookmark.title.replace(FIELD_SEPARATOR, " ").replace(ENTRY_SEPARATOR, " ").trim()
                val cleanUrl = bookmark.url.replace(FIELD_SEPARATOR, "").replace(ENTRY_SEPARATOR, "").trim()
                "$cleanTitle$FIELD_SEPARATOR$cleanUrl"
            }

        fun decodeBookmarks(encoded: String): List<Bookmark> =
            encoded.split(ENTRY_SEPARATOR)
                .mapNotNull { line ->
                    val parts = line.split(FIELD_SEPARATOR)
                    if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                        Bookmark(parts[0], parts[1])
                    } else {
                        null
                    }
                }
                .ifEmpty { DEFAULT_BOOKMARKS }
    }
}
