package dev.dashcast.app.mirror

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import dev.dashcast.app.data.AspectMode
import dev.dashcast.app.data.CarMode
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Abstraction for the car surface compositor so controller logic can be unit tested
 * independently of hardware EGL contexts.
 */
interface MirrorRendererEngine {
    fun currentMapping(): ViewportMapping?
    fun acquireInputSurface(channel: CarMode, width: Int, height: Int): Surface?
    fun releaseInputSurface(channel: CarMode)
    fun updateSourceSize(channel: CarMode, width: Int, height: Int)
    fun setMirrorPhysicalSize(width: Int, height: Int) {}
    fun setActiveChannel(channel: CarMode)
    fun setAspectMode(mode: AspectMode)
    fun attachOutputSurface(surface: Surface, width: Int, height: Int)
    fun detachOutputSurface()
    fun release()
}

/**
 * Single-producer OpenGL ES 2.0 compositor for Android Auto's Surface.
 *
 * Owns one EGL window surface per Android Auto SurfaceContainer and composites two
 * independent OES SurfaceTexture inputs (Car Browser and Phone Mirror).
 *
 * Always drains incoming SurfaceTexture buffers immediately so SurfaceFlinger's
 * MediaProjection VirtualDisplay never stalls on backpressure, while pacing output
 * draws (30 FPS in Mirror mode, 60 FPS in Browser mode) and monitoring eglSwapBuffers
 * health so slow or dead car surfaces can never freeze the phone.
 */
class EglMirrorRenderer : MirrorRendererEngine {

    private class ChannelState {
        var textureId: Int = 0
        var surfaceTexture: SurfaceTexture? = null
        var inputSurface: Surface? = null
        var width: Int = 0
        var height: Int = 0
        var hasFrame: Boolean = false
        val stMatrix: FloatArray = FloatArray(16)
    }

    private val glThread = HandlerThread("EglMirrorRenderer").apply { start() }
    private val glHandler = Handler(glThread.looper)

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglConfig: EGLConfig? = null
    private var pbufferSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var outputEglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var outputSurfaceRef: Surface? = null
    private var currentBoundSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    private var programId = 0
    private var positionHandle = 0
    private var texCoordHandle = 0
    private var stMatrixHandle = 0
    private var scaleHandle = 0

    private val channels = mapOf(
        CarMode.BROWSER to ChannelState(),
        CarMode.MIRROR to ChannelState()
    )

    private var activeChannel: CarMode = CarMode.BROWSER
    private var destWidth = 0
    private var destHeight = 0
    private var mirrorPhysicalWidth = 0
    private var mirrorPhysicalHeight = 0
    private var aspectMode = AspectMode.FIT
    private var released = false

    // Frame pacing and health telemetry (accessed exclusively on glThread)
    private var lastDrawNanos = 0L
    private var deferredDrawScheduled = false
    private var statsWindowStartMs = 0L
    private var statsFramesIn = 0L
    private var statsFramesDrawn = 0L
    private var statsFramesDropped = 0L
    private var statsSwapErrors = 0L
    private var statsTotalSwapMs = 0L
    private var statsMaxSwapMs = 0L
    private var lastFrameErrorLogMs = 0L
    private var lastSlowSwapLogMs = 0L

    private val deferredDrawRunnable = Runnable {
        deferredDrawScheduled = false
        if (!released && outputEglSurface != EGL14.EGL_NO_SURFACE) {
            drawActiveChannelLocked()
        }
    }

    private val currentMappingRef = AtomicReference<ViewportMapping?>(null)

    private val vertexBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(QUAD_VERTICES.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(QUAD_VERTICES)
        .apply { position(0) }

    private val texCoordBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(QUAD_TEX_COORDS.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(QUAD_TEX_COORDS)
        .apply { position(0) }

    override fun currentMapping(): ViewportMapping? = currentMappingRef.get()

    override fun acquireInputSurface(channel: CarMode, width: Int, height: Int): Surface? {
        if (width <= 0 || height <= 0) return null
        val latch = CountDownLatch(1)
        var result: Surface? = null

        glHandler.post {
            try {
                if (released) return@post
                if (!ensureEglInitialized()) return@post

                val state = channels.getValue(channel)
                releaseChannelLocked(state)

                state.width = width
                state.height = height
                state.hasFrame = false

                val st = SurfaceTexture(state.textureId).apply {
                    setDefaultBufferSize(width, height)
                    setOnFrameAvailableListener({ onChannelFrameAvailable(channel, it) }, glHandler)
                }
                val surface = Surface(st)
                state.surfaceTexture = st
                state.inputSurface = surface
                result = surface

                DashCastLogger.i(
                    LogCategory.EGL,
                    "input_acquired",
                    mapOf("channel" to channel.name, "w" to width, "h" to height)
                )

                if (channel == CarMode.MIRROR) {
                    updateMirrorMappingLocked()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to acquire input surface for $channel", e)
                DashCastLogger.e(
                    LogCategory.EGL,
                    "input_acquire_failed",
                    mapOf("channel" to channel.name, "w" to width, "h" to height),
                    e
                )
            } finally {
                latch.countDown()
            }
        }

        awaitLatch(latch, LATCH_TIMEOUT_MS, "acquireInputSurface_${channel.name}")
        return result
    }

    override fun releaseInputSurface(channel: CarMode) {
        val latch = CountDownLatch(1)
        glHandler.post {
            try {
                val state = channels.getValue(channel)
                val hadSurface = state.surfaceTexture != null || state.inputSurface != null
                releaseChannelLocked(state)
                if (channel == CarMode.MIRROR) {
                    mirrorPhysicalWidth = 0
                    mirrorPhysicalHeight = 0
                    currentMappingRef.set(null)
                }
                if (hadSurface) {
                    DashCastLogger.i(
                        LogCategory.EGL,
                        "input_released",
                        mapOf("channel" to channel.name)
                    )
                }
            } finally {
                latch.countDown()
            }
        }
        awaitLatch(latch, LATCH_TIMEOUT_SHORT_MS, "releaseInputSurface_${channel.name}")
    }

    override fun updateSourceSize(channel: CarMode, width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        val latch = CountDownLatch(1)
        glHandler.post {
            try {
                if (released) return@post
                val state = channels.getValue(channel)
                state.width = width
                state.height = height
                state.surfaceTexture?.setDefaultBufferSize(width, height)
                if (channel == CarMode.MIRROR) {
                    updateMirrorMappingLocked()
                }
                if (activeChannel == channel && state.hasFrame) {
                    scheduleOrDrawLocked(forceNow = true)
                }
            } finally {
                latch.countDown()
            }
        }
        awaitLatch(latch, LATCH_TIMEOUT_SHORT_MS, "updateSourceSize_${channel.name}")
    }

    override fun setMirrorPhysicalSize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        glHandler.post {
            if (released) return@post
            mirrorPhysicalWidth = width
            mirrorPhysicalHeight = height
            updateMirrorMappingLocked()
        }
    }

    override fun setActiveChannel(channel: CarMode) {
        glHandler.post {
            if (released) return@post
            activeChannel = channel
            if (channel == CarMode.MIRROR) {
                updateMirrorMappingLocked()
            }
            scheduleOrDrawLocked(forceNow = true)
        }
    }

    override fun setAspectMode(mode: AspectMode) {
        glHandler.post {
            if (released) return@post
            aspectMode = mode
            updateMirrorMappingLocked()
            if (activeChannel == CarMode.MIRROR) {
                scheduleOrDrawLocked(forceNow = true)
            }
        }
    }

    override fun attachOutputSurface(surface: Surface, width: Int, height: Int) {
        if (!surface.isValid || width <= 0 || height <= 0) return
        val latch = CountDownLatch(1)
        glHandler.post {
            try {
                if (released || !surface.isValid) return@post
                if (!ensureEglInitialized()) return@post
                destroyOutputEglSurfaceLocked()

                destWidth = width
                destHeight = height
                updateMirrorMappingLocked()

                val config = eglConfig ?: return@post
                val attrs = intArrayOf(EGL14.EGL_NONE)
                val created = EGL14.eglCreateWindowSurface(eglDisplay, config, surface, attrs, 0)
                if (created == null || created == EGL14.EGL_NO_SURFACE) {
                    val eglError = EGL14.eglGetError()
                    Log.e(TAG, "Failed to create EGL window surface: $eglError")
                    DashCastLogger.e(
                        LogCategory.EGL,
                        "output_surface_error",
                        mapOf("eglError" to eglError, "w" to width, "h" to height)
                    )
                    return@post
                }
                outputEglSurface = created
                outputSurfaceRef = surface
                if (makeCurrentLocked(outputEglSurface)) {
                    // Disable EGL vsync blocking; frame rate is explicitly paced on glThread.
                    EGL14.eglSwapInterval(eglDisplay, 0)
                }
                resetStatsWindowLocked()
                DashCastLogger.i(
                    LogCategory.EGL,
                    "output_attached",
                    mapOf("w" to width, "h" to height)
                )
                drawActiveChannelLocked()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to attach car output surface", e)
                DashCastLogger.e(
                    LogCategory.EGL,
                    "output_attach_failed",
                    mapOf("w" to width, "h" to height),
                    e
                )
            } finally {
                latch.countDown()
            }
        }
        awaitLatch(latch, LATCH_TIMEOUT_MS, "attachOutputSurface")
    }

    override fun detachOutputSurface() {
        val latch = CountDownLatch(1)
        glHandler.post {
            try {
                flushStatsIfNeededLocked(force = true)
                val hadOutput = outputEglSurface != EGL14.EGL_NO_SURFACE
                glHandler.removeCallbacks(deferredDrawRunnable)
                deferredDrawScheduled = false
                destroyOutputEglSurfaceLocked()
                destWidth = 0
                destHeight = 0
                currentMappingRef.set(null)
                if (hadOutput) {
                    DashCastLogger.i(LogCategory.EGL, "output_detached")
                }
            } finally {
                latch.countDown()
            }
        }
        awaitLatch(latch, LATCH_TIMEOUT_SHORT_MS, "detachOutputSurface")
    }

    override fun release() {
        val latch = CountDownLatch(1)
        glHandler.post {
            try {
                released = true
                glHandler.removeCallbacks(deferredDrawRunnable)
                deferredDrawScheduled = false
                destroyOutputEglSurfaceLocked()
                channels.values.forEach(::releaseChannelLocked)

                if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(
                        eglDisplay,
                        EGL14.EGL_NO_SURFACE,
                        EGL14.EGL_NO_SURFACE,
                        EGL14.EGL_NO_CONTEXT
                    )
                    currentBoundSurface = EGL14.EGL_NO_SURFACE
                    if (pbufferSurface != EGL14.EGL_NO_SURFACE) {
                        EGL14.eglDestroySurface(eglDisplay, pbufferSurface)
                        pbufferSurface = EGL14.EGL_NO_SURFACE
                    }
                    if (eglContext != EGL14.EGL_NO_CONTEXT) {
                        EGL14.eglDestroyContext(eglDisplay, eglContext)
                        eglContext = EGL14.EGL_NO_CONTEXT
                    }
                    EGL14.eglTerminate(eglDisplay)
                    eglDisplay = EGL14.EGL_NO_DISPLAY
                }
                currentMappingRef.set(null)
            } catch (e: Exception) {
                Log.w(TAG, "Error releasing EGL resources", e)
            } finally {
                latch.countDown()
            }
        }
        awaitLatch(latch, LATCH_TIMEOUT_SHORT_MS, "release")
        glThread.quitSafely()
    }

    private fun onChannelFrameAvailable(channel: CarMode, st: SurfaceTexture) {
        if (released) return
        val state = channels.getValue(channel)
        if (state.surfaceTexture !== st) return
        try {
            val targetSurface = if (outputEglSurface != EGL14.EGL_NO_SURFACE) {
                outputEglSurface
            } else {
                pbufferSurface
            }
            if (!makeCurrentLocked(targetSurface)) return

            // Always drain the latest buffer immediately so SurfaceFlinger's VirtualDisplay
            // never backs up or stalls the phone display pipeline.
            st.updateTexImage()
            st.getTransformMatrix(state.stMatrix)
            state.hasFrame = true

            if (activeChannel == channel && outputEglSurface != EGL14.EGL_NO_SURFACE) {
                statsFramesIn++
                scheduleOrDrawLocked(forceNow = false)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error processing frame for $channel", e)
            val nowMs = SystemClock.elapsedRealtime()
            if (nowMs - lastFrameErrorLogMs >= ERROR_LOG_THROTTLE_MS) {
                lastFrameErrorLogMs = nowMs
                DashCastLogger.e(
                    LogCategory.EGL,
                    "frame_error",
                    mapOf("channel" to channel.name),
                    e
                )
            }
        }
    }

    private fun scheduleOrDrawLocked(forceNow: Boolean) {
        if (outputEglSurface == EGL14.EGL_NO_SURFACE || destWidth <= 0 || destHeight <= 0) return

        val nowNanos = SystemClock.elapsedRealtimeNanos()
        val minIntervalNanos = if (activeChannel == CarMode.MIRROR) {
            MIRROR_MIN_FRAME_INTERVAL_NANOS
        } else {
            BROWSER_MIN_FRAME_INTERVAL_NANOS
        }
        val elapsedNanos = nowNanos - lastDrawNanos

        if (forceNow || lastDrawNanos == 0L || elapsedNanos >= minIntervalNanos) {
            if (deferredDrawScheduled) {
                glHandler.removeCallbacks(deferredDrawRunnable)
                deferredDrawScheduled = false
            }
            drawActiveChannelLocked()
        } else {
            statsFramesDropped++
            if (!deferredDrawScheduled) {
                val delayMs = ((minIntervalNanos - elapsedNanos) / 1_000_000L).coerceAtLeast(1L)
                deferredDrawScheduled = true
                glHandler.postDelayed(deferredDrawRunnable, delayMs)
            }
        }
    }

    private fun drawActiveChannelLocked() {
        if (outputEglSurface == EGL14.EGL_NO_SURFACE || destWidth <= 0 || destHeight <= 0) return
        val nativeSurface = outputSurfaceRef
        if (nativeSurface != null && !nativeSurface.isValid) {
            DashCastLogger.w(
                LogCategory.EGL,
                "output_surface_invalid",
                mapOf("channel" to activeChannel.name)
            )
            destroyOutputEglSurfaceLocked()
            return
        }
        if (!makeCurrentLocked(outputEglSurface)) return

        lastDrawNanos = SystemClock.elapsedRealtimeNanos()

        GLES20.glViewport(0, 0, destWidth, destHeight)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        val state = channels.getValue(activeChannel)
        if (!state.hasFrame || state.textureId == 0) {
            swapOutputBuffersLocked()
            return
        }

        val scaleX: Float
        val scaleY: Float
        if (activeChannel == CarMode.MIRROR) {
            val mapping = currentMappingRef.get()
            scaleX = mapping?.glScaleX ?: 1f
            scaleY = mapping?.glScaleY ?: 1f
        } else {
            scaleX = 1f
            scaleY = 1f
        }

        GLES20.glUseProgram(programId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, state.textureId)

        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        GLES20.glEnableVertexAttribArray(texCoordHandle)
        GLES20.glVertexAttribPointer(texCoordHandle, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

        GLES20.glUniformMatrix4fv(stMatrixHandle, 1, false, state.stMatrix, 0)
        GLES20.glUniform2f(scaleHandle, scaleX, scaleY)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(texCoordHandle)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)

        swapOutputBuffersLocked()
    }

    private fun swapOutputBuffersLocked() {
        val swapStartNs = SystemClock.elapsedRealtimeNanos()
        val ok = EGL14.eglSwapBuffers(eglDisplay, outputEglSurface)
        val swapMs = (SystemClock.elapsedRealtimeNanos() - swapStartNs) / 1_000_000L

        statsFramesDrawn++
        statsTotalSwapMs += swapMs
        if (swapMs > statsMaxSwapMs) {
            statsMaxSwapMs = swapMs
        }

        if (!ok) {
            val eglError = EGL14.eglGetError()
            statsSwapErrors++
            Log.e(TAG, "eglSwapBuffers failed: 0x${Integer.toHexString(eglError)}")
            DashCastLogger.e(
                LogCategory.EGL,
                "egl_swap_failed",
                mapOf(
                    "eglError" to eglError,
                    "eglErrorHex" to "0x${Integer.toHexString(eglError)}",
                    "channel" to activeChannel.name,
                    "swapMs" to swapMs
                )
            )
            if (eglError == EGL14.EGL_BAD_SURFACE ||
                eglError == EGL14.EGL_CONTEXT_LOST ||
                eglError == EGL14.EGL_BAD_NATIVE_WINDOW
            ) {
                destroyOutputEglSurfaceLocked()
            }
            return
        }

        if (swapMs >= SLOW_SWAP_WARN_MS) {
            val nowMs = SystemClock.elapsedRealtime()
            if (nowMs - lastSlowSwapLogMs >= ERROR_LOG_THROTTLE_MS) {
                lastSlowSwapLogMs = nowMs
                DashCastLogger.w(
                    LogCategory.EGL,
                    "egl_swap_slow",
                    mapOf("swapMs" to swapMs, "channel" to activeChannel.name)
                )
            }
        }

        flushStatsIfNeededLocked(force = false)
    }

    private fun resetStatsWindowLocked() {
        statsWindowStartMs = SystemClock.elapsedRealtime()
        statsFramesIn = 0L
        statsFramesDrawn = 0L
        statsFramesDropped = 0L
        statsSwapErrors = 0L
        statsTotalSwapMs = 0L
        statsMaxSwapMs = 0L
    }

    private fun flushStatsIfNeededLocked(force: Boolean) {
        val nowMs = SystemClock.elapsedRealtime()
        if (statsWindowStartMs == 0L) {
            statsWindowStartMs = nowMs
            return
        }
        val elapsedMs = nowMs - statsWindowStartMs
        if (!force && elapsedMs < STATS_INTERVAL_MS) return
        if (statsFramesDrawn == 0L && statsFramesIn == 0L && statsSwapErrors == 0L) {
            statsWindowStartMs = nowMs
            return
        }

        val state = channels.getValue(activeChannel)
        val avgSwapMs = if (statsFramesDrawn > 0L) statsTotalSwapMs / statsFramesDrawn else 0L
        DashCastLogger.i(
            LogCategory.EGL,
            "render_stats",
            mapOf(
                "channel" to activeChannel.name,
                "windowMs" to elapsedMs,
                "framesIn" to statsFramesIn,
                "framesDrawn" to statsFramesDrawn,
                "framesDropped" to statsFramesDropped,
                "avgSwapMs" to avgSwapMs,
                "maxSwapMs" to statsMaxSwapMs,
                "swapErrors" to statsSwapErrors,
                "srcW" to state.width,
                "srcH" to state.height,
                "dstW" to destWidth,
                "dstH" to destHeight
            )
        )
        resetStatsWindowLocked()
    }

    private fun updateMirrorMappingLocked() {
        val mirror = channels.getValue(CarMode.MIRROR)
        val mapWidth = if (mirrorPhysicalWidth > 0) mirrorPhysicalWidth else mirror.width
        val mapHeight = if (mirrorPhysicalHeight > 0) mirrorPhysicalHeight else mirror.height
        if (mapWidth > 0 && mapHeight > 0 && destWidth > 0 && destHeight > 0) {
            currentMappingRef.set(
                MirrorCoordinateMapper.compute(
                    sourceWidth = mapWidth,
                    sourceHeight = mapHeight,
                    destWidth = destWidth,
                    destHeight = destHeight,
                    aspectMode = aspectMode
                )
            )
        }
    }

    private fun ensureEglInitialized(): Boolean {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) return true
        return try {
            initEglLocked()
            initGlProgramLocked()
            true
        } catch (e: Exception) {
            Log.e(TAG, "EGL initialization failed", e)
            DashCastLogger.e(LogCategory.EGL, "egl_init_failed", throwable = e)
            false
        }
    }

    private fun initEglLocked() {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(eglDisplay != EGL14.EGL_NO_DISPLAY) { "Unable to get EGL display" }

        val version = IntArray(2)
        check(EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
            "Unable to initialize EGL"
        }

        val configCandidates = listOf(
            "RGBA8888" to intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            ),
            "RGB888" to intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            ),
            "ES2_FALLBACK" to intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE
            )
        )

        var selectedProfile = ""
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        for ((profile, attribs) in configCandidates) {
            val matched = EGL14.eglChooseConfig(eglDisplay, attribs, 0, configs, 0, 1, numConfigs, 0)
            if (matched && numConfigs[0] > 0 && configs[0] != null) {
                eglConfig = configs[0]
                selectedProfile = profile
                break
            }
        }
        check(eglConfig != null) { "Unable to find compatible OpenGL ES 2.0 EGLConfig" }

        val contextAttribs = intArrayOf(
            EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
            EGL14.EGL_NONE
        )
        eglContext = EGL14.eglCreateContext(
            eglDisplay,
            eglConfig,
            EGL14.EGL_NO_CONTEXT,
            contextAttribs,
            0
        )
        check(eglContext != EGL14.EGL_NO_CONTEXT) { "Unable to create EGL context" }

        val pbufferAttribs = intArrayOf(
            EGL14.EGL_WIDTH, 1,
            EGL14.EGL_HEIGHT, 1,
            EGL14.EGL_NONE
        )
        pbufferSurface = EGL14.eglCreatePbufferSurface(eglDisplay, eglConfig, pbufferAttribs, 0)
        makeCurrentLocked(pbufferSurface)
        DashCastLogger.i(
            LogCategory.EGL,
            "egl_initialized",
            mapOf(
                "eglMajor" to version[0],
                "eglMinor" to version[1],
                "configProfile" to selectedProfile
            )
        )
    }

    private fun initGlProgramLocked() {
        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)

        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vertexShader)
        GLES20.glAttachShader(programId, fragmentShader)
        GLES20.glLinkProgram(programId)

        positionHandle = GLES20.glGetAttribLocation(programId, "aPosition")
        texCoordHandle = GLES20.glGetAttribLocation(programId, "aTexCoord")
        stMatrixHandle = GLES20.glGetUniformLocation(programId, "uSTMatrix")
        scaleHandle = GLES20.glGetUniformLocation(programId, "uScale")

        val textures = IntArray(2)
        GLES20.glGenTextures(2, textures, 0)
        channels.getValue(CarMode.BROWSER).textureId = textures[0]
        channels.getValue(CarMode.MIRROR).textureId = textures[1]

        textures.forEach { texId ->
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texId)
            GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_MIN_FILTER,
                GLES20.GL_LINEAR
            )
            GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_MAG_FILTER,
                GLES20.GL_LINEAR
            )
            GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_WRAP_S,
                GLES20.GL_CLAMP_TO_EDGE
            )
            GLES20.glTexParameteri(
                GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                GLES20.GL_TEXTURE_WRAP_T,
                GLES20.GL_CLAMP_TO_EDGE
            )
        }
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
    }

    private fun releaseChannelLocked(state: ChannelState) {
        state.inputSurface?.let { runCatching { it.release() } }
        state.inputSurface = null
        state.surfaceTexture?.let {
            it.setOnFrameAvailableListener(null)
            runCatching { it.release() }
        }
        state.surfaceTexture = null
        state.hasFrame = false
        state.width = 0
        state.height = 0
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        check(status[0] != 0) {
            "Shader compilation failed: ${GLES20.glGetShaderInfoLog(shader)}"
        }
        return shader
    }

    private fun destroyOutputEglSurfaceLocked() {
        outputSurfaceRef = null
        if (outputEglSurface != EGL14.EGL_NO_SURFACE && eglDisplay != EGL14.EGL_NO_DISPLAY) {
            makeCurrentLocked(pbufferSurface)
            EGL14.eglDestroySurface(eglDisplay, outputEglSurface)
            outputEglSurface = EGL14.EGL_NO_SURFACE
        }
    }

    private fun makeCurrentLocked(surface: EGLSurface): Boolean {
        if (eglDisplay == EGL14.EGL_NO_DISPLAY || eglContext == EGL14.EGL_NO_CONTEXT) return false
        if (surface == EGL14.EGL_NO_SURFACE) return false
        if (currentBoundSurface == surface) return true
        val ok = EGL14.eglMakeCurrent(eglDisplay, surface, surface, eglContext)
        if (ok) {
            currentBoundSurface = surface
        } else {
            val eglError = EGL14.eglGetError()
            currentBoundSurface = EGL14.EGL_NO_SURFACE
            val nowMs = SystemClock.elapsedRealtime()
            if (nowMs - lastFrameErrorLogMs >= ERROR_LOG_THROTTLE_MS) {
                lastFrameErrorLogMs = nowMs
                DashCastLogger.e(
                    LogCategory.EGL,
                    "egl_make_current_failed",
                    mapOf("eglError" to eglError, "eglErrorHex" to "0x${Integer.toHexString(eglError)}")
                )
            }
        }
        return ok
    }

    private fun awaitLatch(latch: CountDownLatch, timeoutMs: Long, operation: String) {
        val completed = runCatching { latch.await(timeoutMs, TimeUnit.MILLISECONDS) }.getOrDefault(false)
        if (!completed) {
            DashCastLogger.w(
                LogCategory.EGL,
                "gl_latch_timeout",
                mapOf("op" to operation, "timeoutMs" to timeoutMs)
            )
        }
    }

    companion object {
        private const val TAG = "EglMirrorRenderer"
        private const val MIRROR_MIN_FRAME_INTERVAL_NANOS = 33_333_333L // ~30 FPS cap for MediaProjection
        private const val BROWSER_MIN_FRAME_INTERVAL_NANOS = 16_666_666L // ~60 FPS cap for Car Browser
        private const val STATS_INTERVAL_MS = 15_000L
        private const val SLOW_SWAP_WARN_MS = 100L
        private const val ERROR_LOG_THROTTLE_MS = 5_000L
        private const val LATCH_TIMEOUT_MS = 2_000L
        private const val LATCH_TIMEOUT_SHORT_MS = 1_200L

        private val QUAD_VERTICES = floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, 1f
        )

        private val QUAD_TEX_COORDS = floatArrayOf(
            0f, 0f,
            1f, 0f,
            0f, 1f,
            1f, 1f
        )

        private const val VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec4 aTexCoord;
            uniform mat4 uSTMatrix;
            uniform vec2 uScale;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = vec4(aPosition.x * uScale.x, aPosition.y * uScale.y, 0.0, 1.0);
                vTexCoord = (uSTMatrix * aTexCoord).xy;
            }
        """

        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTexCoord;
            uniform samplerExternalOES sTexture;
            void main() {
                gl_FragColor = texture2D(sTexture, vTexCoord);
            }
        """
    }
}
