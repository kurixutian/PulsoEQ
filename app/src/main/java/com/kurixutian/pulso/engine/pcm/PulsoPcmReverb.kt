package com.kurixutian.pulso.engine.pcm

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Clean-room Schroeder/Freeverb-inspired stereo reverb ported 1:1 from Himig's
 * `AudiophilePcmProcessor`. Pre-allocates all delay lines in [configure] so
 * [processSample] performs zero heap allocations.
 */
class PulsoPcmReverb {
    private var sampleRateHz: Int = 48_000
    private var preDelayBufL = DoubleArray(1)
    private var preDelayBufR = DoubleArray(1)
    private var preDelayWriteIdx = 0

    private var combBufL: Array<DoubleArray> = emptyArray()
    private var combBufR: Array<DoubleArray> = emptyArray()
    private val combIdxL = IntArray(COMB_COUNT)
    private val combIdxR = IntArray(COMB_COUNT)
    private val combStoreL = DoubleArray(COMB_COUNT)
    private val combStoreR = DoubleArray(COMB_COUNT)

    private var allpassBufL: Array<DoubleArray> = emptyArray()
    private var allpassBufR: Array<DoubleArray> = emptyArray()
    private val allpassIdxL = IntArray(ALLPASS_COUNT)
    private val allpassIdxR = IntArray(ALLPASS_COUNT)

    private var wetFilterL = 0.0
    private var wetFilterR = 0.0

    // Per-block cached parameters (updated in prepareBlock before inner sample loop)
    private var revMix = 0.0
    private var revDry = 1.0
    private var revFeedback = 0.6
    private var revDamp1 = 0.36
    private var revDamp2 = 0.64
    private var preDelaySamples = 0
    private var preDelayTapMix = 0.0
    private var wetAlpha = 0.5

    var outL: Double = 0.0
        private set
    var outR: Double = 0.0
        private set

    val isReady: Boolean get() = combBufL.size == COMB_COUNT

    fun configure(sampleRateHz: Int) {
        val sr = sampleRateHz.coerceAtLeast(8_000)
        this.sampleRateHz = sr
        val scale = sr / 44_100.0
        val maxPreDelay = (sr * MAX_PREDELAY_SECONDS).roundToInt().coerceAtLeast(64)
        preDelayBufL = DoubleArray(maxPreDelay)
        preDelayBufR = DoubleArray(maxPreDelay)
        preDelayWriteIdx = 0

        combBufL = Array(COMB_COUNT) { i ->
            DoubleArray((COMB_BASE_DELAYS[i] * scale).roundToInt().coerceAtLeast(32))
        }
        combBufR = Array(COMB_COUNT) { i ->
            DoubleArray(((COMB_BASE_DELAYS[i] + STEREO_SPREAD_SAMPLES) * scale).roundToInt().coerceAtLeast(32))
        }
        allpassBufL = Array(ALLPASS_COUNT) { i ->
            DoubleArray((ALLPASS_BASE_DELAYS[i] * scale).roundToInt().coerceAtLeast(16))
        }
        allpassBufR = Array(ALLPASS_COUNT) { i ->
            DoubleArray(((ALLPASS_BASE_DELAYS[i] + STEREO_SPREAD_SAMPLES) * scale).roundToInt().coerceAtLeast(16))
        }
        reset()
    }

    fun reset() {
        preDelayBufL.fill(0.0)
        preDelayBufR.fill(0.0)
        preDelayWriteIdx = 0
        combBufL.forEach { it.fill(0.0) }
        combBufR.forEach { it.fill(0.0) }
        allpassBufL.forEach { it.fill(0.0) }
        allpassBufR.forEach { it.fill(0.0) }
        combIdxL.fill(0)
        combIdxR.fill(0)
        combStoreL.fill(0.0)
        combStoreR.fill(0.0)
        allpassIdxL.fill(0)
        allpassIdxR.fill(0)
        wetFilterL = 0.0
        wetFilterR = 0.0
        outL = 0.0
        outR = 0.0
    }

    fun prepareBlock(cfg: ReverbConfig) {
        val preDelayLen = preDelayBufL.size
        revMix = cfg.mix.coerceIn(0f, 1f).toDouble() * 0.65
        revDry = 1.0 - revMix * 0.35
        revFeedback = (0.45 + cfg.size.coerceIn(0f, 1f) * 0.35 + cfg.fade.coerceIn(0f, 1f) * 0.15)
            .coerceIn(0.35, 0.94)
        revDamp1 = cfg.damp.coerceIn(0f, 1f).toDouble() * 0.72
        revDamp2 = 1.0 - revDamp1
        preDelaySamples = (cfg.preDelay.coerceIn(0f, 1f) * (preDelayLen - 1))
            .roundToInt()
            .coerceIn(0, preDelayLen - 1)
        preDelayTapMix = cfg.preDelayMix.coerceIn(0f, 1f).toDouble() * 0.35
        val wetCutoffHz = WET_FILTER_MIN_HZ + cfg.filter.coerceIn(0f, 1f) * WET_FILTER_SPAN_HZ
        wetAlpha = (1.0 - exp(-2.0 * PI * wetCutoffHz / sampleRateHz)).coerceIn(0.05, 0.98)
    }

    fun processSample(inL: Double, inR: Double) {
        val preDelayLen = preDelayBufL.size
        val pdRead = (preDelayWriteIdx - preDelaySamples + preDelayLen) % preDelayLen
        val pdL = preDelayBufL[pdRead]
        val pdR = preDelayBufR[pdRead]
        preDelayBufL[preDelayWriteIdx] = inL
        preDelayBufR[preDelayWriteIdx] = inR
        preDelayWriteIdx = if (preDelayWriteIdx + 1 >= preDelayLen) 0 else preDelayWriteIdx + 1

        val revIn = (pdL + pdR) * INPUT_SCALE
        var accL = 0.0
        var accR = 0.0
        for (c in 0 until COMB_COUNT) {
            val cL = combBufL[c]
            val iL = combIdxL[c]
            val outCombL = cL[iL]
            combStoreL[c] = outCombL * revDamp2 + combStoreL[c] * revDamp1
            cL[iL] = revIn + combStoreL[c] * revFeedback
            combIdxL[c] = if (iL + 1 >= cL.size) 0 else iL + 1
            accL += outCombL

            val cR = combBufR[c]
            val iR = combIdxR[c]
            val outCombR = cR[iR]
            combStoreR[c] = outCombR * revDamp2 + combStoreR[c] * revDamp1
            cR[iR] = revIn + combStoreR[c] * revFeedback
            combIdxR[c] = if (iR + 1 >= cR.size) 0 else iR + 1
            accR += outCombR
        }
        for (a in 0 until ALLPASS_COUNT) {
            val apL = allpassBufL[a]
            val iaL = allpassIdxL[a]
            val bufValL = apL[iaL]
            val outApL = -accL + bufValL
            apL[iaL] = accL + bufValL * ALLPASS_FEEDBACK
            allpassIdxL[a] = if (iaL + 1 >= apL.size) 0 else iaL + 1
            accL = outApL

            val apR = allpassBufR[a]
            val iaR = allpassIdxR[a]
            val bufValR = apR[iaR]
            val outApR = -accR + bufValR
            apR[iaR] = accR + bufValR * ALLPASS_FEEDBACK
            allpassIdxR[a] = if (iaR + 1 >= apR.size) 0 else iaR + 1
            accR = outApR
        }
        wetFilterL += wetAlpha * (accL - wetFilterL)
        wetFilterR += wetAlpha * (accR - wetFilterR)
        outL = inL * revDry + pdL * preDelayTapMix + wetFilterL * revMix
        outR = inR * revDry + pdR * preDelayTapMix + wetFilterR * revMix
    }

    companion object {
        private const val COMB_COUNT = 4
        private const val ALLPASS_COUNT = 2
        private const val MAX_PREDELAY_SECONDS = 0.09
        private const val STEREO_SPREAD_SAMPLES = 23
        private const val INPUT_SCALE = 0.015
        private const val ALLPASS_FEEDBACK = 0.5
        private const val WET_FILTER_MIN_HZ = 1_200.0
        private const val WET_FILTER_SPAN_HZ = 14_000.0

        private val COMB_BASE_DELAYS = intArrayOf(1116, 1188, 1277, 1356)
        private val ALLPASS_BASE_DELAYS = intArrayOf(556, 441)
    }
}
