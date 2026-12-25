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
 * independent OES SurfaceTexture inputs (Car Browser and Phone Mirror). Switching modes
 * only selects which texture is drawn, eliminating BufferQueue producer handoff errors.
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
    private var aspectMode = AspectMode.FIT
    private var released = false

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

        latch.await(3, TimeUnit.SECONDS)
        return result
    }

    override fun releaseInputSurface(channel: CarMode) {
        val latch = CountDownLatch(1)
        glHandler.post {
            try {
                val state = channels.getValue(channel)
                releaseChannelLocked(state)
                if (channel == CarMode.MIRROR) {
                    currentMappingRef.set(null)
                }
            } finally {
                latch.countDown()
            }
        }
        latch.await(2, TimeUnit.SECONDS)
    }

    override fun updateSourceSize(channel: CarMode, width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        glHandler.post {
            if (released) return@post
            val state = channels.getValue(channel)
            state.width = width
            state.height = height
            state.surfaceTexture?.setDefaultBufferSize(width, height)
            if (channel == CarMode.MIRROR) {
                updateMirrorMappingLocked()
            }
            if (activeChannel == channel && state.hasFrame) {
                drawActiveChannelLocked()
            }
        }
    }

    override fun setActiveChannel(channel: CarMode) {
        glHandler.post {
            if (released) return@post
            activeChannel = channel
            if (channel == CarMode.MIRROR) {
                updateMirrorMappingLocked()
            }
            drawActiveChannelLocked()
        }
    }

    override fun setAspectMode(mode: AspectMode) {
        glHandler.post {
            if (released) return@post
            aspectMode = mode
            updateMirrorMappingLocked()
            if (activeChannel == CarMode.MIRROR) {
                drawActiveChannelLocked()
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
        latch.await(3, TimeUnit.SECONDS)
    }

    override fun detachOutputSurface() {
        val latch = CountDownLatch(1)
        glHandler.post {
            try {
                destroyOutputEglSurfaceLocked()
                destWidth = 0
                destHeight = 0
                currentMappingRef.set(null)
            } finally {
                latch.countDown()
            }
        }
        latch.await(2, TimeUnit.SECONDS)
    }

    override fun release() {
        val latch = CountDownLatch(1)
        glHandler.post {
            try {
                released = true
                destroyOutputEglSurfaceLocked()
                channels.values.forEach(::releaseChannelLocked)

                if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(
                        eglDisplay,
                        EGL14.EGL_NO_SURFACE,
                        EGL14.EGL_NO_SURFACE,
                        EGL14.EGL_NO_CONTEXT
                    )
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
        latch.await(2, TimeUnit.SECONDS)
        glThread.quitSafely()
    }

    private fun onChannelFrameAvailable(channel: CarMode, st: SurfaceTexture) {
        if (released) return
        val state = channels.getValue(channel)
        if (state.surfaceTexture !== st) return
        try {
            makeCurrentLocked(
                if (outputEglSurface != EGL14.EGL_NO_SURFACE) outputEglSurface else pbufferSurface
            )
            st.updateTexImage()
            st.getTransformMatrix(state.stMatrix)
            state.hasFrame = true
            if (activeChannel == channel && outputEglSurface != EGL14.EGL_NO_SURFACE) {
                drawActiveChannelLocked()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error processing frame for $channel", e)
        }
    }

    private fun drawActiveChannelLocked() {
        if (outputEglSurface == EGL14.EGL_NO_SURFACE || destWidth <= 0 || destHeight <= 0) return
        makeCurrentLocked(outputEglSurface)

        GLES20.glViewport(0, 0, destWidth, destHeight)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        val state = channels.getValue(activeChannel)
        if (!state.hasFrame || state.textureId == 0) {
            EGL14.eglSwapBuffers(eglDisplay, outputEglSurface)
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

        EGL14.eglSwapBuffers(eglDisplay, outputEglSurface)
    }

    private fun updateMirrorMappingLocked() {
        val mirror = channels.getValue(CarMode.MIRROR)
        if (mirror.width > 0 && mirror.height > 0 && destWidth > 0 && destHeight > 0) {
            currentMappingRef.set(
                MirrorCoordinateMapper.compute(
                    sourceWidth = mirror.width,
                    sourceHeight = mirror.height,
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
        if (outputEglSurface != EGL14.EGL_NO_SURFACE && eglDisplay != EGL14.EGL_NO_DISPLAY) {
            makeCurrentLocked(pbufferSurface)
            EGL14.eglDestroySurface(eglDisplay, outputEglSurface)
            outputEglSurface = EGL14.EGL_NO_SURFACE
        }
    }

    private fun makeCurrentLocked(surface: EGLSurface) {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglContext != EGL14.EGL_NO_CONTEXT) {
            EGL14.eglMakeCurrent(eglDisplay, surface, surface, eglContext)
        }
    }

    companion object {
        private const val TAG = "EglMirrorRenderer"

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
