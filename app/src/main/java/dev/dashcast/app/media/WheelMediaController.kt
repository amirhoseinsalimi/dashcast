package dev.dashcast.app.media

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import dev.dashcast.app.data.WheelButtonMode
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory
import java.util.concurrent.Executors

/**
 * Intercepts steering-wheel Next / Previous media button events across arbitrary third-party
 * Android media apps (YouTube, Spotify, VLC, podcast players, etc.) without knowing them in
 * advance, remapping them into deterministic ±10s [MediaController.TransportControls.seekTo]
 * calls while [WheelButtonMode.SEEK_10S] is enabled and Android Auto / mirroring is active.
 *
 * When disabled or when no third-party media app is playing (e.g., Car Browser is playing),
 * the proxy session stays inactive so native controls work untouched.
 */
class WheelMediaController(
    private val context: Context,
    private val mainLooper: Looper = Looper.getMainLooper()
) {

    private val mainHandler = Handler(mainLooper)
    private val audioPulseExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "DashCastMediaPulse").apply { isDaemon = true }
    }

    private val sessionManager by lazy {
        context.getSystemService(MediaSessionManager::class.java)
    }

    private var wheelMode: WheelButtonMode = WheelButtonMode.TRACK_SKIP
    private var carOrMirrorActive = false
    private var listenerRegistered = false

    private var proxySession: MediaSession? = null
    private var targetController: MediaController? = null
    private var lastReclaimAtMs = 0L

    private val reclaimPriorityRunnable = Runnable { reclaimMediaButtonPriority() }

    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        mainHandler.post {
            onActiveSessionsUpdated(controllers.orEmpty())
        }
    }

    private val targetCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            val target = targetController ?: return
            syncProxyFromTarget(target)
            if (state?.state == PlaybackState.STATE_PLAYING) {
                scheduleReclaimPriority()
            }
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            val target = targetController ?: return
            syncProxyFromTarget(target)
        }

        override fun onSessionDestroyed() {
            refreshActiveSessions()
        }
    }

    private val proxyCallback = object : MediaSession.Callback() {
        override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
            val keyEvent = mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
            if (keyEvent != null && wheelMode == WheelButtonMode.SEEK_10S) {
                val isNext = keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_NEXT
                val isPrev = keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS
                if (isNext || isPrev) {
                    if (keyEvent.action == KeyEvent.ACTION_DOWN && keyEvent.repeatCount == 0) {
                        seekTargetBy(if (isNext) SEEK_DELTA_MS else -SEEK_DELTA_MS)
                    }
                    return true
                }
            }
            return super.onMediaButtonEvent(mediaButtonIntent)
        }

        override fun onSkipToNext() {
            if (wheelMode == WheelButtonMode.SEEK_10S) {
                seekTargetBy(SEEK_DELTA_MS)
            } else {
                targetController?.transportControls?.skipToNext()
            }
        }

        override fun onSkipToPrevious() {
            if (wheelMode == WheelButtonMode.SEEK_10S) {
                seekTargetBy(-SEEK_DELTA_MS)
            } else {
                targetController?.transportControls?.skipToPrevious()
            }
        }

        override fun onFastForward() {
            if (wheelMode == WheelButtonMode.SEEK_10S) {
                seekTargetBy(SEEK_DELTA_MS)
            } else {
                targetController?.transportControls?.fastForward()
            }
        }

        override fun onRewind() {
            if (wheelMode == WheelButtonMode.SEEK_10S) {
                seekTargetBy(-SEEK_DELTA_MS)
            } else {
                targetController?.transportControls?.rewind()
            }
        }

        override fun onPlay() {
            targetController?.transportControls?.play()
        }

        override fun onPause() {
            targetController?.transportControls?.pause()
        }

        override fun onStop() {
            targetController?.transportControls?.stop()
        }

        override fun onSeekTo(pos: Long) {
            targetController?.transportControls?.seekTo(pos)
        }
    }

    fun updateState(mode: WheelButtonMode, activeInCar: Boolean) {
        mainHandler.post {
            wheelMode = mode
            carOrMirrorActive = activeInCar
            reconcile()
        }
    }

    fun onPermissionChanged() {
        mainHandler.post { reconcile() }
    }

    private fun reconcile() {
        val shouldEngage = wheelMode == WheelButtonMode.SEEK_10S &&
            carOrMirrorActive &&
            DashCastMediaListenerService.isPermissionGranted(context)

        if (!shouldEngage) {
            teardown()
            return
        }

        if (!listenerRegistered) {
            val component = DashCastMediaListenerService.componentName(context)
            val registered = runCatching {
                sessionManager.addOnActiveSessionsChangedListener(activeSessionsListener, component, mainHandler)
                true
            }.onFailure { error ->
                DashCastLogger.w(LogCategory.MEDIA, "session_listener_register_failed", throwable = error)
            }.getOrDefault(false)
            listenerRegistered = registered
        }

        refreshActiveSessions()
    }

    private fun refreshActiveSessions() {
        if (!listenerRegistered) return
        val component = DashCastMediaListenerService.componentName(context)
        val controllers = runCatching {
            sessionManager.getActiveSessions(component)
        }.onFailure { error ->
            DashCastLogger.w(LogCategory.MEDIA, "get_active_sessions_failed", throwable = error)
        }.getOrNull().orEmpty()
        onActiveSessionsUpdated(controllers)
    }

    private fun onActiveSessionsUpdated(controllers: List<MediaController>) {
        val candidates = controllers.filter { it.packageName != context.packageName }
        val chosen = candidates.firstOrNull { isPlayingState(it.playbackState?.state) }
            ?: candidates.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }

        if (chosen == null) {
            detachTarget()
            deactivateProxySession()
            return
        }

        val changed = targetController?.sessionToken != chosen.sessionToken
        if (changed) {
            detachTarget()
            targetController = chosen
            runCatching { chosen.registerCallback(targetCallback, mainHandler) }
            DashCastLogger.i(
                LogCategory.MEDIA,
                "target_session_bound",
                mapOf(
                    "pkg" to chosen.packageName,
                    "state" to (chosen.playbackState?.state ?: PlaybackState.STATE_NONE),
                    "canSeek" to (((chosen.playbackState?.actions ?: 0L) and PlaybackState.ACTION_SEEK_TO) != 0L)
                )
            )
        }

        ensureProxySession()
        syncProxyFromTarget(chosen)
        if (isPlayingState(chosen.playbackState?.state)) {
            scheduleReclaimPriority()
        }
    }

    private fun ensureProxySession() {
        if (proxySession != null) return
        val session = runCatching {
            MediaSession(context, PROXY_SESSION_TAG).apply {
                setCallback(proxyCallback, mainHandler)
            }
        }.onFailure { error ->
            DashCastLogger.e(LogCategory.MEDIA, "proxy_session_create_failed", throwable = error)
        }.getOrNull() ?: return
        proxySession = session
        DashCastLogger.i(LogCategory.MEDIA, "proxy_session_created")
    }

    private fun syncProxyFromTarget(target: MediaController) {
        val session = proxySession ?: return
        val srcState = target.playbackState
        val playing = isPlayingState(srcState?.state)

        val mappedState = when (srcState?.state) {
            PlaybackState.STATE_PLAYING -> PlaybackState.STATE_PLAYING
            PlaybackState.STATE_BUFFERING -> PlaybackState.STATE_BUFFERING
            PlaybackState.STATE_PAUSED -> PlaybackState.STATE_PAUSED
            else -> PlaybackState.STATE_PAUSED
        }

        val pos = srcState?.position ?: 0L
        val speed = srcState?.playbackSpeed ?: if (playing) 1f else 0f
        val stateBuilder = PlaybackState.Builder()
            .setActions(PROXY_SUPPORTED_ACTIONS)
            .setState(mappedState, pos, speed, srcState?.lastPositionUpdateTime ?: SystemClock.elapsedRealtime())

        runCatching {
            target.metadata?.let { session.setMetadata(it) }
            session.setPlaybackState(stateBuilder.build())
            if (!session.isActive) {
                session.isActive = true
            }
        }.onFailure { error ->
            DashCastLogger.w(LogCategory.MEDIA, "proxy_sync_failed", throwable = error)
        }
    }

    private fun scheduleReclaimPriority() {
        mainHandler.removeCallbacks(reclaimPriorityRunnable)
        mainHandler.postDelayed(reclaimPriorityRunnable, RECLAIM_DEBOUNCE_MS)
    }

    private fun reclaimMediaButtonPriority() {
        val session = proxySession ?: return
        val target = targetController ?: return
        if (!session.isActive || !isPlayingState(target.playbackState?.state)) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastReclaimAtMs < MIN_RECLAIM_INTERVAL_MS) return
        lastReclaimAtMs = now

        // Play a brief, zero-volume AudioTrack WITHOUT requesting AudioFocus so the underlying
        // media app (YouTube, Spotify, etc.) never pauses, while Android's AudioPlayerStateMonitor
        // refreshes our proxy MediaSession as the top media-button recipient.
        audioPulseExecutor.execute {
            runCatching {
                val sampleRate = 8000
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(1024)
                val silence = ByteArray(minBuf)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                try {
                    track.setVolume(0f)
                    track.write(silence, 0, silence.size)
                    track.play()
                    Thread.sleep(60L)
                    track.stop()
                } finally {
                    track.release()
                }
            }.onFailure { error ->
                Log.w(TAG, "Silent media-button priority pulse failed", error)
                DashCastLogger.w(LogCategory.MEDIA, "priority_pulse_failed", throwable = error)
            }
        }
    }

    private fun seekTargetBy(deltaMs: Long) {
        val target = targetController ?: run {
            refreshActiveSessions()
            targetController
        } ?: return

        val state = target.playbackState
        val actions = state?.actions ?: 0L
        val duration = target.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val nowElapsed = SystemClock.elapsedRealtime()

        val method: String
        var fromPos = state?.position ?: 0L
        var targetPos = fromPos

        if (state != null && (actions and PlaybackState.ACTION_SEEK_TO) != 0L) {
            val isPlaying = state.state == PlaybackState.STATE_PLAYING
            val currentPos = computeTargetSeekPositionMs(
                basePositionMs = state.position,
                lastUpdateElapsedMs = state.lastPositionUpdateTime,
                nowElapsedMs = nowElapsed,
                playbackSpeed = state.playbackSpeed,
                isPlaying = isPlaying,
                durationMs = duration,
                deltaMs = 0L
            )
            fromPos = currentPos
            targetPos = computeTargetSeekPositionMs(
                basePositionMs = state.position,
                lastUpdateElapsedMs = state.lastPositionUpdateTime,
                nowElapsedMs = nowElapsed,
                playbackSpeed = state.playbackSpeed,
                isPlaying = isPlaying,
                durationMs = duration,
                deltaMs = deltaMs
            )
            target.transportControls.seekTo(targetPos)
            method = "seekTo"
        } else if (deltaMs > 0 && (actions and PlaybackState.ACTION_FAST_FORWARD) != 0L) {
            target.transportControls.fastForward()
            method = "fastForward"
        } else if (deltaMs < 0 && (actions and PlaybackState.ACTION_REWIND) != 0L) {
            target.transportControls.rewind()
            method = "rewind"
        } else {
            if (deltaMs >= 0) {
                target.transportControls.skipToNext()
            } else {
                target.transportControls.skipToPrevious()
            }
            method = "skipFallback"
        }

        DashCastLogger.i(
            LogCategory.MEDIA,
            "wheel_seek_dispatched",
            mapOf(
                "pkg" to target.packageName,
                "deltaMs" to deltaMs,
                "fromMs" to fromPos,
                "toMs" to targetPos,
                "method" to method
            )
        )
    }

    private fun detachTarget() {
        targetController?.let { runCatching { it.unregisterCallback(targetCallback) } }
        targetController = null
    }

    private fun deactivateProxySession() {
        mainHandler.removeCallbacks(reclaimPriorityRunnable)
        proxySession?.let { session ->
            if (session.isActive) {
                runCatching { session.isActive = false }
            }
        }
    }

    private fun teardown() {
        mainHandler.removeCallbacks(reclaimPriorityRunnable)
        detachTarget()
        if (listenerRegistered) {
            runCatching { sessionManager.removeOnActiveSessionsChangedListener(activeSessionsListener) }
            listenerRegistered = false
        }
        proxySession?.let { session ->
            runCatching {
                session.isActive = false
                session.release()
            }
            DashCastLogger.i(LogCategory.MEDIA, "proxy_session_released")
        }
        proxySession = null
    }

    private fun isPlayingState(state: Int?): Boolean {
        return state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
    }

    companion object {
        private const val TAG = "WheelMediaController"
        private const val PROXY_SESSION_TAG = "DashCastWheelProxy"
        const val SEEK_DELTA_MS = 10_000L
        private const val RECLAIM_DEBOUNCE_MS = 250L
        private const val MIN_RECLAIM_INTERVAL_MS = 1_500L

        private const val PROXY_SUPPORTED_ACTIONS =
            PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_STOP or
                PlaybackState.ACTION_SEEK_TO or
                PlaybackState.ACTION_FAST_FORWARD or
                PlaybackState.ACTION_REWIND or
                PlaybackState.ACTION_SKIP_TO_NEXT or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS

        internal fun computeTargetSeekPositionMs(
            basePositionMs: Long,
            lastUpdateElapsedMs: Long,
            nowElapsedMs: Long,
            playbackSpeed: Float,
            isPlaying: Boolean,
            durationMs: Long,
            deltaMs: Long
        ): Long {
            val elapsedMs = if (isPlaying && lastUpdateElapsedMs > 0L) {
                val dt = (nowElapsedMs - lastUpdateElapsedMs).coerceAtLeast(0L)
                (dt * playbackSpeed.coerceAtLeast(0f)).toLong()
            } else {
                0L
            }
            val currentPos = (basePositionMs + elapsedMs).coerceAtLeast(0L)
            val maxPos = if (durationMs > 0L) durationMs else Long.MAX_VALUE
            return (currentPos + deltaMs).coerceIn(0L, maxPos)
        }
    }
}
