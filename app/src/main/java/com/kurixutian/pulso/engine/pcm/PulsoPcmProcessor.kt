package com.kurixutian.pulso.engine.pcm

import com.kurixutian.pulso.engine.math.GeqPresets
import com.kurixutian.pulso.engine.math.MAX_PEQ_BANDS
import com.kurixutian.pulso.engine.math.MIN_GEQ_GAIN_DB
import com.kurixutian.pulso.engine.math.MAX_GEQ_GAIN_DB
import com.kurixutian.pulso.engine.math.PeqBand
import com.kurixutian.pulso.engine.math.PeqFilterType
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.math.RbjBiquadMath
import com.kurixutian.pulso.engine.math.ToneCurveBuilder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tanh

/**
 * Clean-room, zero-Media3, zero-Android stereo PCM DSP processor ported 1:1 from Himig's
 * `AudiophilePcmProcessor` + `BalanceMonoAudioProcessor`.
 *
 * Signal order:
 * 1. Preamp + Tone fractional headroom pre-cut
 * 2. Double-precision RBJ Direct Form II transposed biquads (PEQ or GEQ + Tone, L/R split)
 * 3. Mid/Side Stereo Expand
 * 4. BS2B-style Headphone Crossfeed
 * 5. Schroeder/Freeverb-inspired Stereo Reverb
 * 6. True Mono Downmix & Stereo Balance
 * 7. tanh Soft-Knee Ceiling Limiter (knee 0.85, ceiling 0.985)
 */
class PulsoPcmProcessor(
    initialSampleRateHz: Int = 48_000
) {
    @Volatile
    private var config: PulsoDspConfig = PulsoDspConfig()

    private var sampleRateHz: Int = 48_000
    private var lastConfig: PulsoDspConfig? = null
    private var lastSampleRate: Int = 0
    private var preampLinear: Double = 1.0
    private var leftBandCount: Int = 0
    private var rightBandCount: Int = 0

    // Pre-allocated biquad arrays (up to 16 PEQ + 3 Tone = 19)
    private val b0L = DoubleArray(MAX_TOTAL_BIQUADS)
    private val b1L = DoubleArray(MAX_TOTAL_BIQUADS)
    private val b2L = DoubleArray(MAX_TOTAL_BIQUADS)
    private val a1L = DoubleArray(MAX_TOTAL_BIQUADS)
    private val a2L = DoubleArray(MAX_TOTAL_BIQUADS)
    private val z1L = DoubleArray(MAX_TOTAL_BIQUADS)
    private val z2L = DoubleArray(MAX_TOTAL_BIQUADS)

    private val b0R = DoubleArray(MAX_TOTAL_BIQUADS)
    private val b1R = DoubleArray(MAX_TOTAL_BIQUADS)
    private val b2R = DoubleArray(MAX_TOTAL_BIQUADS)
    private val a1R = DoubleArray(MAX_TOTAL_BIQUADS)
    private val a2R = DoubleArray(MAX_TOTAL_BIQUADS)
    private val z1R = DoubleArray(MAX_TOTAL_BIQUADS)
    private val z2R = DoubleArray(MAX_TOTAL_BIQUADS)

    // BS2B crossfeed delay line (supports up to >400 kHz without reallocation)
    private val delayBufL = DoubleArray(MAX_DELAY_SAMPLES)
    private val delayBufR = DoubleArray(MAX_DELAY_SAMPLES)
    private var delayWriteIdx = 0
    private var delayLen = 12
    private var lpAlpha = 0.087
    private var lpL = 0.0
    private var lpR = 0.0

    private val reverb = PulsoPcmReverb()

    init {
        configure(initialSampleRateHz)
    }

    fun configure(sampleRateHz: Int) {
        val sr = sampleRateHz.coerceAtLeast(8_000)
        this.sampleRateHz = sr
        delayLen = (sr * CROSSFEED_DELAY_SECONDS).roundToInt().coerceIn(1, MAX_DELAY_SAMPLES - 1)
        lpAlpha = 1.0 - exp(-2.0 * PI * CROSSFEED_LPF_HZ / sr)
        reverb.configure(sr)
        lastSampleRate = 0
        reset()
    }

    fun updateConfig(nextConfig: PulsoDspConfig) {
        config = nextConfig
    }

    fun reset() {
        z1L.fill(0.0)
        z2L.fill(0.0)
        z1R.fill(0.0)
        z2R.fill(0.0)
        delayBufL.fill(0.0)
        delayBufR.fill(0.0)
        delayWriteIdx = 0
        lpL = 0.0
        lpR = 0.0
        reverb.reset()
    }

    fun processStereoInterleaved(buffer: FloatArray, frameCount: Int = buffer.size / 2) {
        val frames = frameCount.coerceIn(0, buffer.size / 2)
        if (frames == 0) return

        val cfg = config
        if (!cfg.masterEnabled) return

        val spatial = cfg.spatial
        val doEqOrTone = cfg.eqEnabled || cfg.tone.enabled
        val expandPct = spatial.stereoExpandPercent.coerceIn(0, 100)
        val doExpand = expandPct > 0
        val doCrossfeed = spatial.crossfeedEnabled
        val revCfg = spatial.reverb
        val doReverb = revCfg.enabled && revCfg.mix > 0.005f && reverb.isReady
        val doMono = spatial.monoDownmix
        val bal = cfg.balance.coerceIn(-1f, 1f)
        val doBalance = abs(bal) >= 0.01f
        val doLimiter = cfg.limiterEnabled

        if (!doEqOrTone && !doExpand && !doCrossfeed && !doReverb && !doMono && !doBalance && !doLimiter) {
            return
        }

        if (doEqOrTone) rebuildCoefficientsIfNeeded(cfg)
        if (doReverb) reverb.prepareBlock(revCfg)

        val expandWidth = 1.0 + (expandPct / 100.0) * 0.85
        val expandComp = 1.0 / (1.0 + 0.12 * (expandWidth - 1.0))
        val cfStrength = spatial.crossfeedStrengthPercent.coerceIn(10, 100) / 100.0
        val crossMix = 0.10 + 0.28 * cfStrength
        val directMix = 1.0 - 0.35 * crossMix
        val dLen = delayLen
        val leftGain = (if (bal > 0f) 1f - bal else 1f).toDouble()
        val rightGain = (if (bal < 0f) 1f + bal else 1f).toDouble()
        val gainScale = if (doEqOrTone) preampLinear else 1.0
        val nL = if (doEqOrTone) leftBandCount else 0
        val nR = if (doEqOrTone) rightBandCount else 0

        for (frame in 0 until frames) {
            val base = frame * 2
            var l = buffer[base].toDouble()
            var r = buffer[base + 1].toDouble()

            if (doEqOrTone) {
                l *= gainScale
                r *= gainScale
                for (i in 0 until nL) {
                    val y = b0L[i] * l + z1L[i]
                    z1L[i] = b1L[i] * l - a1L[i] * y + z2L[i]
                    z2L[i] = b2L[i] * l - a2L[i] * y
                    l = y
                }
                for (i in 0 until nR) {
                    val y = b0R[i] * r + z1R[i]
                    z1R[i] = b1R[i] * r - a1R[i] * y + z2R[i]
                    z2R[i] = b2R[i] * r - a2R[i] * y
                    r = y
                }
            }

            if (doExpand) {
                val mid = 0.5 * (l + r)
                val side = 0.5 * (l - r) * expandWidth
                l = (mid + side) * expandComp
                r = (mid - side) * expandComp
            }

            if (doCrossfeed) {
                val readIdx = (delayWriteIdx - dLen + MAX_DELAY_SAMPLES) % MAX_DELAY_SAMPLES
                val delL = delayBufL[readIdx]
                val delR = delayBufR[readIdx]
                delayBufL[delayWriteIdx] = l
                delayBufR[delayWriteIdx] = r
                delayWriteIdx = if (delayWriteIdx + 1 >= MAX_DELAY_SAMPLES) 0 else delayWriteIdx + 1
                lpL += lpAlpha * (delL - lpL)
                lpR += lpAlpha * (delR - lpR)
                val outL = l * directMix + lpR * crossMix
                val outR = r * directMix + lpL * crossMix
                l = outL
                r = outR
            }

            if (doReverb) {
                reverb.processSample(l, r)
                l = reverb.outL
                r = reverb.outR
            }

            if (doMono) {
                val mono = (l + r) * 0.5
                l = mono
                r = mono
            }
            if (doBalance) {
                l *= leftGain
                r *= rightGain
            }

            buffer[base] = (if (doLimiter) softLimitNormalized(l) else l.coerceIn(-1.0, 1.0)).toFloat()
            buffer[base + 1] = (if (doLimiter) softLimitNormalized(r) else r.coerceIn(-1.0, 1.0)).toFloat()
        }
    }

    fun processStereoInterleaved(buffer: ShortArray, frameCount: Int = buffer.size / 2) {
        val frames = frameCount.coerceIn(0, buffer.size / 2)
        if (frames == 0 || !config.masterEnabled) return
        val scratch = ensureShortScratch(frames * 2)
        for (i in 0 until frames * 2) {
            scratch[i] = (buffer[i] / 32768.0).toFloat()
        }
        processStereoInterleaved(scratch, frames)
        for (i in 0 until frames * 2) {
            buffer[i] = (scratch[i] * 32767.0f).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    private var shortScratch: FloatArray = FloatArray(0)

    private fun ensureShortScratch(size: Int): FloatArray {
        if (shortScratch.size < size) {
            shortScratch = FloatArray(size)
        }
        return shortScratch
    }

    private fun rebuildCoefficientsIfNeeded(cfg: PulsoDspConfig) {
        if (cfg == lastConfig && sampleRateHz == lastSampleRate) return
        lastConfig = cfg
        lastSampleRate = sampleRateHz

        val toneResult = ToneCurveBuilder.build(cfg.tone)
        val basePreamp = if (cfg.eqEnabled) cfg.preampDb.coerceIn(-12f, 12f) else 0f
        preampLinear = 10.0.pow((basePreamp + toneResult.headroomDb).toDouble() / 20.0)

        leftBandCount = fillChannelCoeffs(
            cfg = cfg,
            toneBands = toneResult.bands,
            isRight = false,
            b0 = b0L, b1 = b1L, b2 = b2L, a1 = a1L, a2 = a2L
        )
        rightBandCount = if (cfg.channelSplitEnabled) {
            fillChannelCoeffs(
                cfg = cfg,
                toneBands = toneResult.bands,
                isRight = true,
                b0 = b0R, b1 = b1R, b2 = b2R, a1 = a1R, a2 = a2R
            )
        } else {
            System.arraycopy(b0L, 0, b0R, 0, leftBandCount)
            System.arraycopy(b1L, 0, b1R, 0, leftBandCount)
            System.arraycopy(b2L, 0, b2R, 0, leftBandCount)
            System.arraycopy(a1L, 0, a1R, 0, leftBandCount)
            System.arraycopy(a2L, 0, a2R, 0, leftBandCount)
            leftBandCount
        }
    }

    private fun fillChannelCoeffs(
        cfg: PulsoDspConfig,
        toneBands: List<PeqBand>,
        isRight: Boolean,
        b0: DoubleArray,
        b1: DoubleArray,
        b2: DoubleArray,
        a1: DoubleArray,
        a2: DoubleArray
    ): Int {
        var idx = 0
        if (cfg.eqEnabled) {
            if (cfg.peqMode) {
                val peq = if (isRight) cfg.effectiveRightPeqBands else cfg.peqBands
                for (band in peq.take(MAX_PEQ_BANDS)) {
                    if (!band.enabled || (band.type.usesGainDb && abs(band.gainDb) <= 0.01f)) continue
                    val c = RbjBiquadMath.computeCoeffs(band, sampleRateHz.toDouble())
                    b0[idx] = c.b0; b1[idx] = c.b1; b2[idx] = c.b2
                    a1[idx] = c.a1; a2[idx] = c.a2
                    idx++
                }
            } else {
                val count = cfg.safeBandCount
                val freqs = GeqPresets.frequenciesFor(count)
                val levels = if (isRight) cfg.effectiveRightBandLevels else cfg.bandLevels
                val q = if (count == 5) 1.0f else 1.41f
                for (i in freqs.indices) {
                    val gain = (levels.getOrNull(i) ?: 0f).coerceIn(MIN_GEQ_GAIN_DB, MAX_GEQ_GAIN_DB)
                    if (abs(gain) <= 0.01f) continue
                    val c = RbjBiquadMath.computeCoeffs(
                        PeqBand(true, PeqFilterType.PK, freqs[i], gain, q),
                        sampleRateHz.toDouble()
                    )
                    b0[idx] = c.b0; b1[idx] = c.b1; b2[idx] = c.b2
                    a1[idx] = c.a1; a2[idx] = c.a2
                    idx++
                }
            }
        }
        for (band in toneBands) {
            if (idx >= MAX_TOTAL_BIQUADS) break
            val c = RbjBiquadMath.computeCoeffs(band, sampleRateHz.toDouble())
            b0[idx] = c.b0; b1[idx] = c.b1; b2[idx] = c.b2
            a1[idx] = c.a1; a2[idx] = c.a2
            idx++
        }
        return idx
    }

    internal fun softLimitNormalized(x: Double): Double {
        val absX = abs(x)
        if (absX <= LIMITER_KNEE) return x
        val compressed = LIMITER_KNEE + (LIMITER_CEILING - LIMITER_KNEE) *
            tanh((absX - LIMITER_KNEE) / (LIMITER_CEILING - LIMITER_KNEE))
        return if (x >= 0.0) compressed else -compressed
    }

    companion object {
        private const val MAX_TOTAL_BIQUADS = MAX_PEQ_BANDS + 3
        private const val MAX_DELAY_SAMPLES = 128
        private const val CROSSFEED_DELAY_SECONDS = 0.00026
        private const val CROSSFEED_LPF_HZ = 700.0
        private const val LIMITER_KNEE = 0.85
        private const val LIMITER_CEILING = 0.985
    }
}
