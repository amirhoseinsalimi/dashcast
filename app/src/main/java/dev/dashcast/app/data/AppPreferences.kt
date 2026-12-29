package dev.dashcast.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dashcast_prefs")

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

enum class WheelButtonMode {
    TRACK_SKIP,
    SEEK_10S
}

data class Bookmark(
    val title: String,
    val url: String
)

class AppPreferences(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.dataStore)

    val themeMode: Flow<ThemeMode> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
    }

    val aspectMode: Flow<AspectMode> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_ASPECT_MODE] ?: AspectMode.FIT.name
        runCatching { AspectMode.valueOf(raw) }.getOrDefault(AspectMode.FIT)
    }

    val keepAwakeDimEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_KEEP_AWAKE_DIM] ?: true
    }

    val mirrorBrightness: Flow<Float> = dataStore.data.map { prefs ->
        (prefs[KEY_MIRROR_BRIGHTNESS] ?: DEFAULT_MIRROR_BRIGHTNESS)
            .coerceIn(MIN_MIRROR_BRIGHTNESS, MAX_MIRROR_BRIGHTNESS)
    }

    val debugLoggingEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_DEBUG_LOGGING] ?: true
    }

    val wheelButtonMode: Flow<WheelButtonMode> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_WHEEL_BUTTON_MODE] ?: WheelButtonMode.TRACK_SKIP.name
        runCatching { WheelButtonMode.valueOf(raw) }.getOrDefault(WheelButtonMode.TRACK_SKIP)
    }

    val homeUrl: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_HOME_URL] ?: DEFAULT_HOME_URL
    }

    val bookmarks: Flow<List<Bookmark>> = dataStore.data.map { prefs ->
        val encoded = prefs[KEY_BOOKMARKS]
        if (encoded.isNullOrBlank()) DEFAULT_BOOKMARKS else decodeBookmarks(encoded)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setAspectMode(mode: AspectMode) {
        dataStore.edit { it[KEY_ASPECT_MODE] = mode.name }
    }

    suspend fun setKeepAwakeDimEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_KEEP_AWAKE_DIM] = enabled }
    }

    suspend fun setMirrorBrightness(brightness: Float) {
        val clamped = brightness.coerceIn(MIN_MIRROR_BRIGHTNESS, MAX_MIRROR_BRIGHTNESS)
        dataStore.edit { it[KEY_MIRROR_BRIGHTNESS] = clamped }
    }

    suspend fun setDebugLoggingEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_DEBUG_LOGGING] = enabled }
    }

    suspend fun setWheelButtonMode(mode: WheelButtonMode) {
        dataStore.edit { it[KEY_WHEEL_BUTTON_MODE] = mode.name }
    }

    suspend fun setHomeUrl(url: String) {
        dataStore.edit { it[KEY_HOME_URL] = url }
    }

    suspend fun addBookmark(bookmark: Bookmark) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_BOOKMARKS]?.let(::decodeBookmarks) ?: DEFAULT_BOOKMARKS
            val updated = (current.filterNot { it.url == bookmark.url } + bookmark).take(MAX_BOOKMARKS)
            prefs[KEY_BOOKMARKS] = encodeBookmarks(updated)
        }
    }

    suspend fun removeBookmark(url: String) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_BOOKMARKS]?.let(::decodeBookmarks) ?: DEFAULT_BOOKMARKS
            val updated = current.filterNot { it.url == url }
            prefs[KEY_BOOKMARKS] = encodeBookmarks(updated.ifEmpty { DEFAULT_BOOKMARKS })
        }
    }

    suspend fun renameBookmark(url: String, newTitle: String) {
        val cleaned = newTitle.trim()
        if (cleaned.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[KEY_BOOKMARKS]?.let(::decodeBookmarks) ?: DEFAULT_BOOKMARKS
            val updated = current.map { bookmark ->
                if (bookmark.url == url) bookmark.copy(title = cleaned) else bookmark
            }
            prefs[KEY_BOOKMARKS] = encodeBookmarks(updated)
        }
    }

    suspend fun reorderBookmarks(reordered: List<Bookmark>) {
        if (reordered.isEmpty()) return
        dataStore.edit { prefs ->
            prefs[KEY_BOOKMARKS] = encodeBookmarks(reordered.take(MAX_BOOKMARKS))
        }
    }

    companion object {
        const val DEFAULT_HOME_URL = "https://m.youtube.com"
        const val MIN_MIRROR_BRIGHTNESS = 0.05f
        const val MAX_MIRROR_BRIGHTNESS = 1.0f
        const val DEFAULT_MIRROR_BRIGHTNESS = 0.20f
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
        private val KEY_MIRROR_BRIGHTNESS = floatPreferencesKey("mirror_brightness")
        private val KEY_DEBUG_LOGGING = booleanPreferencesKey("debug_logging")
        private val KEY_WHEEL_BUTTON_MODE = stringPreferencesKey("wheel_button_mode")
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
