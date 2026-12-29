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
 * calls while [WheelButtonMode.SEEK_10S] is enabled and Phone Mirror is actively casting.
 *
 * Observes all active third-party [MediaController]s (including sessions that start in
 * STATE_NONE/STATE_STOPPED and later transition to STATE_PLAYING, such as YouTube) and
 * reclaims media-button priority whenever the target app starts or resumes playback.
 *
 * When disabled or when Phone Mirror is not active, the proxy session is torn down completely
 * so third-party apps (Telegram, Spotify, etc.) retain their native default controls.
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
    private var mirrorActive = false
    private var listenerRegistered = false

    private var proxySession: MediaSession? = null
    private var targetController: MediaController? = null
    private val observedControllers = mutableMapOf<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()
    private var lastReclaimAtMs = 0L

    private val reclaimPriorityRunnable = Runnable { reclaimMediaButtonPriority(forceIfNotTop = false) }
    private val followUpReclaimRunnable = Runnable { reclaimMediaButtonPriority(forceIfNotTop = true) }

    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        mainHandler.post {
            onActiveSessionsUpdated(controllers.orEmpty())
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
                        DashCastLogger.d(
                            LogCategory.MEDIA,
                            "media_button_intercepted",
                            mapOf(
                                "keyCode" to keyEvent.keyCode,
                                "pkg" to (targetController?.packageName ?: "")
                            )
                        )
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
            mirrorActive = activeInCar
            reconcile()
        }
    }

    fun onPermissionChanged() {
        mainHandler.post { reconcile() }
    }

    private fun reconcile() {
        val permGranted = DashCastMediaListenerService.isPermissionGranted(context)
        val shouldEngage = wheelMode == WheelButtonMode.SEEK_10S &&
            mirrorActive &&
            permGranted

        DashCastLogger.d(
            LogCategory.MEDIA,
            "wheel_reconcile",
            mapOf(
                "engaged" to shouldEngage,
                "mode" to wheelMode.name,
                "mirrorActive" to mirrorActive,
                "permGranted" to permGranted
            )
        )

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
        syncObservedControllers(candidates)

        val topIsProxy = proxySession?.sessionToken != null &&
            controllers.firstOrNull()?.sessionToken == proxySession?.sessionToken

        val chosen = selectTargetController(candidates)

        DashCastLogger.d(
            LogCategory.MEDIA,
            "active_sessions_updated",
            mapOf(
                "count" to candidates.size,
                "pkgs" to candidates.joinToString(",") { "${it.packageName}:${it.playbackState?.state ?: 0}" },
                "chosen" to (chosen?.packageName ?: ""),
                "topIsProxy" to topIsProxy
            )
        )

        if (chosen == null) {
            targetController = null
            deactivateProxySession()
            return
        }

        val changed = targetController?.sessionToken != chosen.sessionToken
        if (changed) {
            targetController = chosen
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
        if (isPlayingState(chosen.playbackState?.state) && (changed || !topIsProxy)) {
            scheduleReclaimPriority()
        }
    }

    private fun syncObservedControllers(candidates: List<MediaController>) {
        val activeTokens = candidates.mapTo(mutableSetOf()) { it.sessionToken }

        // Unregister callbacks for sessions that disappeared
        val iterator = observedControllers.entries.iterator()
        while (iterator.hasNext()) {
            val (token, entry) = iterator.next()
            if (token !in activeTokens) {
                runCatching { entry.first.unregisterCallback(entry.second) }
                iterator.remove()
            }
        }

        // Observe every third-party session (even STATE_NONE/STATE_STOPPED) so when YouTube or
        // another player starts playing without recreating its MediaSession, we catch it at once.
        candidates.forEach { controller ->
            val token = controller.sessionToken
            if (token !in observedControllers) {
                val callback = createObserverCallback(controller)
                runCatching {
                    controller.registerCallback(callback, mainHandler)
                    observedControllers[token] = controller to callback
                }
            }
        }
    }

    private fun createObserverCallback(controller: MediaController): MediaController.Callback {
        return object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                if (!listenerRegistered) return
                val isCurrent = targetController?.sessionToken == controller.sessionToken
                if (isPlayingState(state?.state)) {
                    if (!isCurrent) {
                        targetController = controller
                        DashCastLogger.i(
                            LogCategory.MEDIA,
                            "target_session_promoted",
                            mapOf(
                                "pkg" to controller.packageName,
                                "state" to (state?.state ?: PlaybackState.STATE_NONE),
                                "canSeek" to (((state?.actions ?: 0L) and PlaybackState.ACTION_SEEK_TO) != 0L)
                            )
                        )
                    }
                    ensureProxySession()
                    syncProxyFromTarget(controller)
                    scheduleReclaimPriority()
                } else if (isCurrent) {
                    syncProxyFromTarget(controller)
                }
            }

            override fun onMetadataChanged(metadata: MediaMetadata?) {
                if (!listenerRegistered) return
                if (targetController?.sessionToken == controller.sessionToken) {
                    syncProxyFromTarget(controller)
                    if (isPlayingState(controller.playbackState?.state)) {
                        scheduleReclaimPriority()
                    }
                }
            }

            override fun onSessionDestroyed() {
                DashCastLogger.d(
                    LogCategory.MEDIA,
                    "target_session_destroyed",
                    mapOf("pkg" to controller.packageName)
                )
                observedControllers.remove(controller.sessionToken)?.let { (ctrl, cb) ->
                    runCatching { ctrl.unregisterCallback(cb) }
                }
                if (targetController?.sessionToken == controller.sessionToken) {
                    targetController = null
                }
                refreshActiveSessions()
            }
        }
    }

    private fun selectTargetController(candidates: List<MediaController>): MediaController? {
        return candidates.firstOrNull { isPlayingState(it.playbackState?.state) }
            ?: candidates.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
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
        mainHandler.removeCallbacks(followUpReclaimRunnable)
        mainHandler.postDelayed(reclaimPriorityRunnable, RECLAIM_DEBOUNCE_MS)
        // ExoPlayer-based apps (e.g., YouTube) often start AudioTrack 300-900ms after posting
        // STATE_PLAYING, which can reclaim media-button priority right after our first pulse.
        mainHandler.postDelayed(followUpReclaimRunnable, FOLLOW_UP_RECLAIM_MS)
    }

    private fun reclaimMediaButtonPriority(forceIfNotTop: Boolean) {
        val session = proxySession ?: return
        val target = targetController ?: return
        if (!session.isActive || !isPlayingState(target.playbackState?.state)) return

        val isAlreadyTop = isProxyTopSession(session)
        if (forceIfNotTop && isAlreadyTop) return

        val now = SystemClock.elapsedRealtime()
        if (!forceIfNotTop && now - lastReclaimAtMs < MIN_RECLAIM_INTERVAL_MS) return
        lastReclaimAtMs = now

        if (!isAlreadyTop) {
            // Re-activating the proxy session moves it to the top of MediaSessionService's stack.
            runCatching {
                session.isActive = false
                session.isActive = true
                syncProxyFromTarget(target)
            }
        }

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
                    DashCastLogger.d(
                        LogCategory.MEDIA,
                        "priority_pulse_sent",
                        mapOf(
                            "pkg" to target.packageName,
                            "followUp" to forceIfNotTop,
                            "wasTop" to isAlreadyTop
                        )
                    )
                } finally {
                    track.release()
                }
            }.onFailure { error ->
                Log.w(TAG, "Silent media-button priority pulse failed", error)
                DashCastLogger.w(LogCategory.MEDIA, "priority_pulse_failed", throwable = error)
            }
        }
    }

    private fun isProxyTopSession(session: MediaSession): Boolean {
        if (!listenerRegistered) return false
        val component = DashCastMediaListenerService.componentName(context)
        val topToken = runCatching {
            sessionManager.getActiveSessions(component).firstOrNull()?.sessionToken
        }.getOrNull()
        return topToken == session.sessionToken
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

    private fun clearObservedControllers() {
        observedControllers.values.forEach { (controller, callback) ->
            runCatching { controller.unregisterCallback(callback) }
        }
        observedControllers.clear()
        targetController = null
    }

    private fun deactivateProxySession() {
        mainHandler.removeCallbacks(reclaimPriorityRunnable)
        mainHandler.removeCallbacks(followUpReclaimRunnable)
        proxySession?.let { session ->
            if (session.isActive) {
                runCatching { session.isActive = false }
            }
        }
    }

    private fun teardown() {
        mainHandler.removeCallbacks(reclaimPriorityRunnable)
        mainHandler.removeCallbacks(followUpReclaimRunnable)
        clearObservedControllers()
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
        private const val RECLAIM_DEBOUNCE_MS = 300L
        private const val FOLLOW_UP_RECLAIM_MS = 1_400L
        private const val MIN_RECLAIM_INTERVAL_MS = 1_200L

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
