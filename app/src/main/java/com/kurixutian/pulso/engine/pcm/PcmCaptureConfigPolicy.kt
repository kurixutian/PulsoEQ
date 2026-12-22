package com.kurixutian.pulso.engine.pcm

import kotlin.math.sqrt

/**
 * Pure Kotlin capture exclusion & DRM silence detection policy for Pro PCM mode.
 * Zero Android imports so all logic is directly JVM unit-testable.
 */
class PcmCaptureConfigPolicy(
    private val silenceRmsThreshold: Double = SILENCE_RMS_THRESHOLD,
    private val drmSilenceDurationMs: Long = DRM_SILENCE_DURATION_MS
) {
    private var silenceStartedAtMs: Long? = null

    /**
     * Always excludes [myUid] (prevents audio feedback howl) and every installed
     * [himigUids] entry (prevents double-DSP), unioned with [userExcludedUids].
     */
    fun computeExcludedUids(
        myUid: Int,
        himigUids: Collection<Int>,
        userExcludedUids: Collection<Int> = emptyList()
    ): Set<Int> {
        val result = linkedSetOf<Int>()
        if (myUid >= 0) result.add(myUid)
        himigUids.filter { it >= 0 }.forEach { result.add(it) }
        userExcludedUids.filter { it >= 0 }.forEach { result.add(it) }
        return result
    }

    fun computeRms(stereoInterleaved: FloatArray, sampleCount: Int = stereoInterleaved.size): Double {
        val n = sampleCount.coerceIn(0, stereoInterleaved.size)
        if (n == 0) return 0.0
        var sumSq = 0.0
        for (i in 0 until n) {
            val s = stereoInterleaved[i].toDouble()
            sumSq += s * s
        }
        return sqrt(sumSq / n)
    }

    /**
     * Evaluates whether sustained near-zero RMS during active non-Himig media playback
     * indicates the source app opted out of `AudioPlaybackCapture` (DRM / policy).
     * Returns the honest user-facing warning message, or `null` when healthy/idle.
     */
    fun evaluateSilenceWarning(
        rms: Double,
        nonHimigMediaPlaying: Boolean,
        himigBypassActive: Boolean,
        nowMs: Long
    ): String? {
        if (!nonHimigMediaPlaying || himigBypassActive || rms >= silenceRmsThreshold) {
            silenceStartedAtMs = null
            return null
        }
        val started = silenceStartedAtMs ?: run {
            silenceStartedAtMs = nowMs
            return null
        }
        return if (nowMs - started >= drmSilenceDurationMs) {
            DRM_SILENCE_WARNING
        } else {
            null
        }
    }

    fun resetSilenceTimer() {
        silenceStartedAtMs = null
    }

    companion object {
        const val SILENCE_RMS_THRESHOLD: Double = 1e-5
        const val DRM_SILENCE_DURATION_MS: Long = 2_500L
        const val IDLE_STOP_DURATION_MS: Long = 3_000L
        const val DRM_SILENCE_WARNING: String =
            "App blocks PCM capture (DRM/opt-out) — switch to Native Engine."
        const val EXPERIMENTAL_CAPTURE_NOTE: String =
            "Non-root AudioPlaybackCapture copies audio alongside original playback (causes echo/doubling). Native DP avoids doubling."
    }
}
