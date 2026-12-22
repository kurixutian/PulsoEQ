package com.kurixutian.pulso.session

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * Manages [MediaProjection] consent extraction, Android 14+ callback registration,
 * and safe release for Pro PCM `AudioPlaybackCapture`.
 */
internal class MediaProjectionHelper(
    context: Context,
    private val onRevoked: () -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    var projection: MediaProjection? = null
        private set

    var lastError: String? = null
        private set

    val isActive: Boolean get() = projection != null

    private val callback = object : MediaProjection.Callback() {
        override fun onStop() {
            projection = null
            onRevoked()
        }
    }

    /**
     * MUST be called AFTER `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)`
     * on Android 14+ (API 34+), otherwise the OS throws `SecurityException`.
     */
    fun acquire(resultCode: Int, data: Intent?): Boolean {
        lastError = null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            lastError = "Pro PCM requires Android 10 (API 29) or higher."
            return false
        }
        if (resultCode != Activity.RESULT_OK || data == null) {
            lastError = "Screen capture permission was cancelled."
            return false
        }
        release()
        val mgr = appContext.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (mgr == null) {
            lastError = "MediaProjection service unavailable."
            return false
        }
        return try {
            val mp = mgr.getMediaProjection(resultCode, data)
            if (mp == null) {
                lastError = "OS returned null MediaProjection token."
                false
            } else {
                mp.registerCallback(callback, mainHandler)
                projection = mp
                true
            }
        } catch (t: Throwable) {
            lastError = "MediaProjection failed: ${t.message ?: t::class.simpleName}"
            false
        }
    }

    fun release() {
        val current = projection
        projection = null
        if (current != null) {
            runCatching { current.unregisterCallback(callback) }
            runCatching { current.stop() }
        }
    }

    companion object {
        fun extractIntentData(intent: Intent, key: String): Intent? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(key, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(key)
            }
    }
}
