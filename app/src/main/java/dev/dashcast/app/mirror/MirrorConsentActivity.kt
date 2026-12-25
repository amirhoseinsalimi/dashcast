package dev.dashcast.app.mirror

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory

/**
 * Lightweight transparent activity that requests per-session MediaProjection consent
 * (Android 13+ compatible, defaulting to full-display capture on Android 14+) and starts
 * ScreenMirrorService.
 */
class MirrorConsentActivity : ComponentActivity() {

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        val granted = result.resultCode == Activity.RESULT_OK && data != null
        DashCastLogger.i(
            LogCategory.MIRROR,
            "consent_result",
            mapOf("granted" to granted, "resultCode" to result.resultCode)
        )
        if (granted) {
            ScreenMirrorService.start(this, result.resultCode, data)
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val projectionManager = getSystemService(MediaProjectionManager::class.java)
        val consentIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            projectionManager.createScreenCaptureIntent(
                MediaProjectionConfig.createConfigForDefaultDisplay()
            )
        } else {
            projectionManager.createScreenCaptureIntent()
        }
        DashCastLogger.i(
            LogCategory.MIRROR,
            "consent_launched",
            mapOf("sdkInt" to Build.VERSION.SDK_INT)
        )
        captureLauncher.launch(consentIntent)
    }

    companion object {
        fun launch(context: Context) {
            val intent = Intent(context, MirrorConsentActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}
