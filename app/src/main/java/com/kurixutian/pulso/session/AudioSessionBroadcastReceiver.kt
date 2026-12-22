package com.kurixutian.pulso.session

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.audiofx.AudioEffect
import androidx.core.content.ContextCompat
import com.kurixutian.pulso.data.HIMIG_EXCLUDED_PACKAGES

/**
 * Dynamic receiver for per-app audio effect control session broadcasts.
 * Always ignores invalid session IDs (<= 0) and hard-excluded Himig packages.
 */
class AudioSessionBroadcastReceiver(
    private val onSessionOpened: (sessionId: Int, packageName: String) -> Unit,
    private val onSessionClosed: (sessionId: Int, packageName: String) -> Unit
) : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        val action = intent?.action ?: return
        val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
        val packageName = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME)?.trim().orEmpty()
        if (sessionId <= 0 || packageName.isEmpty()) return
        if (packageName in HIMIG_EXCLUDED_PACKAGES) return

        when (action) {
            AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> onSessionOpened(sessionId, packageName)
            AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> onSessionClosed(sessionId, packageName)
        }
    }

    fun register(context: Context) {
        val filter = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        ContextCompat.registerReceiver(
            context,
            this,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    fun unregister(context: Context) {
        runCatching { context.unregisterReceiver(this) }
    }
}
