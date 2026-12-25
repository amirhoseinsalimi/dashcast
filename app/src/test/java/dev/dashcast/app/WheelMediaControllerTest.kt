package dev.dashcast.app

import android.content.Context
import android.provider.Settings
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import dev.dashcast.app.data.AppPreferences
import dev.dashcast.app.data.WheelButtonMode
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory
import dev.dashcast.app.logging.LogLevel
import dev.dashcast.app.media.DashCastMediaListenerService
import dev.dashcast.app.media.WheelMediaController
import dev.dashcast.app.mirror.ScreenMirrorService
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
class WheelMediaControllerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun computeTargetSeekPositionExtrapolatesPlayingTimeAndClampsToBounds() {
        // Playing at 1.0x for 2.5s since last position 20s -> current = 22.5s, +10s = 32.5s
        assertEquals(
            32_500L,
            WheelMediaController.computeTargetSeekPositionMs(
                basePositionMs = 20_000L,
                lastUpdateElapsedMs = 1_000L,
                nowElapsedMs = 3_500L,
                playbackSpeed = 1.0f,
                isPlaying = true,
                durationMs = 120_000L,
                deltaMs = 10_000L
            )
        )

        // Playing at 2.0x for 3s since 10s -> current = 16s, -10s = 6s
        assertEquals(
            6_000L,
            WheelMediaController.computeTargetSeekPositionMs(
                basePositionMs = 10_000L,
                lastUpdateElapsedMs = 5_000L,
                nowElapsedMs = 8_000L,
                playbackSpeed = 2.0f,
                isPlaying = true,
                durationMs = 120_000L,
                deltaMs = -10_000L
            )
        )

        // Paused does not extrapolate elapsed wall-clock time
        assertEquals(
            15_000L,
            WheelMediaController.computeTargetSeekPositionMs(
                basePositionMs = 25_000L,
                lastUpdateElapsedMs = 1_000L,
                nowElapsedMs = 99_000L,
                playbackSpeed = 1.0f,
                isPlaying = false,
                durationMs = 120_000L,
                deltaMs = -10_000L
            )
        )

        // Clamps to 0 when seeking before start
        assertEquals(
            0L,
            WheelMediaController.computeTargetSeekPositionMs(
                basePositionMs = 3_000L,
                lastUpdateElapsedMs = 1_000L,
                nowElapsedMs = 1_000L,
                playbackSpeed = 1.0f,
                isPlaying = false,
                durationMs = 60_000L,
                deltaMs = -10_000L
            )
        )

        // Clamps to duration when seeking past end
        assertEquals(
            60_000L,
            WheelMediaController.computeTargetSeekPositionMs(
                basePositionMs = 55_000L,
                lastUpdateElapsedMs = 1_000L,
                nowElapsedMs = 1_000L,
                playbackSpeed = 1.0f,
                isPlaying = false,
                durationMs = 60_000L,
                deltaMs = 10_000L
            )
        )

        // Unknown duration (<= 0) does not clamp upper bound
        assertEquals(
            20_000L,
            WheelMediaController.computeTargetSeekPositionMs(
                basePositionMs = 10_000L,
                lastUpdateElapsedMs = 0L,
                nowElapsedMs = 5_000L,
                playbackSpeed = 1.0f,
                isPlaying = true,
                durationMs = 0L,
                deltaMs = 10_000L
            )
        )
    }

    @Test
    fun notificationListenerPermissionDetectionMatchesFullAndShortComponentNames() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", "")
        assertFalse(DashCastMediaListenerService.isPermissionGranted(context))

        val shortName = DashCastMediaListenerService.componentName(context).flattenToShortString()
        Settings.Secure.putString(
            context.contentResolver,
            "enabled_notification_listeners",
            "com.other/com.other.Listener:$shortName"
        )
        assertTrue(DashCastMediaListenerService.isPermissionGranted(context))

        val fullName = DashCastMediaListenerService.componentName(context).flattenToString()
        Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", fullName)
        assertTrue(DashCastMediaListenerService.isPermissionGranted(context))
    }

    @Test
    fun adaptiveCaptureLongEdgeScalesSensiblyForCarDisplays() {
        assertEquals(1280, ScreenMirrorService.computeAdaptiveLongEdge(0, 0))
        assertEquals(1280, ScreenMirrorService.computeAdaptiveLongEdge(800, 400))
        assertEquals(1280, ScreenMirrorService.computeAdaptiveLongEdge(1280, 720))
        assertEquals(1600, ScreenMirrorService.computeAdaptiveLongEdge(1600, 900))
        assertEquals(1920, ScreenMirrorService.computeAdaptiveLongEdge(2560, 1440))
    }

    @Test
    fun wheelButtonPreferenceRoundTripsAndLoggerSyncWrites() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("wheel_prefs.preferences_pb") }
        )
        val prefs = AppPreferences(dataStore)
        assertEquals(WheelButtonMode.TRACK_SKIP, prefs.wheelButtonMode.first())
        prefs.setWheelButtonMode(WheelButtonMode.SEEK_10S)
        assertEquals(WheelButtonMode.SEEK_10S, prefs.wheelButtonMode.first())
        prefs.setWheelButtonMode(WheelButtonMode.TRACK_SKIP)
        assertEquals(WheelButtonMode.TRACK_SKIP, prefs.wheelButtonMode.first())

        val context = ApplicationProvider.getApplicationContext<Context>()
        val logsDir = tempFolder.newFolder("sync_logs")
        DashCastLogger.init(context, customLogsDir = logsDir)
        DashCastLogger.logSync(
            LogLevel.WARN,
            LogCategory.MEDIA,
            "sync_test_event",
            mapOf("deltaMs" to WheelMediaController.SEEK_DELTA_MS)
        )
        assertTrue(DashCastLogger.totalLogBytes() > 0L)
    }
}
