package dev.dashcast.app.mirror

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import dev.dashcast.app.data.AppPreferences
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory

/**
 * Keeps the phone screen awake and sets physical display brightness using a 1x1 transparent,
 * non-touchable overlay window. Prevents Android 16+ lock-screen termination of MediaProjection
 * and reduces OLED wear without darkening the captured car framebuffer, while letting the user
 * choose a comfortable phone brightness level in Settings.
 */
class KeepAwakeDimController(private val context: Context) {

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var anchorView: View? = null
    private var anchorParams: WindowManager.LayoutParams? = null
    private var currentBrightness: Float = AppPreferences.DEFAULT_MIRROR_BRIGHTNESS

    fun isPermissionGranted(): Boolean = Settings.canDrawOverlays(context)

    fun currentBrightness(): Float = currentBrightness

    fun setBrightness(brightness: Float) {
        val clamped = brightness.coerceIn(
            AppPreferences.MIN_MIRROR_BRIGHTNESS,
            AppPreferences.MAX_MIRROR_BRIGHTNESS
        )
        if (clamped == currentBrightness) return
        currentBrightness = clamped

        val view = anchorView ?: return
        val params = anchorParams ?: return
        params.screenBrightness = clamped
        runCatching {
            windowManager.updateViewLayout(view, params)
            DashCastLogger.i(
                LogCategory.MIRROR,
                "dim_overlay_brightness_updated",
                mapOf("brightness" to clamped)
            )
        }.onFailure { error ->
            Log.w(TAG, "Unable to update keep-awake dim brightness", error)
            DashCastLogger.w(
                LogCategory.MIRROR,
                "dim_overlay_brightness_update_failed",
                mapOf("brightness" to clamped),
                error
            )
        }
    }

    fun setActive(active: Boolean, brightness: Float = currentBrightness) {
        currentBrightness = brightness.coerceIn(
            AppPreferences.MIN_MIRROR_BRIGHTNESS,
            AppPreferences.MAX_MIRROR_BRIGHTNESS
        )
        if (active) {
            if (anchorView != null) {
                val view = anchorView
                val params = anchorParams
                if (view != null && params != null && params.screenBrightness != currentBrightness) {
                    params.screenBrightness = currentBrightness
                    runCatching { windowManager.updateViewLayout(view, params) }
                }
            } else {
                show()
            }
        } else {
            hide()
        }
    }

    private fun show() {
        if (anchorView != null) return
        if (!isPermissionGranted()) {
            DashCastLogger.d(LogCategory.MIRROR, "dim_overlay_skipped_no_perm")
            return
        }

        val view = View(context)
        val params = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            screenBrightness = currentBrightness
        }

        runCatching {
            windowManager.addView(view, params)
            anchorView = view
            anchorParams = params
            DashCastLogger.i(
                LogCategory.MIRROR,
                "dim_overlay_attached",
                mapOf("brightness" to currentBrightness)
            )
        }.onFailure { error ->
            Log.w(TAG, "Unable to attach keep-awake dim anchor", error)
            DashCastLogger.w(LogCategory.MIRROR, "dim_overlay_failed", throwable = error)
        }
    }

    fun hide() {
        val view = anchorView ?: return
        anchorView = null
        anchorParams = null
        runCatching {
            windowManager.removeViewImmediate(view)
            DashCastLogger.i(LogCategory.MIRROR, "dim_overlay_detached")
        }.onFailure { error ->
            Log.w(TAG, "Unable to remove keep-awake dim anchor", error)
            DashCastLogger.w(LogCategory.MIRROR, "dim_overlay_remove_failed", throwable = error)
        }
    }

    companion object {
        private const val TAG = "KeepAwakeDimController"
    }
}
