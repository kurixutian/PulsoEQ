package com.kurixutian.pulso.session

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.kurixutian.pulso.data.HIMIG_EXCLUDED_PACKAGES
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Optional advanced player tracker using `android.permission.DUMP` (granted via ADB or Shizuku).
 * Polls `dumpsys media.audio_flinger` every ~2.5 s only when enabled, PER_APP mode is active,
 * and the device is interactive or playing music. Hard-rejects Himig UIDs.
 */
class DumpAudioSessionTracker(
    context: Context,
    private val scope: CoroutineScope,
    private val onSessionOpened: (sessionId: Int, packageName: String) -> Unit,
    private val onSessionClosed: (sessionId: Int, packageName: String) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private var pollJob: Job? = null
    private val trackedSessions = linkedMapOf<Int, String>()

    fun hasDumpPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.DUMP) ==
            PackageManager.PERMISSION_GRANTED

    fun start(
        isEnabled: () -> Boolean,
        isPerAppMode: () -> Boolean,
        excludedPackages: () -> Set<String>
    ) {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (isActive) {
                val shouldPoll = isEnabled() && isPerAppMode() && hasDumpPermission() &&
                    ((powerManager?.isInteractive == true) || (audioManager?.isMusicActive == true))

                if (shouldPoll) {
                    val dump = withContext(Dispatchers.IO) { readAudioFlingerDump() }
                    if (dump != null) {
                        reconcileTracks(dump, excludedPackages() + HIMIG_EXCLUDED_PACKAGES)
                    }
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
        val stale = trackedSessions.toMap()
        trackedSessions.clear()
        stale.forEach { (id, pkg) -> onSessionClosed(id, pkg) }
    }

    private fun reconcileTracks(dump: String, excluded: Set<String>) {
        val pm = appContext.packageManager
        val rawTracks = AudioFlingerDumpParser.parseActiveTracks(dump)
        val allowed = AudioFlingerDumpParser.filterAllowedTracks(
            tracks = rawTracks,
            resolvePackagesForUid = { uid -> pm.getPackagesForUid(uid)?.toList().orEmpty() },
            excludedPackages = excluded
        )
        val incoming = allowed.toMap()

        val removed = trackedSessions.keys.filter { it !in incoming.keys }
        removed.forEach { id ->
            val pkg = trackedSessions.remove(id).orEmpty()
            onSessionClosed(id, pkg)
        }
        incoming.forEach { (id, pkg) ->
            if (trackedSessions[id] != pkg) {
                trackedSessions[id] = pkg
                onSessionOpened(id, pkg)
            }
        }
    }

    private fun readAudioFlingerDump(): String? = runCatching {
        val process = ProcessBuilder("dumpsys", "media.audio_flinger")
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        process.waitFor()
        output
    }.getOrNull()

    companion object {
        const val POLL_INTERVAL_MS = 2_500L

        fun adbGrantCommandFor(packageName: String): String =
            "adb shell pm grant $packageName android.permission.DUMP"
    }
}
