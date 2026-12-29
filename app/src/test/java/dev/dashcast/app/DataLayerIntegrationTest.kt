package dev.dashcast.app

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import dev.dashcast.app.data.AppPreferences
import dev.dashcast.app.data.AspectMode
import dev.dashcast.app.data.Bookmark
import dev.dashcast.app.data.CarCategoryManager
import dev.dashcast.app.data.CarCategorySlot
import dev.dashcast.app.data.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DataLayerIntegrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun appPreferencesPersistAndReadAllSettings() = runTest {
        val testDataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("test_prefs.preferences_pb") }
        )
        val prefs = AppPreferences(testDataStore)

        assertEquals(ThemeMode.SYSTEM, prefs.themeMode.first())
        assertEquals(AspectMode.FIT, prefs.aspectMode.first())
        assertTrue(prefs.keepAwakeDimEnabled.first())
        assertEquals(AppPreferences.DEFAULT_MIRROR_BRIGHTNESS, prefs.mirrorBrightness.first(), 0.001f)
        assertTrue(prefs.debugLoggingEnabled.first())
        assertEquals(AppPreferences.DEFAULT_HOME_URL, prefs.homeUrl.first())
        assertEquals(AppPreferences.DEFAULT_BOOKMARKS, prefs.bookmarks.first())

        prefs.setThemeMode(ThemeMode.DARK)
        prefs.setAspectMode(AspectMode.FILL)
        prefs.setKeepAwakeDimEnabled(false)
        prefs.setMirrorBrightness(0.65f)
        prefs.setDebugLoggingEnabled(false)
        prefs.setHomeUrl("https://example.org")
        prefs.addBookmark(Bookmark("Example", "https://example.org"))

        assertEquals(ThemeMode.DARK, prefs.themeMode.first())
        assertEquals(AspectMode.FILL, prefs.aspectMode.first())
        assertFalse(prefs.keepAwakeDimEnabled.first())
        assertEquals(0.65f, prefs.mirrorBrightness.first(), 0.001f)
        prefs.setMirrorBrightness(0.0f)
        assertEquals(AppPreferences.MIN_MIRROR_BRIGHTNESS, prefs.mirrorBrightness.first(), 0.001f)
        prefs.setMirrorBrightness(2.5f)
        assertEquals(AppPreferences.MAX_MIRROR_BRIGHTNESS, prefs.mirrorBrightness.first(), 0.001f)
        assertFalse(prefs.debugLoggingEnabled.first())
        assertEquals("https://example.org", prefs.homeUrl.first())
        assertTrue(prefs.bookmarks.first().any { it.url == "https://example.org" })

        prefs.renameBookmark("https://example.org", "My Example")
        assertTrue(prefs.bookmarks.first().any { it.url == "https://example.org" && it.title == "My Example" })
        prefs.renameBookmark("https://example.org", "   ")
        assertTrue(prefs.bookmarks.first().any { it.url == "https://example.org" && it.title == "My Example" })

        val reversed = prefs.bookmarks.first().reversed()
        prefs.reorderBookmarks(reversed)
        assertEquals(reversed, prefs.bookmarks.first())
        prefs.reorderBookmarks(emptyList())
        assertEquals(reversed, prefs.bookmarks.first())

        prefs.removeBookmark("https://example.org")
        assertFalse(prefs.bookmarks.first().any { it.url == "https://example.org" })

        // Removing all bookmarks falls back safely to defaults
        AppPreferences.DEFAULT_BOOKMARKS.forEach { prefs.removeBookmark(it.url) }
        assertEquals(AppPreferences.DEFAULT_BOOKMARKS, prefs.bookmarks.first())
    }

    @Test
    fun bookmarkDecodingHandlesMalformedInputGracefully() {
        assertEquals(AppPreferences.DEFAULT_BOOKMARKS, AppPreferences.decodeBookmarks("bad-line\n\t"))
        val sanitized = AppPreferences.encodeBookmarks(listOf(Bookmark("A\tB\nC", "https://a.com")))
        val decoded = AppPreferences.decodeBookmarks(sanitized)
        assertEquals(1, decoded.size)
        assertEquals("A B C", decoded[0].title)
    }

    @Test
    fun categoryManagerSwitchesBetweenWeatherAndNavigation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = CarCategoryManager(context)

        assertEquals(CarCategorySlot.WEATHER, manager.currentSlot())

        manager.selectSlot(CarCategorySlot.NAVIGATION)
        assertEquals(CarCategorySlot.NAVIGATION, manager.currentSlot())

        manager.selectSlot(CarCategorySlot.WEATHER)
        assertEquals(CarCategorySlot.WEATHER, manager.currentSlot())
    }
}
