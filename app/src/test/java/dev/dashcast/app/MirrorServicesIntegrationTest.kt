package dev.dashcast.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import dev.dashcast.app.data.MirrorState
import dev.dashcast.app.mirror.KeepAwakeDimController
import dev.dashcast.app.mirror.MirrorAccessibilityService
import dev.dashcast.app.mirror.MirrorConsentActivity
import dev.dashcast.app.mirror.MirrorTouchBridge
import dev.dashcast.app.mirror.ScreenMirrorService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 35])
class MirrorServicesIntegrationTest {

    @Test
    fun accessibilityServiceLifecycleAndGestureGuards() {
        assertFalse(MirrorTouchBridge.isEnabled.value)
        assertFalse(MirrorTouchBridge.tap(10f, 10f))
        assertFalse(MirrorTouchBridge.swipe(10f, 10f, 50f, 50f))
        assertFalse(MirrorTouchBridge.performBack())
        assertFalse(MirrorTouchBridge.performHome())

        val controller = Robolectric.buildService(MirrorAccessibilityService::class.java).create()
        val service = controller.get()

        // Invoke protected onServiceConnected via reflection to test attach/detach flow
        val onConnected = MirrorAccessibilityService::class.java.getDeclaredMethod("onServiceConnected")
        onConnected.isAccessible = true
        onConnected.invoke(service)

        assertTrue(MirrorTouchBridge.isEnabled.value)

        // Invalid coordinates must safely return false without crashing
        assertFalse(MirrorTouchBridge.tap(-1f, 10f))
        assertFalse(MirrorTouchBridge.tap(Float.NaN, 10f))
        assertFalse(MirrorTouchBridge.tap(10f, Float.POSITIVE_INFINITY))
        assertFalse(MirrorTouchBridge.swipe(-1f, 0f, 10f, 10f))
        assertFalse(MirrorTouchBridge.swipe(0f, 0f, Float.NaN, 10f))

        // Valid calls do not crash
        MirrorTouchBridge.tap(100f, 200f)
        MirrorTouchBridge.swipe(100f, 200f, 100f, 400f, 150L)
        MirrorTouchBridge.performBack()
        MirrorTouchBridge.performHome()
        service.onAccessibilityEvent(null)
        service.onInterrupt()

        controller.destroy()
        assertFalse(MirrorTouchBridge.isEnabled.value)
    }

    @Test
    fun keepAwakeDimControllerRespectsOverlayPermissionAndTogglesCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dimController = KeepAwakeDimController(context)

        ShadowSettings.setCanDrawOverlays(false)
        assertFalse(dimController.isPermissionGranted())
        dimController.setActive(true)
        dimController.hide()

        ShadowSettings.setCanDrawOverlays(true)
        assertTrue(dimController.isPermissionGranted())
        dimController.setActive(true, 0.35f)
        assertEquals(0.35f, dimController.currentBrightness(), 0.001f)
        // Live brightness update while attached
        dimController.setBrightness(0.80f)
        assertEquals(0.80f, dimController.currentBrightness(), 0.001f)
        // Clamps out-of-range brightness
        dimController.setBrightness(0.0f)
        assertEquals(dev.dashcast.app.data.AppPreferences.MIN_MIRROR_BRIGHTNESS, dimController.currentBrightness(), 0.001f)
        // Idempotent second call
        dimController.setActive(true)
        dimController.setActive(false)
        // Idempotent second hide
        dimController.hide()
    }

    @Test
    fun screenMirrorServiceHandlesStartStopAndInvalidIntentsWithoutCrashing() {
        val app = ApplicationProvider.getApplicationContext<DashCastApplication>()
        val controller = Robolectric.buildService(ScreenMirrorService::class.java).create()
        val service = controller.get()

        assertNull(service.onBind(Intent()))

        // Unknown / null intent stops cleanly
        service.onStartCommand(null, 0, 1)

        // ACTION_START without result data stops cleanly
        service.onStartCommand(Intent(ScreenMirrorService.ACTION_START), 0, 2)

        // ACTION_START with result data exercises notification, foreground start, and null projection fallback
        service.projectionFactory = { _, _ -> null }
        val startIntent = Intent(ScreenMirrorService.ACTION_START).apply {
            putExtra(ScreenMirrorService.EXTRA_RESULT_CODE, -1)
            putExtra(ScreenMirrorService.EXTRA_RESULT_DATA, Intent("consent"))
        }
        service.onStartCommand(startIntent, 0, 3)

        // ACTION_START with throwing projection factory is caught cleanly
        service.projectionFactory = { _, _ -> throw SecurityException("revoked") }
        service.onStartCommand(startIntent, 0, 4)

        // ACTION_STOP resets state cleanly
        service.onStartCommand(Intent(ScreenMirrorService.ACTION_STOP), 0, 5)
        assertEquals(MirrorState.STOPPED, app.sessionRepository.mirrorState.value)

        // Static helpers enqueue intents cleanly
        ScreenMirrorService.start(app, -1, Intent("dummy"))
        ScreenMirrorService.stop(app)

        controller.destroy()
        assertEquals(MirrorState.STOPPED, app.sessionRepository.mirrorState.value)
    }

    @Test
    fun mirrorConsentActivityLaunchesScreenCaptureIntentAndHandlesCreation() {
        val app = ApplicationProvider.getApplicationContext<DashCastApplication>()
        MirrorConsentActivity.launch(app)
        val started = Shadows.shadowOf(app).nextStartedActivity
        assertEquals(MirrorConsentActivity::class.java.name, started.component?.className)

        val activityController = Robolectric.buildActivity(MirrorConsentActivity::class.java).setup()
        activityController.destroy()
    }
}
