package com.kurixutian.pulso.engine.math

import java.util.Locale
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.roundToInt

const val GRAPH_MIN_FREQ_HZ = 20f
const val GRAPH_MAX_FREQ_HZ = 20_000f
const val GRAPH_MAX_ABS_DB = 18f

/**
 * Pure-Kotlin coordinate mapping and hit-testing helpers for the interactive
 * direct-touch PEQ frequency-response graph.
 */
object PeqGraphMath {
    private val MIN_LOG_FREQ = ln(GRAPH_MIN_FREQ_HZ.toDouble())
    private val MAX_LOG_FREQ = ln(GRAPH_MAX_FREQ_HZ.toDouble())
    private val LOG_FREQ_SPAN = MAX_LOG_FREQ - MIN_LOG_FREQ

    /** Maps a frequency in Hz (`20..20000`) to a normalized log-X coordinate (`0f..1f`). */
    fun freqToNormX(freqHz: Float): Float {
        val clamped = freqHz.coerceIn(GRAPH_MIN_FREQ_HZ, GRAPH_MAX_FREQ_HZ).toDouble()
        return ((ln(clamped) - MIN_LOG_FREQ) / LOG_FREQ_SPAN).toFloat().coerceIn(0f, 1f)
    }

    /** Maps a normalized log-X coordinate (`0f..1f`) back to frequency in Hz (`20..20000`). */
    fun normXToFreq(normX: Float): Float {
        val clamped = normX.coerceIn(0f, 1f).toDouble()
        val hz = exp(MIN_LOG_FREQ + clamped * LOG_FREQ_SPAN).toFloat()
        return hz.coerceIn(GRAPH_MIN_FREQ_HZ, GRAPH_MAX_FREQ_HZ)
    }

    /** Maps gain in dB (`-maxAbsDb..+maxAbsDb`) to normalized top-down Y (`0f..1f`). */
    fun dbToNormY(db: Float, maxAbsDb: Float = GRAPH_MAX_ABS_DB): Float {
        val span = (maxAbsDb * 2f).coerceAtLeast(1f)
        val clamped = db.coerceIn(-maxAbsDb, maxAbsDb)
        return ((maxAbsDb - clamped) / span).coerceIn(0f, 1f)
    }

    /** Maps normalized top-down Y (`0f..1f`) back to gain in dB, rounded to `0.1 dB` steps. */
    fun normYToDb(normY: Float, maxAbsDb: Float = GRAPH_MAX_ABS_DB): Float {
        val span = (maxAbsDb * 2f).coerceAtLeast(1f)
        val raw = maxAbsDb - normY.coerceIn(0f, 1f) * span
        val rounded = (raw * 10f).roundToInt() / 10f
        return rounded.coerceIn(-maxAbsDb, maxAbsDb)
    }

    /**
     * Returns the index of the closest node within [hitRadiusPx], or `-1` if no node is hit.
     * Callers should yield touch events immediately when `-1` is returned so vertical scrolling stays smooth.
     */
    fun findNearestPeqNode(
        touchX: Float,
        touchY: Float,
        nodeCoords: List<Pair<Float, Float>>,
        hitRadiusPx: Float
    ): Int {
        if (nodeCoords.isEmpty() || hitRadiusPx <= 0f) return -1
        var bestIdx = -1
        var bestDist = hitRadiusPx
        for (i in nodeCoords.indices) {
            val (nx, ny) = nodeCoords[i]
            val dist = hypot(touchX - nx, touchY - ny)
            if (dist <= bestDist) {
                bestDist = dist
                bestIdx = i
            }
        }
        return bestIdx
    }

    /** Formats a frequency for the compact floating node HUD. */
    fun formatFreqLabel(freqHz: Float): String = when {
        freqHz >= 10_000f -> String.format(Locale.US, "%.1f kHz", freqHz / 1000f)
        freqHz >= 1000f -> String.format(Locale.US, "%.2f kHz", freqHz / 1000f)
        else -> "${freqHz.roundToInt()} Hz"
    }
}
