package com.kurixutian.pulso.session

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.provider.Settings

/**
 * Monitors active system [MediaController]s via [MediaSessionManager] to detect
 * Himig playback immediately (and display the currently playing non-Himig app).
 */
class HimigMediaSessionMonitor(
    context: Context,
    private val listenerComponent: ComponentName,
    private val onSnapshotsChanged: (List<MediaSessionSnapshot>) -> Unit
) {
    private val appContext = context.applicationContext
    private val sessionManager =
        appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
    private val handler = Handler(Looper.getMainLooper())
    private val trackedControllers = linkedMapOf<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        syncControllers(controllers.orEmpty())
    }

    fun start() {
        val manager = sessionManager ?: return
        runCatching {
            manager.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent, handler)
            syncControllers(manager.getActiveSessions(listenerComponent))
        }
    }

    fun stop() {
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        clearControllers()
        onSnapshotsChanged(emptyList())
    }

    private fun syncControllers(controllers: List<MediaController>) {
        val incomingTokens = controllers.map { it.sessionToken }.toSet()
        val staleTokens = trackedControllers.keys.filter { it !in incomingTokens }
        staleTokens.forEach { token ->
            trackedControllers.remove(token)?.let { (controller, cb) ->
                runCatching { controller.unregisterCallback(cb) }
            }
        }

        controllers.forEach { controller ->
            val token = controller.sessionToken
            if (!trackedControllers.containsKey(token)) {
                val cb = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        emitSnapshots()
                    }
                }
                val registered = runCatching { controller.registerCallback(cb, handler) }.isSuccess
                if (registered) {
                    trackedControllers[token] = controller to cb
                }
            }
        }
        emitSnapshots()
    }

    private fun emitSnapshots() {
        val snapshots = trackedControllers.values.map { (controller, _) ->
            val pbState = controller.playbackState?.state
            MediaSessionSnapshot(
                packageName = controller.packageName.orEmpty(),
                isPlayingOrBuffering = pbState == PlaybackState.STATE_PLAYING ||
                    pbState == PlaybackState.STATE_BUFFERING
            )
        }
        onSnapshotsChanged(snapshots)
    }

    private fun clearControllers() {
        trackedControllers.values.forEach { (controller, cb) ->
            runCatching { controller.unregisterCallback(cb) }
        }
        trackedControllers.clear()
    }

    companion object {
        fun isNotificationListenerEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val target = ComponentName(context, PulsoNotificationListenerService::class.java)
            return flat.split(':').any { entry ->
                val cn = ComponentName.unflattenFromString(entry)
                cn == target || cn?.packageName == context.packageName
            }
        }
    }
}
