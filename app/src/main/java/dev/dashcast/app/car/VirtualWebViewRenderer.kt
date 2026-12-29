package dev.dashcast.app.car

import android.annotation.SuppressLint
import android.app.Presentation
import android.content.Context
import android.graphics.Bitmap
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
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import dev.dashcast.app.data.AppPreferences
import dev.dashcast.app.data.WheelButtonMode
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory

/**
 * Renders an off-screen Chromium WebView onto a private VirtualDisplay backed by
 * an input Surface (typically owned by EglMirrorRenderer), forwarding car gestures.
 */
class VirtualWebViewRenderer(
    private val context: Context,
    initialUrl: String,
    private val onUrlChanged: (String) -> Unit
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val displayManager = context.getSystemService(DisplayManager::class.java)

    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: BrowserPresentation? = null

    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var currentUrl = normalizeUrl(initialUrl)
    private var wheelButtonMode = WheelButtonMode.TRACK_SKIP

    // Continuous scroll gesture state for smooth dragging on car touchscreens
    private var scrollActive = false
    private var scrollDownTime = 0L
    private var scrollX = 0f
    private var scrollY = 0f
    private val endScrollRunnable = Runnable { endActiveScroll() }

    fun attachSurface(surface: Surface, width: Int, height: Int, dpi: Int) {
        if (!surface.isValid || width <= 0 || height <= 0) return
        val resolvedDpi = dpi.takeIf { it > 0 } ?: 160

        runOnMain {
            teardownSurface()

            surfaceWidth = width
            surfaceHeight = height

            val flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or
                DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY

            val vd = runCatching {
                displayManager.createVirtualDisplay(
                    VIRTUAL_DISPLAY_NAME,
                    width,
                    height,
                    resolvedDpi,
                    surface,
                    flags
                )
            }.onFailure { error ->
                Log.e(TAG, "Failed to create VirtualDisplay ($width x $height)", error)
                DashCastLogger.e(
                    LogCategory.BROWSER,
                    "virtual_display_failed",
                    mapOf("w" to width, "h" to height, "dpi" to resolvedDpi),
                    error
                )
            }.getOrNull() ?: return@runOnMain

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
                initialWheelMode = wheelButtonMode,
                onUrlLoaded = { url ->
                    currentUrl = url
                    onUrlChanged(url)
                }
            )
            runCatching {
                browserPresentation.show()
                presentation = browserPresentation
                DashCastLogger.i(
                    LogCategory.BROWSER,
                    "surface_attached",
                    mapOf("w" to width, "h" to height, "dpi" to resolvedDpi)
                )
            }.onFailure { error ->
                Log.e(TAG, "Failed to show BrowserPresentation", error)
                DashCastLogger.e(
                    LogCategory.BROWSER,
                    "presentation_show_failed",
                    mapOf("w" to width, "h" to height),
                    error
                )
                runCatching { vd.release() }
                virtualDisplay = null
            }
        }
    }

    fun detachSurface() {
        runOnMain { teardownSurface() }
    }

    fun onClick(x: Float, y: Float) {
        if (!x.isFinite() || !y.isFinite()) return
        runOnMain {
            endActiveScroll()
            val target = presentation?.touchTarget() ?: return@runOnMain
            val now = SystemClock.uptimeMillis()
            val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0)
            val up = MotionEvent.obtain(now, now + 40L, MotionEvent.ACTION_UP, x, y, 0)
            runCatching {
                target.dispatchTouchEvent(down)
                target.dispatchTouchEvent(up)
            }
            down.recycle()
            up.recycle()
        }
    }

    fun onScroll(distanceX: Float, distanceY: Float) {
        if (!distanceX.isFinite() || !distanceY.isFinite()) return
        runOnMain {
            val target = presentation?.touchTarget() ?: return@runOnMain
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
                runCatching { target.dispatchTouchEvent(down) }
                down.recycle()
            }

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
            runCatching { target.dispatchTouchEvent(move) }
            move.recycle()

            mainHandler.removeCallbacks(endScrollRunnable)
            mainHandler.postDelayed(endScrollRunnable, SCROLL_IDLE_TIMEOUT_MS)
        }
    }

    fun onFling(velocityX: Float, velocityY: Float) {
        if (!velocityX.isFinite() || !velocityY.isFinite()) return
        runOnMain {
            val target = presentation?.touchTarget() ?: return@runOnMain
            if (scrollActive) {
                endActiveScroll()
            }

            val startX = surfaceWidth / 2f
            val startY = surfaceHeight / 2f
            val dx = (velocityX * 0.12f).coerceIn(-surfaceWidth * 0.4f, surfaceWidth * 0.4f)
            val dy = (velocityY * 0.12f).coerceIn(-surfaceHeight * 0.4f, surfaceHeight * 0.4f)
            val downTime = SystemClock.uptimeMillis()

            val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, startX, startY, 0)
            runCatching { target.dispatchTouchEvent(down) }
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
                runCatching { target.dispatchTouchEvent(move) }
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
            runCatching { target.dispatchTouchEvent(up) }
            up.recycle()
        }
    }

    fun loadUrl(url: String) {
        runOnMain {
            currentUrl = normalizeUrl(url)
            DashCastLogger.i(
                LogCategory.BROWSER,
                "load_url",
                mapOf("url" to DashCastLogger.sanitizeUrl(currentUrl))
            )
            presentation?.loadUrl(currentUrl)
        }
    }

    fun goBack() {
        runOnMain { presentation?.goBack() }
    }

    fun goForward() {
        runOnMain { presentation?.goForward() }
    }

    fun reload() {
        runOnMain { presentation?.reload() }
    }

    fun loadHome() {
        loadUrl(AppPreferences.DEFAULT_HOME_URL)
    }

    fun setWheelButtonMode(mode: WheelButtonMode) {
        runOnMain {
            wheelButtonMode = mode
            presentation?.setWheelButtonMode(mode)
        }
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
        runCatching { target.dispatchTouchEvent(up) }
        up.recycle()
    }

    private fun teardownSurface() {
        mainHandler.removeCallbacks(endScrollRunnable)
        scrollActive = false

        presentation?.let { runCatching { it.dismiss() } }
        presentation = null

        virtualDisplay?.let { runCatching { it.release() } }
        virtualDisplay = null
    }

    companion object {
        private const val TAG = "VirtualWebViewRenderer"
        private const val VIRTUAL_DISPLAY_NAME = "DashCastWebDisplay"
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
    initialWheelMode: WheelButtonMode,
    private val onUrlLoaded: (String) -> Unit
) : Presentation(outerContext, display) {

    private lateinit var rootContainer: FrameLayout
    private var webView: WebView? = null
    private var customVideoView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var wheelButtonMode: WheelButtonMode = initialWheelMode

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window?.setFlags(
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        )

        rootContainer = FrameLayout(context).apply {
            setBackgroundColor(Color.BLACK)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val wv = runCatching {
            WebView(context).apply {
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

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        DashCastLogger.d(
                            LogCategory.BROWSER,
                            "page_started",
                            mapOf("url" to DashCastLogger.sanitizeUrl(url))
                        )
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        if (!url.isNullOrBlank()) {
                            DashCastLogger.i(
                                LogCategory.BROWSER,
                                "page_finished",
                                mapOf("url" to DashCastLogger.sanitizeUrl(url))
                            )
                            onUrlLoaded(url)
                        }
                        injectWheelSeekShim(view, wheelButtonMode)
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            DashCastLogger.w(
                                LogCategory.BROWSER,
                                "web_error",
                                mapOf(
                                    "code" to (error?.errorCode ?: -1),
                                    "desc" to (error?.description?.toString() ?: ""),
                                    "url" to DashCastLogger.sanitizeUrl(request.url?.toString())
                                )
                            )
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: WebResourceResponse?
                    ) {
                        if (request?.isForMainFrame == true) {
                            DashCastLogger.w(
                                LogCategory.BROWSER,
                                "http_error",
                                mapOf(
                                    "status" to (errorResponse?.statusCode ?: -1),
                                    "url" to DashCastLogger.sanitizeUrl(request.url?.toString())
                                )
                            )
                        }
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?
                    ): Boolean {
                        DashCastLogger.e(
                            LogCategory.BROWSER,
                            "render_process_gone",
                            mapOf(
                                "didCrash" to (detail?.didCrash() ?: false),
                                "priority" to (detail?.rendererPriorityAtExit() ?: -1)
                            )
                        )
                        if (view != null && view === webView) {
                            rootContainer.removeView(view)
                            runCatching { view.destroy() }
                            webView = null
                        }
                        return true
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
        }.onFailure { error ->
            Log.e(TAG, "Unable to initialize WebView", error)
            DashCastLogger.e(LogCategory.BROWSER, "webview_init_failed", throwable = error)
        }.getOrNull()

        webView = wv
        if (wv != null) {
            runCatching {
                if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                    WebViewCompat.addDocumentStartJavaScript(
                        wv,
                        buildWheelSeekBootstrapJs(wheelButtonMode),
                        setOf("*")
                    )
                }
            }
            rootContainer.addView(wv)
            wv.loadUrl(initialUrl)
        }
        setContentView(rootContainer)
    }

    fun setWheelButtonMode(mode: WheelButtonMode) {
        wheelButtonMode = mode
        injectWheelSeekShim(webView, mode)
    }

    private fun injectWheelSeekShim(view: WebView?, mode: WheelButtonMode) {
        if (view == null) return
        runCatching {
            view.evaluateJavascript(buildWheelSeekBootstrapJs(mode), null)
        }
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

    companion object {
        private const val TAG = "BrowserPresentation"

        fun buildWheelSeekBootstrapJs(mode: WheelButtonMode): String {
            val modeName = mode.name
            return """
                (function() {
                  var SEEK_DELTA_SEC = 10;
                  if (!window.__dashcastMediaHooked) {
                    window.__dashcastMediaHooked = true;
                    window.__dashcastWheelMode = '$modeName';
                    var origHandlers = { nexttrack: null, previoustrack: null };

                    function findActiveMedia() {
                      var candidates = [];
                      function collect(root) {
                        if (!root || !root.querySelectorAll) return;
                        var media = root.querySelectorAll('video, audio');
                        for (var i = 0; i < media.length; i++) {
                          var el = media[i];
                          if (el.readyState > 0 || el.currentTime > 0 || !el.paused) {
                            candidates.push(el);
                          }
                        }
                        var all = root.querySelectorAll('*');
                        for (var j = 0; j < all.length; j++) {
                          if (all[j].shadowRoot) collect(all[j].shadowRoot);
                        }
                      }
                      collect(document);
                      if (candidates.length === 0) return null;
                      candidates.sort(function(a, b) {
                        var aPlaying = (!a.paused && !a.ended) ? 1 : 0;
                        var bPlaying = (!b.paused && !b.ended) ? 1 : 0;
                        if (aPlaying !== bPlaying) return bPlaying - aPlaying;
                        return ((b.clientWidth || 0) * (b.clientHeight || 0)) - ((a.clientWidth || 0) * (a.clientHeight || 0));
                      });
                      return candidates[0];
                    }

                    function seekActiveMedia(deltaSec) {
                      var el = findActiveMedia();
                      if (!el) return false;
                      var cur = Number.isFinite(el.currentTime) ? el.currentTime : 0;
                      var dur = (Number.isFinite(el.duration) && el.duration > 0) ? el.duration : Infinity;
                      var next = Math.max(0, Math.min(dur, cur + deltaSec));
                      try {
                        el.currentTime = next;
                        if (navigator.mediaSession && navigator.mediaSession.setPositionState && Number.isFinite(el.duration) && el.duration > 0) {
                          navigator.mediaSession.setPositionState({
                            duration: el.duration,
                            playbackRate: el.playbackRate || 1,
                            position: Math.min(el.duration, next)
                          });
                        }
                      } catch (e) {}
                      return true;
                    }

                    if (typeof MediaSession !== 'undefined' && MediaSession.prototype && MediaSession.prototype.setActionHandler) {
                      var nativeSet = MediaSession.prototype.setActionHandler;
                      function makeProxy(action, deltaSec) {
                        return function(details) {
                          if (window.__dashcastWheelMode === 'SEEK_10S') {
                            if (seekActiveMedia(deltaSec)) return;
                          }
                          if (typeof origHandlers[action] === 'function') {
                            return origHandlers[action].call(this, details);
                          }
                        };
                      }
                      var nextProxy = makeProxy('nexttrack', SEEK_DELTA_SEC);
                      var prevProxy = makeProxy('previoustrack', -SEEK_DELTA_SEC);

                      MediaSession.prototype.setActionHandler = function(action, handler) {
                        if (action === 'nexttrack' || action === 'previoustrack') {
                          origHandlers[action] = handler;
                          var eff = (window.__dashcastWheelMode === 'SEEK_10S' || handler != null)
                            ? (action === 'nexttrack' ? nextProxy : prevProxy)
                            : null;
                          return nativeSet.call(this, action, eff);
                        }
                        return nativeSet.call(this, action, handler);
                      };

                      window.__dashcastSyncWheelMode = function(nextMode) {
                        window.__dashcastWheelMode = nextMode;
                        if (!navigator.mediaSession) return;
                        try {
                          if (nextMode === 'SEEK_10S') {
                            nativeSet.call(navigator.mediaSession, 'nexttrack', nextProxy);
                            nativeSet.call(navigator.mediaSession, 'previoustrack', prevProxy);
                          } else {
                            nativeSet.call(navigator.mediaSession, 'nexttrack', origHandlers.nexttrack);
                            nativeSet.call(navigator.mediaSession, 'previoustrack', origHandlers.previoustrack);
                          }
                        } catch (e) {}
                      };

                      document.addEventListener('play', function() {
                        if (window.__dashcastWheelMode === 'SEEK_10S' && navigator.mediaSession) {
                          try {
                            nativeSet.call(navigator.mediaSession, 'nexttrack', nextProxy);
                            nativeSet.call(navigator.mediaSession, 'previoustrack', prevProxy);
                          } catch (e) {}
                        }
                      }, true);
                    }
                  }
                  if (typeof window.__dashcastSyncWheelMode === 'function') {
                    window.__dashcastSyncWheelMode('$modeName');
                  } else {
                    window.__dashcastWheelMode = '$modeName';
                  }
                })();
            """.trimIndent()
        }
    }
}
