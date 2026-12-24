package dev.carmirror.app.car

import android.annotation.SuppressLint
import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Display
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import dev.carmirror.app.data.AppPreferences

/**
 * Renders an off-screen Chromium WebView onto a private VirtualDisplay backed
 * directly by the Android Auto host Surface, forwarding car touchscreen gestures.
 */
class VirtualWebViewRenderer(
    private val context: Context,
    initialUrl: String,
    private val onUrlChanged: (String) -> Unit
) : SurfaceCallback {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val displayManager = context.getSystemService(DisplayManager::class.java)

    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: BrowserPresentation? = null

    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var currentUrl = initialUrl

    // Continuous scroll gesture state for smooth dragging on car touchscreens
    private var scrollActive = false
    private var scrollDownTime = 0L
    private var scrollX = 0f
    private var scrollY = 0f
    private val endScrollRunnable = Runnable { endActiveScroll() }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        val surface = surfaceContainer.surface ?: return
        val width = surfaceContainer.width
        val height = surfaceContainer.height
        val dpi = surfaceContainer.dpi.takeIf { it > 0 } ?: 160

        if (width <= 0 || height <= 0) return

        mainHandler.post {
            teardownSurface()

            surfaceWidth = width
            surfaceHeight = height

            val flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or
                DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY

            val vd = displayManager.createVirtualDisplay(
                VIRTUAL_DISPLAY_NAME,
                width,
                height,
                dpi,
                surface,
                flags
            )
            if (vd == null) {
                Log.e(TAG, "Failed to create VirtualDisplay ($width x $height)")
                return@post
            }
            virtualDisplay = vd

            val display = vd.display
            val displayContext = context.createDisplayContext(display)
            val windowContext = runCatching {
                displayContext.createWindowContext(
                    WindowManager.LayoutParams.TYPE_PRIVATE_PRESENTATION,
                    null
                )
            }.getOrDefault(displayContext)

            val browserPresentation = BrowserPresentation(
                outerContext = windowContext,
                display = display,
                initialUrl = currentUrl,
                onUrlLoaded = { url ->
                    currentUrl = url
                    onUrlChanged(url)
                }
            )
            try {
                browserPresentation.show()
                presentation = browserPresentation
            } catch (e: Exception) {
                Log.e(TAG, "Failed to show BrowserPresentation", e)
                vd.release()
                virtualDisplay = null
            }
        }
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        runOnMain {
            teardownSurface()
        }
    }

    override fun onClick(x: Float, y: Float) {
        mainHandler.post {
            endActiveScroll()
            val target = presentation?.touchTarget() ?: return@post
            val now = SystemClock.uptimeMillis()
            val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0)
            val up = MotionEvent.obtain(now, now + 40L, MotionEvent.ACTION_UP, x, y, 0)
            target.dispatchTouchEvent(down)
            target.dispatchTouchEvent(up)
            down.recycle()
            up.recycle()
        }
    }

    override fun onScroll(distanceX: Float, distanceY: Float) {
        mainHandler.post {
            val target = presentation?.touchTarget() ?: return@post
            val now = SystemClock.uptimeMillis()

            if (!scrollActive) {
                scrollActive = true
                scrollDownTime = now
                scrollX = surfaceWidth / 2f
                scrollY = surfaceHeight / 2f
                val down = MotionEvent.obtain(
                    scrollDownTime,
                    now,
                    MotionEvent.ACTION_DOWN,
                    scrollX,
                    scrollY,
                    0
                )
                target.dispatchTouchEvent(down)
                down.recycle()
            }

            // Android Auto passes scroll deltas; moving finger opposite scrolls content naturally
            scrollX = (scrollX - distanceX).coerceIn(1f, (surfaceWidth - 1).coerceAtLeast(1).toFloat())
            scrollY = (scrollY - distanceY).coerceIn(1f, (surfaceHeight - 1).coerceAtLeast(1).toFloat())

            val move = MotionEvent.obtain(
                scrollDownTime,
                now,
                MotionEvent.ACTION_MOVE,
                scrollX,
                scrollY,
                0
            )
            target.dispatchTouchEvent(move)
            move.recycle()

            mainHandler.removeCallbacks(endScrollRunnable)
            mainHandler.postDelayed(endScrollRunnable, SCROLL_IDLE_TIMEOUT_MS)
        }
    }

    override fun onFling(velocityX: Float, velocityY: Float) {
        mainHandler.post {
            val target = presentation?.touchTarget() ?: return@post
            if (scrollActive) {
                endActiveScroll()
            }

            val startX = surfaceWidth / 2f
            val startY = surfaceHeight / 2f
            val dx = (velocityX * 0.12f).coerceIn(-surfaceWidth * 0.4f, surfaceWidth * 0.4f)
            val dy = (velocityY * 0.12f).coerceIn(-surfaceHeight * 0.4f, surfaceHeight * 0.4f)
            val downTime = SystemClock.uptimeMillis()

            val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, startX, startY, 0)
            target.dispatchTouchEvent(down)
            down.recycle()

            val steps = 4
            for (i in 1..steps) {
                val fraction = i / steps.toFloat()
                val eventTime = downTime + i * 16L
                val move = MotionEvent.obtain(
                    downTime,
                    eventTime,
                    MotionEvent.ACTION_MOVE,
                    (startX + dx * fraction).coerceIn(1f, (surfaceWidth - 1).coerceAtLeast(1).toFloat()),
                    (startY + dy * fraction).coerceIn(1f, (surfaceHeight - 1).coerceAtLeast(1).toFloat()),
                    0
                )
                target.dispatchTouchEvent(move)
                move.recycle()
            }

            val up = MotionEvent.obtain(
                downTime,
                downTime + (steps + 1) * 16L,
                MotionEvent.ACTION_UP,
                (startX + dx).coerceIn(1f, (surfaceWidth - 1).coerceAtLeast(1).toFloat()),
                (startY + dy).coerceIn(1f, (surfaceHeight - 1).coerceAtLeast(1).toFloat()),
                0
            )
            target.dispatchTouchEvent(up)
            up.recycle()
        }
    }

    fun loadUrl(url: String) {
        mainHandler.post {
            currentUrl = normalizeUrl(url)
            presentation?.loadUrl(currentUrl)
        }
    }

    fun goBack() {
        mainHandler.post { presentation?.goBack() }
    }

    fun goForward() {
        mainHandler.post { presentation?.goForward() }
    }

    fun reload() {
        mainHandler.post { presentation?.reload() }
    }

    fun loadHome() {
        loadUrl(AppPreferences.DEFAULT_HOME_URL)
    }

    fun destroy() {
        runOnMain { teardownSurface() }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun endActiveScroll() {
        mainHandler.removeCallbacks(endScrollRunnable)
        if (!scrollActive) return
        scrollActive = false

        val target = presentation?.touchTarget() ?: return
        val now = SystemClock.uptimeMillis()
        val up = MotionEvent.obtain(scrollDownTime, now, MotionEvent.ACTION_UP, scrollX, scrollY, 0)
        target.dispatchTouchEvent(up)
        up.recycle()
    }

    private fun teardownSurface() {
        mainHandler.removeCallbacks(endScrollRunnable)
        scrollActive = false

        presentation?.let {
            runCatching { it.dismiss() }
        }
        presentation = null

        virtualDisplay?.let {
            runCatching { it.release() }
        }
        virtualDisplay = null
    }

    companion object {
        private const val TAG = "VirtualWebViewRenderer"
        private const val VIRTUAL_DISPLAY_NAME = "CarMirrorWebDisplay"
        private const val SCROLL_IDLE_TIMEOUT_MS = 160L

        fun normalizeUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return AppPreferences.DEFAULT_HOME_URL
            return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "https://$trimmed"
            }
        }
    }
}

private class BrowserPresentation(
    outerContext: Context,
    display: Display,
    private val initialUrl: String,
    private val onUrlLoaded: (String) -> Unit
) : Presentation(outerContext, display) {

    private lateinit var rootContainer: FrameLayout
    private var webView: WebView? = null
    private var customVideoView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window?.apply {
            setFlags(
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
            )
        }

        rootContainer = FrameLayout(context).apply {
            setBackgroundColor(Color.BLACK)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val wv = WebView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.BLACK)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = false
                displayZoomControls = false
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val scheme = request?.url?.scheme?.lowercase()
                    return scheme != "http" && scheme != "https"
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (!url.isNullOrBlank()) {
                        onUrlLoaded(url)
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view == null) return
                    customVideoView?.let { rootContainer.removeView(it) }
                    customVideoView = view
                    customViewCallback = callback
                    rootContainer.addView(
                        view,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                    webView?.visibility = View.GONE
                }

                override fun onHideCustomView() {
                    customVideoView?.let { rootContainer.removeView(it) }
                    customVideoView = null
                    customViewCallback?.onCustomViewHidden()
                    customViewCallback = null
                    webView?.visibility = View.VISIBLE
                }
            }
        }

        webView = wv
        rootContainer.addView(wv)
        setContentView(rootContainer)
        wv.loadUrl(initialUrl)
    }

    fun touchTarget(): View? = customVideoView ?: webView ?: window?.decorView

    fun loadUrl(url: String) {
        webView?.loadUrl(url)
    }

    fun goBack() {
        if (customVideoView != null) {
            customViewCallback?.onCustomViewHidden()
            return
        }
        webView?.let { if (it.canGoBack()) it.goBack() }
    }

    fun goForward() {
        webView?.let { if (it.canGoForward()) it.goForward() }
    }

    fun reload() {
        webView?.reload()
    }

    override fun onStop() {
        super.onStop()
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        customVideoView = null
        webView?.apply {
            stopLoading()
            loadUrl("about:blank")
            destroy()
        }
        webView = null
    }
}
