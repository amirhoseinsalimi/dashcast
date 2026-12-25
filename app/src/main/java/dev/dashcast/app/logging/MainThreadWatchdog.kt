package dev.dashcast.app.logging

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Lightweight main-thread freeze watchdog that runs only while Android Auto or screen
 * mirroring is active. If the main looper fails to process a ping within [stallThresholdMs],
 * it synchronously persists the stack traces of both the main thread and EglMirrorRenderer
 * directly to disk so diagnostics survive even a forced hardware reboot.
 */
class MainThreadWatchdog(
    private val mainLooper: Looper = Looper.getMainLooper(),
    private val checkIntervalMs: Long = 1_000L,
    private val stallThresholdMs: Long = 1_500L
) {

    private val mainHandler = Handler(mainLooper)
    private val active = AtomicBoolean(false)
    private val pingPending = AtomicBoolean(false)
    private val pingSentAtMs = AtomicLong(0L)
    private val lock = Any()

    @Volatile
    private var workerThread: Thread? = null

    private val pingRunnable = Runnable {
        pingPending.set(false)
    }

    fun setActive(shouldRun: Boolean) {
        if (shouldRun) {
            start()
        } else {
            stop()
        }
    }

    fun start() {
        if (!active.compareAndSet(false, true)) return
        synchronized(lock) {
            val thread = Thread(::watchLoop, "DashCastWatchdog").apply {
                isDaemon = true
                start()
            }
            workerThread = thread
        }
    }

    fun stop() {
        if (!active.compareAndSet(true, false)) return
        synchronized(lock) {
            workerThread?.interrupt()
            workerThread = null
        }
        mainHandler.removeCallbacks(pingRunnable)
        pingPending.set(false)
    }

    private fun watchLoop() {
        var reportedCurrentStall = false
        var nextReportAtMs = 0L

        while (active.get()) {
            try {
                if (!pingPending.get()) {
                    if (reportedCurrentStall) {
                        val recoveredAfterMs = (SystemClock.elapsedRealtime() - pingSentAtMs.get()).coerceAtLeast(0L)
                        DashCastLogger.i(
                            LogCategory.APP,
                            "main_thread_recovered",
                            mapOf("stalledMs" to recoveredAfterMs)
                        )
                        reportedCurrentStall = false
                    }
                    pingPending.set(true)
                    val now = SystemClock.elapsedRealtime()
                    pingSentAtMs.set(now)
                    nextReportAtMs = now + stallThresholdMs
                    mainHandler.post(pingRunnable)
                }

                Thread.sleep(checkIntervalMs)
                if (!active.get()) break

                if (pingPending.get()) {
                    val now = SystemClock.elapsedRealtime()
                    if (now >= nextReportAtMs) {
                        val stalledMs = (now - pingSentAtMs.get()).coerceAtLeast(0L)
                        val mainStack = formatStack(mainLooper.thread.stackTrace, maxFrames = 24)
                        val glThread = findThreadByName("EglMirrorRenderer")
                        val glStack = glThread?.let { formatStack(it.stackTrace, maxFrames = 16) } ?: ""

                        DashCastLogger.logSync(
                            level = LogLevel.ERROR,
                            category = LogCategory.APP,
                            event = "main_thread_stall",
                            data = mapOf(
                                "stalledMs" to stalledMs,
                                "mainState" to mainLooper.thread.state.name,
                                "mainStack" to mainStack,
                                "glState" to (glThread?.state?.name ?: "ABSENT"),
                                "glStack" to glStack
                            )
                        )
                        reportedCurrentStall = true
                        nextReportAtMs = now + 3_000L
                    }
                }
            } catch (_: InterruptedException) {
                break
            }
        }
    }

    private fun findThreadByName(name: String): Thread? {
        return runCatching {
            Thread.getAllStackTraces().keys.firstOrNull { it.name == name }
        }.getOrNull()
    }

    private fun formatStack(frames: Array<StackTraceElement>, maxFrames: Int): String {
        return frames.take(maxFrames).joinToString(" <- ") { "${it.className}.${it.methodName}:${it.lineNumber}" }
    }
}
