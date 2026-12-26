package com.kurixutian.pulso.engine.pcm

import java.util.Locale

data class HalBufferInfo(
    val sampleRateHz: Int = 0,
    val framesPerBuffer: Int = 0
) {
    val isValid: Boolean get() = sampleRateHz > 0 && framesPerBuffer > 0
    val bufferMs: Float get() = if (isValid) framesPerBuffer * 1000f / sampleRateHz else 0f

    fun formatLabel(): String = if (!isValid) {
        "Unavailable"
    } else {
        val khz = if (sampleRateHz % 1000 == 0) "${sampleRateHz / 1000} kHz"
        else String.format(Locale.US, "%.1f kHz", sampleRateHz / 1000f)
        String.format(Locale.US, "%s · %d frames (%.1f ms)", khz, framesPerBuffer, bufferMs)
    }
}

/**
 * Pure-Kotlin Pro PCM buffer sizing & alignment helper (zero Android imports).
 */
object PcmBufferSizing {
    val PRESET_MS: List<Int> = listOf(0, 40, 80, 120, 160)
    const val STEREO_FLOAT_BYTES_PER_FRAME: Int = 8
    const val STEREO_PCM16_BYTES_PER_FRAME: Int = 4

    fun normalizeMs(rawMs: Int): Int =
        if (rawMs in PRESET_MS) rawMs
        else PRESET_MS.minByOrNull { kotlin.math.abs(it - rawMs) } ?: 0

    fun labelForMs(ms: Int): String = if (ms <= 0) "Auto" else "$ms ms"

    fun useLowLatencyMode(bufferMs: Int): Boolean = normalizeMs(bufferMs) <= 40

    fun computeBufferBytes(
        sampleRateHz: Int,
        bytesPerFrame: Int,
        minBufferBytes: Int,
        targetBufferMs: Int,
        fallbackFrames: Int = 512
    ): Int {
        val safeFrame = bytesPerFrame.coerceAtLeast(1)
        val safeMin = alignUp(minBufferBytes.coerceAtLeast(fallbackFrames * safeFrame), safeFrame)
        val safeMs = normalizeMs(targetBufferMs)
        if (safeMs <= 0) return alignUp(safeMin * 2, safeFrame)
        val targetFrames = (sampleRateHz.coerceAtLeast(8_000).toLong() * safeMs.toLong()) / 1000L
        val targetBytes = (targetFrames * safeFrame.toLong()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        return alignUp(maxOf(safeMin, targetBytes), safeFrame)
    }

    private fun alignUp(bytes: Int, frameBytes: Int): Int {
        val rem = bytes % frameBytes
        return if (rem == 0) bytes else bytes + (frameBytes - rem)
    }
}
