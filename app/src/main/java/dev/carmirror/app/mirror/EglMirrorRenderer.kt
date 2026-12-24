package dev.carmirror.app.mirror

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
import dev.carmirror.app.data.AspectMode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Hardware-accelerated OpenGL ES 2.0 renderer that receives VirtualDisplay frames via a
 * SurfaceTexture and renders them onto Android Auto's Surface with aspect-ratio control.
 */
class EglMirrorRenderer : SurfaceTexture.OnFrameAvailableListener {

    private val glThread = HandlerThread("EglMirrorRenderer").apply { start() }
    private val glHandler = Handler(glThread.looper)

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglConfig: EGLConfig? = null
    private var pbufferSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var outputEglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    private var programId = 0
    private var textureId = 0
    private var positionHandle = 0
    private var texCoordHandle = 0
    private var stMatrixHandle = 0
    private var scaleHandle = 0

    private var surfaceTexture: SurfaceTexture? = null
    private var inputSurface: Surface? = null

    private var sourceWidth = 0
    private var sourceHeight = 0
    private var destWidth = 0
    private var destHeight = 0
    private var aspectMode = AspectMode.FIT
    private var hasFrame = false
    private var released = false

    private val stMatrix = FloatArray(16)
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

    fun currentMapping(): ViewportMapping? = currentMappingRef.get()

    fun initializeInputSurface(width: Int, height: Int): Surface? {
        val latch = CountDownLatch(1)
        var result: Surface? = null

        glHandler.post {
            if (released) {
                latch.countDown()
                return@post
            }
            try {
                if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
                    initEgl()
                    initGlProgram()
                }
                sourceWidth = width
                sourceHeight = height
                updateMapping()

                val st = SurfaceTexture(textureId).apply {
                    setDefaultBufferSize(width, height)
                    setOnFrameAvailableListener(this@EglMirrorRenderer, glHandler)
                }
                surfaceTexture = st
                inputSurface = Surface(st)
                result = inputSurface
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize EGL input surface", e)
            } finally {
                latch.countDown()
            }
        }

        latch.await(3, TimeUnit.SECONDS)
        return result
    }

    fun updateSourceSize(width: Int, height: Int) {
        glHandler.post {
            if (released || width <= 0 || height <= 0) return@post
            sourceWidth = width
            sourceHeight = height
            surfaceTexture?.setDefaultBufferSize(width, height)
            updateMapping()
            if (hasFrame) {
                drawFrame()
            }
        }
    }

    fun setAspectMode(mode: AspectMode) {
        glHandler.post {
            if (released) return@post
            aspectMode = mode
            updateMapping()
            if (hasFrame) {
                drawFrame()
            }
        }
    }

    fun attachOutputSurface(surface: Surface, width: Int, height: Int) {
        glHandler.post {
            if (released || eglDisplay == EGL14.EGL_NO_DISPLAY) return@post
            destroyOutputEglSurface()

            destWidth = width
            destHeight = height
            updateMapping()

            val config = eglConfig ?: return@post
            val attrs = intArrayOf(EGL14.EGL_NONE)
            val created = EGL14.eglCreateWindowSurface(eglDisplay, config, surface, attrs, 0)
            if (created == null || created == EGL14.EGL_NO_SURFACE) {
                Log.e(TAG, "Failed to create EGL window surface: ${EGL14.eglGetError()}")
                return@post
            }
            outputEglSurface = created
            if (hasFrame) {
                drawFrame()
            }
        }
    }

    fun detachOutputSurface() {
        val latch = CountDownLatch(1)
        glHandler.post {
            destroyOutputEglSurface()
            destWidth = 0
            destHeight = 0
            currentMappingRef.set(null)
            latch.countDown()
        }
        latch.await(2, TimeUnit.SECONDS)
    }

    override fun onFrameAvailable(st: SurfaceTexture) {
        if (released) return
        try {
            makeCurrent(if (outputEglSurface != EGL14.EGL_NO_SURFACE) outputEglSurface else pbufferSurface)
            st.updateTexImage()
            st.getTransformMatrix(stMatrix)
            hasFrame = true
            if (outputEglSurface != EGL14.EGL_NO_SURFACE) {
                drawFrame()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error processing frame", e)
        }
    }

    fun release() {
        val latch = CountDownLatch(1)
        glHandler.post {
            released = true
            destroyOutputEglSurface()

            inputSurface?.release()
            inputSurface = null

            surfaceTexture?.setOnFrameAvailableListener(null)
            surfaceTexture?.release()
            surfaceTexture = null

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
            latch.countDown()
        }
        latch.await(2, TimeUnit.SECONDS)
        glThread.quitSafely()
    }

    private fun drawFrame() {
        if (outputEglSurface == EGL14.EGL_NO_SURFACE || destWidth <= 0 || destHeight <= 0) return
        makeCurrent(outputEglSurface)

        val mapping = currentMappingRef.get() ?: return

        GLES20.glViewport(0, 0, destWidth, destHeight)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        GLES20.glUseProgram(programId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)

        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        GLES20.glEnableVertexAttribArray(texCoordHandle)
        GLES20.glVertexAttribPointer(texCoordHandle, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

        GLES20.glUniformMatrix4fv(stMatrixHandle, 1, false, stMatrix, 0)
        GLES20.glUniform2f(scaleHandle, mapping.glScaleX, mapping.glScaleY)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(texCoordHandle)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)

        EGL14.eglSwapBuffers(eglDisplay, outputEglSurface)
    }

    private fun updateMapping() {
        if (sourceWidth > 0 && sourceHeight > 0 && destWidth > 0 && destHeight > 0) {
            currentMappingRef.set(
                MirrorCoordinateMapper.compute(
                    sourceWidth = sourceWidth,
                    sourceHeight = sourceHeight,
                    destWidth = destWidth,
                    destHeight = destHeight,
                    aspectMode = aspectMode
                )
            )
        }
    }

    private fun initEgl() {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(eglDisplay != EGL14.EGL_NO_DISPLAY) { "Unable to get EGL display" }

        val version = IntArray(2)
        check(EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
            "Unable to initialize EGL"
        }

        val configAttribs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        check(EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0)) {
            "Unable to find RGB8888 EGLConfig"
        }
        eglConfig = configs[0]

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
        makeCurrent(pbufferSurface)
    }

    private fun initGlProgram() {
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

        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        textureId = textures[0]

        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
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

    private fun destroyOutputEglSurface() {
        if (outputEglSurface != EGL14.EGL_NO_SURFACE && eglDisplay != EGL14.EGL_NO_DISPLAY) {
            makeCurrent(pbufferSurface)
            EGL14.eglDestroySurface(eglDisplay, outputEglSurface)
            outputEglSurface = EGL14.EGL_NO_SURFACE
        }
    }

    private fun makeCurrent(surface: EGLSurface) {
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
