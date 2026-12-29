package dev.dashcast.app.logging

import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.os.Process
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.URI
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class LogLevel {
    DEBUG,
    INFO,
    WARN,
    ERROR
}

enum class LogCategory {
    APP,
    CAR,
    BROWSER,
    MIRROR,
    EGL,
    MEDIA,
    UI,
    CRASH
}

/**
 * Local, zero-permission structured NDJSON (.jsonl) debug logger.
 *
 * Writes one JSON object per line into app-specific external storage
 * (`Android/data/dev.dashcast.app/files/logs/`), with automatic rolling rotation
 * capped at 5 MB and automatic URL query/fragment redaction so users can safely
 * inspect or share logs with debugging tools and AI agents.
 */
object DashCastLogger {

    private const val TAG = "DashCastLog"
    private const val CURRENT_FILE_NAME = "dashcast-current.jsonl"
    private const val EXPORT_FILE_NAME = "dashcast-export.jsonl"
    private const val BACKUP_PREFIX = "dashcast-"
    private const val BACKUP_SUFFIX = ".jsonl"
    private const val MAX_FILE_BYTES = 1024L * 1024L // 1 MB per file
    private const val MAX_BACKUPS = 4 // 1 active + 4 rotated = 5 MB max

    private val sequence = AtomicLong(0L)
    private val enabled = AtomicBoolean(true)
    private val crashHandlerInstalled = AtomicBoolean(false)

    @Volatile
    private var sessionId: String = UUID.randomUUID().toString().take(8)

    @Volatile
    private var logsDir: File? = null

    @Volatile
    private var maxFileBytesOverride: Long = MAX_FILE_BYTES

    private val writerExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "DashCastLogger").apply { isDaemon = true }
    }

    private val fileLock = Any()

    fun init(context: Context, customLogsDir: File? = null, maxFileBytes: Long = MAX_FILE_BYTES) {
        val resolvedDir = customLogsDir
            ?: context.getExternalFilesDir("logs")
            ?: File(context.filesDir, "logs")
        runCatching { resolvedDir.mkdirs() }
        synchronized(fileLock) {
            logsDir = resolvedDir
            maxFileBytesOverride = maxFileBytes.coerceAtLeast(256L)
            sessionId = UUID.randomUUID().toString().take(8)
        }
    }

    fun installCrashHandler() {
        if (!crashHandlerInstalled.compareAndSet(false, true)) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            writeSynchronously(
                level = LogLevel.ERROR,
                category = LogCategory.CRASH,
                event = "uncaught_exception",
                data = mapOf("crashThread" to thread.name),
                throwable = throwable
            )
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun setEnabled(isEnabled: Boolean) {
        enabled.set(isEnabled)
    }

    fun isEnabled(): Boolean = enabled.get()

    fun d(category: LogCategory, event: String, data: Map<String, Any?> = emptyMap()) {
        log(LogLevel.DEBUG, category, event, data, null)
    }

    fun i(category: LogCategory, event: String, data: Map<String, Any?> = emptyMap()) {
        log(LogLevel.INFO, category, event, data, null)
    }

    fun w(
        category: LogCategory,
        event: String,
        data: Map<String, Any?> = emptyMap(),
        throwable: Throwable? = null
    ) {
        log(LogLevel.WARN, category, event, data, throwable)
    }

    fun e(
        category: LogCategory,
        event: String,
        data: Map<String, Any?> = emptyMap(),
        throwable: Throwable? = null
    ) {
        log(LogLevel.ERROR, category, event, data, throwable)
    }

    fun log(
        level: LogLevel,
        category: LogCategory,
        event: String,
        data: Map<String, Any?> = emptyMap(),
        throwable: Throwable? = null
    ) {
        if (!enabled.get()) return
        val line = formatJsonLine(
            ts = Instant.now().toString(),
            seq = sequence.incrementAndGet(),
            session = sessionId,
            level = level,
            category = category,
            event = event,
            threadName = Thread.currentThread().name,
            data = data,
            throwable = throwable
        )

        val dir = logsDir ?: return
        val shouldSync = level == LogLevel.WARN || level == LogLevel.ERROR
        if (shouldSync) {
            mirrorToLogcat(level, category, event, data, throwable)
        }
        writerExecutor.execute {
            appendLineLocked(dir, line, syncToDisk = shouldSync)
        }
    }

    fun coroutineExceptionHandler(scopeName: String): CoroutineExceptionHandler =
        CoroutineExceptionHandler { _, throwable ->
            logSync(
                level = LogLevel.ERROR,
                category = LogCategory.CRASH,
                event = "uncaught_coroutine_exception",
                data = mapOf("scope" to scopeName),
                throwable = throwable
            )
        }

    fun exitReasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_UNKNOWN -> "UNKNOWN"
        ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
        ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        ApplicationExitInfo.REASON_CRASH -> "CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INITIALIZATION_FAILURE"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
        ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
        ApplicationExitInfo.REASON_OTHER -> "OTHER"
        ApplicationExitInfo.REASON_FREEZER -> "FREEZER"
        ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> "PACKAGE_STATE_CHANGE"
        ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "PACKAGE_UPDATED"
        else -> "REASON_$reason"
    }

    /**
     * Writes a log entry synchronously on the calling thread with `fsync`, used by crash
     * handlers and the main-thread freeze watchdog so diagnostics survive a hard reboot.
     */
    fun logSync(
        level: LogLevel,
        category: LogCategory,
        event: String,
        data: Map<String, Any?> = emptyMap(),
        throwable: Throwable? = null
    ) {
        writeSynchronously(level, category, event, data, throwable)
    }

    fun totalLogBytes(): Long {
        val dir = logsDir ?: return 0L
        return synchronized(fileLock) {
            chronologicalLogFiles(dir).sumOf { it.length() }
        }
    }

    fun displayPath(): String {
        val dir = logsDir ?: return "Android/data/dev.dashcast.app/files/logs"
        val path = dir.absolutePath
        val marker = "Android/data/"
        val idx = path.indexOf(marker)
        return if (idx >= 0) path.substring(idx) else path
    }

    fun exportTo(outputStream: OutputStream): Long {
        val dir = logsDir ?: return 0L
        flush()
        return synchronized(fileLock) {
            var written = 0L
            chronologicalLogFiles(dir).forEach { file ->
                if (file.isFile && file.length() > 0L) {
                    FileInputStream(file).use { input ->
                        written += input.copyTo(outputStream)
                    }
                }
            }
            outputStream.flush()
            written
        }
    }

    fun prepareShareFile(): File? {
        val dir = logsDir ?: return null
        flush()
        return synchronized(fileLock) {
            runCatching {
                dir.mkdirs()
                val outFile = File(dir, EXPORT_FILE_NAME)
                FileOutputStream(outFile, false).use { out ->
                    chronologicalLogFiles(dir).forEach { file ->
                        if (file.isFile && file.length() > 0L) {
                            FileInputStream(file).use { input -> input.copyTo(out) }
                        }
                    }
                    out.flush()
                }
                outFile
            }.onFailure { error ->
                Log.w(TAG, "Unable to prepare log export file", error)
            }.getOrNull()
        }
    }

    fun clear() {
        val dir = logsDir ?: return
        flush()
        synchronized(fileLock) {
            chronologicalLogFiles(dir).forEach { runCatching { it.delete() } }
            runCatching { File(dir, EXPORT_FILE_NAME).delete() }
        }
    }

    fun flush() {
        runCatching {
            writerExecutor.submit {}.get(2, TimeUnit.SECONDS)
        }
    }

    /**
     * Strips query parameters, user info, and fragments from URLs before logging so tokens,
     * session IDs, and search terms are never recorded in debug logs.
     */
    fun sanitizeUrl(rawUrl: String?): String {
        if (rawUrl.isNullOrBlank()) return ""
        return runCatching {
            val uri = URI(rawUrl.trim())
            val scheme = uri.scheme?.lowercase()
            val host = uri.host
            val path = uri.rawPath.orEmpty()
            when {
                !scheme.isNullOrBlank() && !host.isNullOrBlank() -> "$scheme://$host$path"
                !host.isNullOrBlank() -> "$host$path"
                else -> rawUrl.substringBefore('?').substringBefore('#')
            }
        }.getOrElse {
            rawUrl.substringBefore('?').substringBefore('#')
        }
    }

    fun environmentSnapshot(
        appVersion: String,
        versionCode: Int,
        slot: String,
        overlayGranted: Boolean,
        accessibilityEnabled: Boolean
    ): Map<String, Any?> = mapOf(
        "appVersion" to appVersion,
        "versionCode" to versionCode,
        "pid" to runCatching { Process.myPid() }.getOrDefault(-1),
        "sdkInt" to Build.VERSION.SDK_INT,
        "release" to (Build.VERSION.RELEASE ?: "unknown"),
        "abis" to Build.SUPPORTED_ABIS.joinToString(","),
        "manufacturer" to (Build.MANUFACTURER ?: "unknown"),
        "model" to (Build.MODEL ?: "unknown"),
        "slot" to slot,
        "overlayGranted" to overlayGranted,
        "accessibilityEnabled" to accessibilityEnabled
    )

    internal fun formatJsonLine(
        ts: String,
        seq: Long,
        session: String,
        level: LogLevel,
        category: LogCategory,
        event: String,
        threadName: String,
        data: Map<String, Any?>,
        throwable: Throwable?
    ): String {
        val root = JSONObject()
        root.put("ts", ts)
        root.put("seq", seq)
        root.put("session", session)
        root.put("lvl", level.name)
        root.put("cat", category.name)
        root.put("ev", event)
        root.put("thread", threadName)

        if (data.isNotEmpty() || throwable != null) {
            val dataObj = JSONObject()
            data.forEach { (key, value) ->
                when (value) {
                    null -> dataObj.put(key, JSONObject.NULL)
                    is Number, is Boolean, is String -> dataObj.put(key, value)
                    else -> dataObj.put(key, value.toString())
                }
            }
            if (throwable != null) {
                dataObj.put("errorType", throwable.javaClass.simpleName)
                dataObj.put("errorMessage", throwable.message ?: "")
                dataObj.put("stack", Log.getStackTraceString(throwable).ifBlank { throwable.stackTraceToString() })
            }
            root.put("data", dataObj)
        }
        return root.toString() + "\n"
    }

    private fun writeSynchronously(
        level: LogLevel,
        category: LogCategory,
        event: String,
        data: Map<String, Any?>,
        throwable: Throwable?
    ) {
        if (!enabled.get()) return
        if (level == LogLevel.WARN || level == LogLevel.ERROR) {
            mirrorToLogcat(level, category, event, data, throwable)
        }
        val dir = logsDir ?: return
        val line = formatJsonLine(
            ts = Instant.now().toString(),
            seq = sequence.incrementAndGet(),
            session = sessionId,
            level = level,
            category = category,
            event = event,
            threadName = Thread.currentThread().name,
            data = data,
            throwable = throwable
        )
        appendLineLocked(dir, line, syncToDisk = true)
    }

    private fun mirrorToLogcat(
        level: LogLevel,
        category: LogCategory,
        event: String,
        data: Map<String, Any?>,
        throwable: Throwable?
    ) {
        runCatching {
            val summary = if (data.isEmpty()) {
                "[${category.name}] $event"
            } else {
                "[${category.name}] $event $data"
            }
            when (level) {
                LogLevel.ERROR -> Log.e(TAG, summary, throwable)
                LogLevel.WARN -> Log.w(TAG, summary, throwable)
                else -> Unit
            }
        }
    }

    private fun appendLineLocked(dir: File, line: String, syncToDisk: Boolean = false) {
        synchronized(fileLock) {
            runCatching {
                if (!dir.exists()) dir.mkdirs()
                val current = File(dir, CURRENT_FILE_NAME)
                val bytes = line.toByteArray(Charsets.UTF_8)
                if (current.exists() && current.length() + bytes.size > maxFileBytesOverride) {
                    rotateLocked(dir)
                }
                FileOutputStream(current, true).use { out ->
                    out.write(bytes)
                    out.flush()
                    if (syncToDisk) {
                        runCatching { out.fd.sync() }
                    }
                }
            }.onFailure { error ->
                Log.w(TAG, "Unable to write debug log entry", error)
            }
        }
    }

    private fun rotateLocked(dir: File) {
        val oldest = File(dir, "$BACKUP_PREFIX$MAX_BACKUPS$BACKUP_SUFFIX")
        if (oldest.exists()) oldest.delete()

        for (i in (MAX_BACKUPS - 1) downTo 1) {
            val from = File(dir, "$BACKUP_PREFIX$i$BACKUP_SUFFIX")
            val to = File(dir, "$BACKUP_PREFIX${i + 1}$BACKUP_SUFFIX")
            if (from.exists()) {
                from.renameTo(to)
            }
        }
        val current = File(dir, CURRENT_FILE_NAME)
        val firstBackup = File(dir, "${BACKUP_PREFIX}1$BACKUP_SUFFIX")
        if (current.exists()) {
            current.renameTo(firstBackup)
        }
    }

    private fun chronologicalLogFiles(dir: File): List<File> {
        val files = mutableListOf<File>()
        for (i in MAX_BACKUPS downTo 1) {
            val backup = File(dir, "$BACKUP_PREFIX$i$BACKUP_SUFFIX")
            if (backup.isFile) files.add(backup)
        }
        val current = File(dir, CURRENT_FILE_NAME)
        if (current.isFile) files.add(current)
        return files
    }
}
