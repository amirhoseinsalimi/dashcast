package dev.carmirror.app.mirror

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/**
 * Lightweight transparent activity that requests per-session MediaProjection consent
 * (defaulting to full-display capture on Android 15+) and starts ScreenMirrorService.
 */
class MirrorConsentActivity : ComponentActivity() {

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            ScreenMirrorService.start(this, result.resultCode, data)
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val projectionManager = getSystemService(MediaProjectionManager::class.java)
        val config = MediaProjectionConfig.createConfigForDefaultDisplay()
        val consentIntent = projectionManager.createScreenCaptureIntent(config)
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
