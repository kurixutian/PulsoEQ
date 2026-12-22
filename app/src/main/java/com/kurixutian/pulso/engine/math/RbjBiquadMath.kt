package com.kurixutian.pulso.engine.math

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class BiquadCoeffs(
    val b0: Double,
    val b1: Double,
    val b2: Double,
    val a1: Double,
    val a2: Double
) {
    companion object {
        val UNITY = BiquadCoeffs(b0 = 1.0, b1 = 0.0, b2 = 0.0, a1 = 0.0, a2 = 0.0)
    }
}

/**
 * Double-precision RBJ Audio EQ Cookbook biquad math (PK, LSC, HSC, LP, HP, BP, NO)
 * with analytical digital transfer-function magnitude evaluation |H(e^jw)|.
 */
object RbjBiquadMath {
    const val DEFAULT_SAMPLE_RATE_HZ: Double = 48_000.0

    fun computeCoeffs(
        band: PeqBand,
        sampleRateHz: Double = DEFAULT_SAMPLE_RATE_HZ
    ): BiquadCoeffs {
        if (!band.enabled) return BiquadCoeffs.UNITY
        if (band.type.usesGainDb && abs(band.gainDb) <= 1e-6f) return BiquadCoeffs.UNITY

        val safeSr = sampleRateHz.coerceAtLeast(8_000.0)
        val nyquistLimit = safeSr * 0.45
        val fc = band.frequencyHz.toDouble().coerceIn(10.0, nyquistLimit)
        val q = band.q.toDouble().coerceIn(MIN_Q.toDouble(), MAX_Q.toDouble())
        val a = 10.0.pow(
            band.gainDb.toDouble().coerceIn(MIN_PEQ_GAIN_DB.toDouble(), MAX_PEQ_GAIN_DB.toDouble()) / 40.0
        )
        val w0 = 2.0 * PI * fc / safeSr
        val sinW0 = sin(w0)
        val cosW0 = cos(w0)
        val alpha = sinW0 / (2.0 * q)

        val rawB0: Double
        val rawB1: Double
        val rawB2: Double
        val rawA0: Double
        val rawA1: Double
        val rawA2: Double

        when (band.type) {
            PeqFilterType.PK -> {
                rawB0 = 1.0 + alpha * a
                rawB1 = -2.0 * cosW0
                rawB2 = 1.0 - alpha * a
                rawA0 = 1.0 + alpha / a
                rawA1 = -2.0 * cosW0
                rawA2 = 1.0 - alpha / a
            }
            PeqFilterType.LSC -> {
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                rawB0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
                rawB1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
                rawB2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
                rawA0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
                rawA1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
                rawA2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
            }
            PeqFilterType.HSC -> {
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                rawB0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
                rawB1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
                rawB2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
                rawA0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
                rawA1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
                rawA2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
            }
            PeqFilterType.LP -> {
                rawB0 = (1.0 - cosW0) * 0.5
                rawB1 = 1.0 - cosW0
                rawB2 = (1.0 - cosW0) * 0.5
                rawA0 = 1.0 + alpha
                rawA1 = -2.0 * cosW0
                rawA2 = 1.0 - alpha
            }
            PeqFilterType.HP -> {
                rawB0 = (1.0 + cosW0) * 0.5
                rawB1 = -(1.0 + cosW0)
                rawB2 = (1.0 + cosW0) * 0.5
                rawA0 = 1.0 + alpha
                rawA1 = -2.0 * cosW0
                rawA2 = 1.0 - alpha
            }
            PeqFilterType.BP -> {
                // Constant 0 dB peak gain RBJ bandpass.
                rawB0 = alpha
                rawB1 = 0.0
                rawB2 = -alpha
                rawA0 = 1.0 + alpha
                rawA1 = -2.0 * cosW0
                rawA2 = 1.0 - alpha
            }
            PeqFilterType.NO -> {
                rawB0 = 1.0
                rawB1 = -2.0 * cosW0
                rawB2 = 1.0
                rawA0 = 1.0 + alpha
                rawA1 = -2.0 * cosW0
                rawA2 = 1.0 - alpha
            }
        }

        val invA0 = if (abs(rawA0) < 1e-12) 1.0 else 1.0 / rawA0
        return BiquadCoeffs(
            b0 = rawB0 * invA0,
            b1 = rawB1 * invA0,
            b2 = rawB2 * invA0,
            a1 = rawA1 * invA0,
            a2 = rawA2 * invA0
        )
    }

    /** Exact digital transfer-function magnitude |H(e^jw)| in dB. */
    fun magnitudeDb(
        coeffs: BiquadCoeffs,
        freqHz: Double,
        sampleRateHz: Double = DEFAULT_SAMPLE_RATE_HZ
    ): Double {
        val safeSr = sampleRateHz.coerceAtLeast(8_000.0)
        val w = 2.0 * PI * freqHz.coerceIn(1.0, safeSr * 0.499) / safeSr
        val cosW = cos(w)
        val sinW = sin(w)
        val cos2W = cos(2.0 * w)
        val sin2W = sin(2.0 * w)

        val numRe = coeffs.b0 + coeffs.b1 * cosW + coeffs.b2 * cos2W
        val numIm = -(coeffs.b1 * sinW + coeffs.b2 * sin2W)
        val denRe = 1.0 + coeffs.a1 * cosW + coeffs.a2 * cos2W
        val denIm = -(coeffs.a1 * sinW + coeffs.a2 * sin2W)

        val numSq = numRe * numRe + numIm * numIm
        val denSq = (denRe * denRe + denIm * denIm).coerceAtLeast(1e-24)
        return 10.0 * log10((numSq / denSq).coerceAtLeast(1e-24))
    }

    fun cascadeMagnitudeDb(
        bands: List<PeqBand>,
        freqHz: Double,
        sampleRateHz: Double = DEFAULT_SAMPLE_RATE_HZ
    ): Double {
        var totalDb = 0.0
        for (i in 0 until minOf(bands.size, MAX_PEQ_BANDS)) {
            val band = bands[i]
            if (!band.enabled) continue
            if (band.type.usesGainDb && abs(band.gainDb) <= 0.01f) continue
            totalDb += magnitudeDb(computeCoeffs(band, sampleRateHz), freqHz, sampleRateHz)
        }
        return totalDb
    }
}
