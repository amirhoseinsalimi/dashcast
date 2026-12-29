package dev.dashcast.app

import android.app.ApplicationExitInfo
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory
import dev.dashcast.app.logging.LogLevel
import kotlin.coroutines.EmptyCoroutineContext
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DashCastLoggerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @After
    fun tearDown() {
        DashCastLogger.setEnabled(true)
    }

    @Test
    fun writesFilterableJsonLinesRotatesExportsAndClears() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val logsDir = tempFolder.newFolder("logs")
        DashCastLogger.init(context, customLogsDir = logsDir, maxFileBytes = 2048L)
        DashCastLogger.setEnabled(true)
        DashCastLogger.clear()

        DashCastLogger.d(LogCategory.UI, "route_changed", mapOf("route" to "HOME"))
        DashCastLogger.i(LogCategory.CAR, "safety_confirmed", mapOf("slot" to "WEATHER"))
        DashCastLogger.w(LogCategory.BROWSER, "http_error", mapOf("status" to 503))
        DashCastLogger.e(
            LogCategory.EGL,
            "egl_error",
            mapOf("code" to 12301),
            IllegalStateException("bad surface")
        )
        // Write enough entries to trigger rolling rotation while keeping all 14 events in the 5-file window
        repeat(10) { idx ->
            DashCastLogger.i(LogCategory.MIRROR, "heartbeat", mapOf("tick" to idx, "payload" to "0123456789abcdef"))
        }

        val exported = ByteArrayOutputStream()
        val writtenBytes = DashCastLogger.exportTo(exported)
        assertTrue(writtenBytes > 0L)
        assertTrue(DashCastLogger.totalLogBytes() > 0L)

        val lines = exported.toString(Charsets.UTF_8.name()).trim().lines()
        assertTrue(lines.size >= 14)

        val parsed = lines.map { JSONObject(it) }
        assertEquals("route_changed", parsed.first().getString("ev"))
        assertEquals("UI", parsed.first().getString("cat"))
        assertEquals("DEBUG", parsed.first().getString("lvl"))

        val errorRecord = parsed.first { it.getString("ev") == "egl_error" }
        assertEquals("ERROR", errorRecord.getString("lvl"))
        val errorData = errorRecord.getJSONObject("data")
        assertEquals("IllegalStateException", errorData.getString("errorType"))
        assertEquals("bad surface", errorData.getString("errorMessage"))
        assertTrue(errorData.getString("stack").contains("IllegalStateException"))

        val shareFile = DashCastLogger.prepareShareFile()
        assertNotNull(shareFile)
        assertTrue(shareFile!!.length() > 0L)

        // Disabled logger ignores new entries
        DashCastLogger.setEnabled(false)
        assertFalse(DashCastLogger.isEnabled())
        DashCastLogger.clear()
        DashCastLogger.i(LogCategory.APP, "ignored_event")
        DashCastLogger.flush()
        assertEquals(0L, DashCastLogger.totalLogBytes())
    }

    @Test
    fun sanitizeUrlStripsQueryParametersAndFragments() {
        assertEquals(
            "https://www.youtube.com/watch",
            DashCastLogger.sanitizeUrl("https://www.youtube.com/watch?v=abc123&token=secret#t=42")
        )
        assertEquals(
            "https://example.org/path",
            DashCastLogger.sanitizeUrl("https://user:pass@example.org/path?key=123")
        )
        assertEquals("", DashCastLogger.sanitizeUrl("   "))
        assertEquals("not a url", DashCastLogger.sanitizeUrl("not a url?secret=1"))
    }

    @Test
    fun environmentSnapshotAndDisplayPathReturnStructuredMetadata() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val logsDir = tempFolder.newFolder("env_logs")
        DashCastLogger.init(context, customLogsDir = logsDir)

        val snapshot = DashCastLogger.environmentSnapshot(
            appVersion = "0.1.0",
            versionCode = 1,
            slot = "WEATHER",
            overlayGranted = true,
            accessibilityEnabled = false
        )
        assertEquals("0.1.0", snapshot["appVersion"])
        assertEquals(33, snapshot["sdkInt"])
        assertEquals("WEATHER", snapshot["slot"])
        assertNotNull(snapshot["pid"])
        assertTrue(DashCastLogger.displayPath().isNotBlank())
        assertEquals("CRASH", DashCastLogger.exitReasonName(ApplicationExitInfo.REASON_CRASH))
        assertEquals("ANR", DashCastLogger.exitReasonName(ApplicationExitInfo.REASON_ANR))
        assertEquals("LOW_MEMORY", DashCastLogger.exitReasonName(ApplicationExitInfo.REASON_LOW_MEMORY))

        // CoroutineExceptionHandler synchronously records CRASH entries
        DashCastLogger.clear()
        val handler = DashCastLogger.coroutineExceptionHandler("testScope")
        handler.handleException(EmptyCoroutineContext, IllegalStateException("boom"))
        val exported = ByteArrayOutputStream()
        DashCastLogger.exportTo(exported)
        val content = exported.toString(Charsets.UTF_8.name())
        assertTrue(content.contains("uncaught_coroutine_exception"))
        assertTrue(content.contains("testScope"))
        assertTrue(content.contains("boom"))
    }
}
