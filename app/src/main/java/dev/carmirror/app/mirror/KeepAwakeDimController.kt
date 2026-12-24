package dev.carmirror.app.mirror

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Keeps the phone screen awake and dims physical display brightness to minimum using a
 * 1x1 transparent, non-touchable overlay window. This prevents Android 16+ lock-screen
 * termination of MediaProjection and reduces OLED wear without adding black pixels to
 * the captured framebuffer.
 */
class KeepAwakeDimController(private val context: Context) {

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var anchorView: View? = null

    fun isPermissionGranted(): Boolean = Settings.canDrawOverlays(context)

    fun setActive(active: Boolean) {
        if (active) {
            show()
        } else {
            hide()
        }
    }

    private fun show() {
        if (anchorView != null || !isPermissionGranted()) return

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
            screenBrightness = MIN_DIM_BRIGHTNESS
        }

        runCatching {
            windowManager.addView(view, params)
            anchorView = view
        }.onFailure { error ->
            Log.w(TAG, "Unable to attach keep-awake dim anchor", error)
        }
    }

    fun hide() {
        val view = anchorView ?: return
        anchorView = null
        runCatching {
            windowManager.removeViewImmediate(view)
        }.onFailure { error ->
            Log.w(TAG, "Unable to remove keep-awake dim anchor", error)
        }
    }

    companion object {
        private const val TAG = "KeepAwakeDimController"
        private const val MIN_DIM_BRIGHTNESS = 0.01f
    }
}
