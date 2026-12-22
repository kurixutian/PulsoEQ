package com.kurixutian.pulso.session

import android.content.ComponentName
import android.service.notification.NotificationListenerService

/**
 * Grants access to [android.media.session.MediaSessionManager.getActiveSessions]
 * so Pulso EQ can detect Himig playback and stay bypassed in Session 0 mode.
 */
class PulsoNotificationListenerService : NotificationListenerService() {
    private var monitor: HimigMediaSessionMonitor? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        PulsoRuntimeBus.setNotificationAccessGranted(true)
        val component = ComponentName(this, PulsoNotificationListenerService::class.java)
        monitor?.stop()
        monitor = HimigMediaSessionMonitor(this, component) { snapshots ->
            PulsoRuntimeBus.publishMediaSessions(snapshots)
        }.also { it.start() }
    }

    override fun onListenerDisconnected() {
        monitor?.stop()
        monitor = null
        PulsoRuntimeBus.setNotificationAccessGranted(
            HimigMediaSessionMonitor.isNotificationListenerEnabled(this)
        )
        PulsoRuntimeBus.publishMediaSessions(emptyList())
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        monitor?.stop()
        monitor = null
        super.onDestroy()
    }
}
