package dev.carmirror.app

import dev.carmirror.app.car.VirtualWebViewRenderer
import dev.carmirror.app.data.AppPreferences
import dev.carmirror.app.data.CarConnectionState
import dev.carmirror.app.data.CarSessionRepository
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
    fun urlNormalizationAddsHttpsAndHandlesBlank() {
        assertEquals(AppPreferences.DEFAULT_HOME_URL, VirtualWebViewRenderer.normalizeUrl("   "))
        assertEquals("https://youtube.com", VirtualWebViewRenderer.normalizeUrl("youtube.com"))
        assertEquals("https://m.youtube.com", VirtualWebViewRenderer.normalizeUrl("https://m.youtube.com"))
        assertEquals("http://example.com", VirtualWebViewRenderer.normalizeUrl("http://example.com"))
    }
}
