package dev.dashcast.app

import dev.dashcast.app.car.VirtualWebViewRenderer
import dev.dashcast.app.data.AppPreferences
import dev.dashcast.app.data.Bookmark
import dev.dashcast.app.data.BrowserCommand
import dev.dashcast.app.data.CarConnectionState
import dev.dashcast.app.data.CarMode
import dev.dashcast.app.data.CarSessionRepository
import dev.dashcast.app.data.MirrorState
import org.junit.Assert.assertEquals
import org.junit.Test

class CarSessionRepositoryTest {

    @Test
    fun sessionStartsDisconnectedAndRequiresSafetyConfirmation() {
        val repo = CarSessionRepository()
        assertEquals(CarConnectionState.DISCONNECTED, repo.connectionState.value)

        repo.onCarConnectedLocked()
        assertEquals(CarConnectionState.CONNECTED_LOCKED, repo.connectionState.value)

        repo.onSafetyConfirmed()
        assertEquals(CarConnectionState.CONNECTED_ACTIVE, repo.connectionState.value)

        repo.onCarDisconnected()
        assertEquals(CarConnectionState.DISCONNECTED, repo.connectionState.value)
    }

    @Test
    fun loadUrlCommandSwitchesActiveModeToBrowser() {
        val repo = CarSessionRepository()
        repo.setActiveMode(CarMode.MIRROR)
        repo.setMirrorState(MirrorState.ACTIVE)

        repo.sendCommand(BrowserCommand.LoadUrl("https://example.com"))

        assertEquals(CarMode.BROWSER, repo.activeMode.value)
        assertEquals("https://example.com", repo.currentUrl.value)

        // Blank URL update is safely ignored
        repo.updateCurrentUrl("   ")
        assertEquals("https://example.com", repo.currentUrl.value)
        repo.updateCurrentUrl("https://example.org")
        assertEquals("https://example.org", repo.currentUrl.value)
    }

    @Test
    fun urlNormalizationAddsHttpsAndHandlesBlank() {
        assertEquals(AppPreferences.DEFAULT_HOME_URL, VirtualWebViewRenderer.normalizeUrl("   "))
        assertEquals("https://youtube.com", VirtualWebViewRenderer.normalizeUrl("youtube.com"))
        assertEquals("https://m.youtube.com", VirtualWebViewRenderer.normalizeUrl("https://m.youtube.com"))
        assertEquals("http://example.com", VirtualWebViewRenderer.normalizeUrl("http://example.com"))
    }

    @Test
    fun bookmarksRoundTripEncodeAndDecode() {
        val input = listOf(
            Bookmark("YouTube", "https://m.youtube.com"),
            Bookmark("News", "https://news.ycombinator.com")
        )
        val encoded = AppPreferences.encodeBookmarks(input)
        assertEquals(input, AppPreferences.decodeBookmarks(encoded))
    }
}
