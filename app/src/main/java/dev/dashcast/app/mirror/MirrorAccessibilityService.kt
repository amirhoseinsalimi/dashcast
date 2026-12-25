package dev.dashcast.app.mirror

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

/**
 * Thread-safe bridge between Android Auto's SurfaceCallback and the optional
 * MirrorAccessibilityService for bidirectional car-to-phone touch control.
 */
object MirrorTouchBridge {

    private var serviceRef: WeakReference<MirrorAccessibilityService>? = null

    private val _isEnabled = MutableStateFlow(false)
    val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    internal fun attach(service: MirrorAccessibilityService) {
        serviceRef = WeakReference(service)
        _isEnabled.value = true
        DashCastLogger.i(LogCategory.MIRROR, "touch_service_connected")
    }

    internal fun detach(service: MirrorAccessibilityService) {
        if (serviceRef?.get() === service) {
            serviceRef = null
            _isEnabled.value = false
            DashCastLogger.i(LogCategory.MIRROR, "touch_service_disconnected")
        }
    }

    fun tap(x: Float, y: Float): Boolean {
        val service = serviceRef?.get() ?: return false
        return service.dispatchTap(x, y)
    }

    fun swipe(startX: Float, startY: Float, endX: Float, endY: Float, durationMs: Long = 140L): Boolean {
        val service = serviceRef?.get() ?: return false
        return service.dispatchSwipe(startX, startY, endX, endY, durationMs)
    }

    fun performBack(): Boolean {
        val service = serviceRef?.get() ?: return false
        return runCatching {
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        }.getOrDefault(false)
    }

    fun performHome(): Boolean {
        val service = serviceRef?.get() ?: return false
        return runCatching {
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        }.getOrDefault(false)
    }
}

class MirrorAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        MirrorTouchBridge.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Gesture-only service; no screen content inspection is performed.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        MirrorTouchBridge.detach(this)
        super.onDestroy()
    }

    fun dispatchTap(x: Float, y: Float): Boolean {
        if (!x.isFinite() || !y.isFinite() || x < 0f || y < 0f) return false
        return runCatching {
            val path = Path().apply { moveTo(x, y) }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 45L)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            dispatchGesture(gesture, null, null)
        }.getOrDefault(false)
    }

    fun dispatchSwipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long
    ): Boolean {
        if (!startX.isFinite() || !startY.isFinite() || !endX.isFinite() || !endY.isFinite()) {
            return false
        }
        if (startX < 0f || startY < 0f || endX < 0f || endY < 0f) return false
        return runCatching {
            val path = Path().apply {
                moveTo(startX, startY)
                lineTo(endX, endY)
            }
            val stroke = GestureDescription.StrokeDescription(
                path,
                0L,
                durationMs.coerceIn(50L, 600L)
            )
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            dispatchGesture(gesture, null, null)
        }.getOrDefault(false)
    }
}
