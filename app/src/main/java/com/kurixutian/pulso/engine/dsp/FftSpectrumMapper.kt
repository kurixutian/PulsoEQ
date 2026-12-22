package com.kurixutian.pulso.engine.dsp

import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow

/**
 * Pure Kotlin mapper turning Android `Visualizer` FFT byte arrays into
 * normalized `0f..1f` log-spaced frequency bars (`20 Hz..20 kHz`) with
 * smooth attack/decay ballistics. Zero Android imports.
 */
object FftSpectrumMapper {
    private const val MIN_FREQ_HZ = 20.0
    private const val MAX_FREQ_HZ = 20_000.0
    private const val DB_FLOOR = -56.0
    private const val DB_CEIL = -2.0

    fun mapFftToLogBins(
        fftBytes: ByteArray,
        sampleRateHz: Int = 48_000,
        binCount: Int = 32,
        previous: FloatArray? = null,
        attack: Float = 0.65f,
        decay: Float = 0.22f
    ): FloatArray {
        val outCount = binCount.coerceAtLeast(4)
        val result = FloatArray(outCount)
        val numComplexBins = fftBytes.size / 2
        if (numComplexBins < 2 || sampleRateHz <= 0) {
            return result
        }

        val nyquist = sampleRateHz / 2.0
        val maxHz = MAX_FREQ_HZ.coerceAtMost(nyquist)
        val binHz = sampleRateHz.toDouble() / fftBytes.size.toDouble()
        val ratio = maxHz / MIN_FREQ_HZ

        for (i in 0 until outCount) {
            val fLow = MIN_FREQ_HZ * ratio.pow(i.toDouble() / outCount.toDouble())
            val fHigh = MIN_FREQ_HZ * ratio.pow((i + 1).toDouble() / outCount.toDouble())
            val idxStart = (fLow / binHz).toInt().coerceIn(1, numComplexBins - 1)
            val idxEnd = (fHigh / binHz).toInt().coerceIn(idxStart, numComplexBins - 1)

            var maxMag = 0.0
            for (k in idxStart..idxEnd) {
                val re = fftBytes[2 * k].toDouble()
                val im = fftBytes[2 * k + 1].toDouble()
                val mag = hypot(re, im) / 128.0
                if (mag > maxMag) maxMag = mag
            }

            val db = if (maxMag <= 1e-6) DB_FLOOR else 20.0 * log10(maxMag)
            val normalized = ((db - DB_FLOOR) / (DB_CEIL - DB_FLOOR)).toFloat().coerceIn(0f, 1f)
            val prev = previous?.getOrNull(i) ?: 0f
            val alpha = if (normalized > prev) attack.coerceIn(0.05f, 1f) else decay.coerceIn(0.05f, 1f)
            result[i] = (prev + (normalized - prev) * alpha).coerceIn(0f, 1f)
        }
        return result
    }
}
