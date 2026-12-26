package com.kurixutian.pulso.engine.math

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow

data class SampledDspPlan(
    val bandFrequenciesHz: List<Float>,
    val preEqGainsDb: List<Float>,
    val postEqGainsDb: List<Float>,
    val leftInputGainDb: Float,
    val rightInputGainDb: Float,
    val limiterEnabled: Boolean,
    val isBypassed: Boolean,
    val channelSplitEnabled: Boolean = false,
    val rightPreEqGainsDb: List<Float> = preEqGainsDb,
    val rightPostEqGainsDb: List<Float> = postEqGainsDb,
    val mbc: MbcConfig = MbcConfig(),
    val limiterThresholdDb: Float = DEFAULT_LIMITER_THRESHOLD_DB,
    val limiterRatio: Float = DEFAULT_LIMITER_RATIO,
    val autoHeadroomOffsetDb: Float = 0f
)

/**
 * Converts a [PulsoDspConfig] into a fixed-band [SampledDspPlan] consumable by
 * Android's `DynamicsProcessing` engine and smooth curves for Compose graphing.
 */
object PulsoCurveSampler {
    const val MIN_PAN_DB: Float = -60f
    const val MIN_SAMPLED_GAIN_DB: Float = -24f
    const val MAX_SAMPLED_GAIN_DB: Float = 24f
    const val MAX_AUTO_HEADROOM_CUT_DB: Float = 18f

    fun logSpacedFrequencies(
        bandCount: Int,
        minHz: Double = MIN_FREQ_HZ.toDouble(),
        maxHz: Double = MAX_FREQ_HZ.toDouble()
    ): List<Float> {
        val count = bandCount.coerceAtLeast(2)
        val ratio = maxHz / minHz
        return List(count) { idx -> (minHz * ratio.pow(idx.toDouble() / (count - 1).toDouble())).toFloat() }
    }

    fun buildPlan(
        config: PulsoDspConfig,
        sampleRateHz: Double = RbjBiquadMath.DEFAULT_SAMPLE_RATE_HZ,
        currentVolumeFraction: Float = 1f
    ): SampledDspPlan {
        val loudnessBands = if (config.isoLoudnessEnabled) {
            Iso226Loudness.buildBands(currentVolumeFraction, config.safeIsoRefPercent, config.safeIsoStrengthPercent)
        } else emptyList()
        val useHighResBands = config.peqMode || config.tone.enabled || loudnessBands.isNotEmpty()
        val freqs = if (useHighResBands) logSpacedFrequencies(config.safeResolutionBands)
        else GeqPresets.frequenciesFor(config.safeBandCount).toList()
        val normalizedMbc = config.mbc.normalized()
        val safeThresh = config.limiterThresholdDb.coerceIn(-24f, 0f)
        val safeRatio = config.limiterRatio.coerceIn(1.0f, 20.0f)

        if (!config.masterEnabled) {
            val zeros = List(freqs.size) { 0f }
            return SampledDspPlan(
                freqs, zeros, zeros, 0f, 0f, false, true, config.channelSplitEnabled,
                zeros, zeros, normalizedMbc.copy(enabled = false), safeThresh, safeRatio, 0f
            )
        }

        val toneResult = ToneCurveBuilder.build(config.tone)
        val extraBands = toneResult.bands + loudnessBands
        val leftGains = computeChannelGains(config, extraBands, freqs, useHighResBands, false, sampleRateHz)
        val rightGains = if (config.channelSplitEnabled) {
            computeChannelGains(config, extraBands, freqs, useHighResBands, true, sampleRateHz)
        } else leftGains

        val (leftPre, leftPost) = splitByPipelineMode(config.pipelineMode, leftGains)
        val (rightPre, rightPost) = if (config.channelSplitEnabled) {
            splitByPipelineMode(config.pipelineMode, rightGains)
        } else leftPre to leftPost

        val peakPositiveDb = maxOf(0f, leftGains.maxOrNull() ?: 0f, rightGains.maxOrNull() ?: 0f)
        val autoHeadroomOffsetDb = if (config.autoHeadroomEnabled && peakPositiveDb > 0.001f) {
            -peakPositiveDb.coerceIn(0f, MAX_AUTO_HEADROOM_CUT_DB)
        } else 0f
        // Avoid double-cutting Tone's fractional pre-cut when full Auto-Headroom is enabled.
        val effectiveHeadroomDb = if (config.autoHeadroomEnabled) autoHeadroomOffsetDb else toneResult.headroomDb

        val basePreampDb = if (config.eqEnabled) config.preampDb.coerceIn(MIN_PREAMP_DB, MAX_PREAMP_DB) else 0f
        val (leftPanDb, rightPanDb) = computeBalanceAttenuationDb(config.balance)
        val leftInputDb = (basePreampDb + effectiveHeadroomDb + leftPanDb).coerceIn(MIN_PAN_DB, MAX_PREAMP_DB)
        val rightInputDb = (basePreampDb + effectiveHeadroomDb + rightPanDb).coerceIn(MIN_PAN_DB, MAX_PREAMP_DB)

        return SampledDspPlan(
            freqs, leftPre, leftPost, leftInputDb, rightInputDb, config.limiterEnabled, false,
            config.channelSplitEnabled, rightPre, rightPost, normalizedMbc, safeThresh, safeRatio,
            autoHeadroomOffsetDb
        )
    }

    fun computeAutoHeadroomDb(
        config: PulsoDspConfig,
        sampleRateHz: Double = RbjBiquadMath.DEFAULT_SAMPLE_RATE_HZ,
        currentVolumeFraction: Float = 1f
    ): Float = buildPlan(config.copy(autoHeadroomEnabled = true), sampleRateHz, currentVolumeFraction).autoHeadroomOffsetDb

    fun sampleDisplayCurve(
        config: PulsoDspConfig,
        points: Int = 128,
        sampleRateHz: Double = RbjBiquadMath.DEFAULT_SAMPLE_RATE_HZ,
        currentVolumeFraction: Float = 1f
    ): List<Pair<Float, Float>> =
        sampleDisplayCurveForChannel(config, false, points, sampleRateHz, currentVolumeFraction)

    fun sampleDisplayCurveForChannel(
        config: PulsoDspConfig,
        isRightChannel: Boolean,
        points: Int = 128,
        sampleRateHz: Double = RbjBiquadMath.DEFAULT_SAMPLE_RATE_HZ,
        currentVolumeFraction: Float = 1f
    ): List<Pair<Float, Float>> {
        val freqs = logSpacedFrequencies(points.coerceAtLeast(2))
        if (!config.masterEnabled) return freqs.map { it to 0f }
        val extraBands = buildExtraBands(config, currentVolumeFraction)
        val useRight = isRightChannel && config.channelSplitEnabled
        return freqs.map { freq ->
            freq to evaluateTotalEqDb(config, extraBands, freq.toDouble(), useRight, sampleRateHz)
                .toFloat().coerceIn(MIN_SAMPLED_GAIN_DB, MAX_SAMPLED_GAIN_DB)
        }
    }

    /** Zero-allocation curve sampler writing dB values into [outDb] for live slider dragging. */
    fun sampleDisplayCurveInto(
        config: PulsoDspConfig,
        isRightChannel: Boolean,
        outDb: FloatArray,
        sampleRateHz: Double = RbjBiquadMath.DEFAULT_SAMPLE_RATE_HZ,
        currentVolumeFraction: Float = 1f
    ) {
        val count = outDb.size
        if (count == 0) return
        if (!config.masterEnabled) { outDb.fill(0f); return }
        val minHz = MIN_FREQ_HZ.toDouble()
        val ratio = MAX_FREQ_HZ.toDouble() / minHz
        val extraBands = buildExtraBands(config, currentVolumeFraction)
        val useRight = isRightChannel && config.channelSplitEnabled
        val denom = (count - 1).coerceAtLeast(1).toDouble()
        for (i in 0 until count) {
            val freqHz = minHz * ratio.pow(i.toDouble() / denom)
            outDb[i] = evaluateTotalEqDb(config, extraBands, freqHz, useRight, sampleRateHz)
                .toFloat().coerceIn(MIN_SAMPLED_GAIN_DB, MAX_SAMPLED_GAIN_DB)
        }
    }

    private fun buildExtraBands(config: PulsoDspConfig, volumeFraction: Float): List<PeqBand> {
        val tone = ToneCurveBuilder.build(config.tone).bands
        val iso = if (config.isoLoudnessEnabled) {
            Iso226Loudness.buildBands(volumeFraction, config.safeIsoRefPercent, config.safeIsoStrengthPercent)
        } else emptyList()
        return tone + iso
    }

    internal fun computeBalanceAttenuationDb(balance: Float): Pair<Float, Float> {
        val bal = balance.coerceIn(-1f, 1f)
        if (abs(bal) < 0.01f) return 0f to 0f
        val leftLinear = if (bal > 0f) 1f - bal else 1f
        val rightLinear = if (bal < 0f) 1f + bal else 1f
        return linearToDbFloor(leftLinear) to linearToDbFloor(rightLinear)
    }

    private fun computeChannelGains(
        config: PulsoDspConfig,
        extraBands: List<PeqBand>,
        freqs: List<Float>,
        useHighResBands: Boolean,
        isRight: Boolean,
        sampleRateHz: Double
    ): List<Float> = if (useHighResBands) {
        freqs.map { freq ->
            evaluateTotalEqDb(config, extraBands, freq.toDouble(), isRight, sampleRateHz)
                .toFloat().coerceIn(MIN_SAMPLED_GAIN_DB, MAX_SAMPLED_GAIN_DB)
        }
    } else {
        val levels = if (isRight) config.effectiveRightBandLevels else config.bandLevels
        List(freqs.size) { idx ->
            if (config.eqEnabled) (levels.getOrNull(idx) ?: 0f).coerceIn(MIN_GEQ_GAIN_DB, MAX_GEQ_GAIN_DB) else 0f
        }
    }

    private fun splitByPipelineMode(mode: AudioPipelineMode, gains: List<Float>): Pair<List<Float>, List<Float>> =
        when (mode) {
            AudioPipelineMode.CONTROLLED -> gains to List(gains.size) { 0f }
            AudioPipelineMode.TRANSPARENT -> List(gains.size) { 0f } to gains
            AudioPipelineMode.MAXIMUM -> gains.map { it * 0.5f }.let { it to it }
        }

    private fun linearToDbFloor(linear: Float): Float =
        if (linear <= 0.001f) MIN_PAN_DB else (20.0 * log10(linear.toDouble())).toFloat().coerceAtLeast(MIN_PAN_DB)

    private fun evaluateTotalEqDb(
        config: PulsoDspConfig,
        extraBands: List<PeqBand>,
        freqHz: Double,
        useRight: Boolean,
        sampleRateHz: Double
    ): Double {
        var db = 0.0
        if (config.eqEnabled) {
            db += if (config.peqMode) {
                RbjBiquadMath.cascadeMagnitudeDb(if (useRight) config.effectiveRightPeqBands else config.peqBands, freqHz, sampleRateHz)
            } else {
                interpolateGeqDb(config.safeBandCount, if (useRight) config.effectiveRightBandLevels else config.bandLevels, freqHz)
            }
        }
        if (extraBands.isNotEmpty()) db += RbjBiquadMath.cascadeMagnitudeDb(extraBands, freqHz, sampleRateHz)
        return db
    }

    private fun interpolateGeqDb(bandCount: Int, bandLevels: List<Float>, freqHz: Double): Double {
        val centers = GeqPresets.frequenciesFor(bandCount)
        if (freqHz <= centers.first().toDouble()) return (bandLevels.getOrNull(0) ?: 0f).coerceIn(MIN_GEQ_GAIN_DB, MAX_GEQ_GAIN_DB).toDouble()
        if (freqHz >= centers.last().toDouble()) return (bandLevels.getOrNull(centers.lastIndex) ?: 0f).coerceIn(MIN_GEQ_GAIN_DB, MAX_GEQ_GAIN_DB).toDouble()
        val logF = ln(freqHz)
        for (i in 0 until centers.lastIndex) {
            val f0 = centers[i].toDouble(); val f1 = centers[i + 1].toDouble()
            if (freqHz in f0..f1) {
                val g0 = (bandLevels.getOrNull(i) ?: 0f).coerceIn(MIN_GEQ_GAIN_DB, MAX_GEQ_GAIN_DB).toDouble()
                val g1 = (bandLevels.getOrNull(i + 1) ?: 0f).coerceIn(MIN_GEQ_GAIN_DB, MAX_GEQ_GAIN_DB).toDouble()
                return g0 + (g1 - g0) * ((logF - ln(f0)) / (ln(f1) - ln(f0)))
            }
        }
        return 0.0
    }
}
