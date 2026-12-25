package dev.dashcast.app.media

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Minimal, privacy-preserving NotificationListenerService used solely to authorize
 * [android.media.session.MediaSessionManager.getActiveSessions] so DashCast can
 * deterministically seek any active third-party media app (YouTube, Spotify, VLC, etc.)
 * via steering-wheel Next/Prev buttons without hardcoding app packages.
 *
 * Notification content is never read, stored, or logged.
 */
class DashCastMediaListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        DashCastLogger.i(LogCategory.MEDIA, "media_listener_connected")
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        DashCastLogger.i(LogCategory.MEDIA, "media_listener_disconnected")
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = Unit

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = Unit

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun componentName(context: Context): ComponentName =
            ComponentName(context, DashCastMediaListenerService::class.java)

        fun isPermissionGranted(context: Context): Boolean {
            val flat = runCatching {
                Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            }.getOrNull().orEmpty()
            if (flat.isBlank()) return false
            val targetFull = componentName(context).flattenToString()
            val targetShort = componentName(context).flattenToShortString()
            return flat.split(':').any { entry ->
                entry.equals(targetFull, ignoreCase = true) ||
                    entry.equals(targetShort, ignoreCase = true)
            }
        }
    }
}
