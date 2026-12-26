package com.kurixutian.pulso.engine.math

import com.kurixutian.pulso.engine.pcm.SpatialDspConfig

enum class PeqFilterType {
    PK, LSC, HSC, LP, HP, BP, NO;

    /** Filter types whose response depends on gainDb (LP/HP/BP/NO shape even at 0 dB). */
    val usesGainDb: Boolean get() = this == PK || this == LSC || this == HSC
}

enum class AudioPipelineMode {
    CONTROLLED,
    TRANSPARENT,
    MAXIMUM
}

enum class AbCompareSlot { A, B }

const val MAX_PEQ_BANDS: Int = 16
const val MBC_BAND_COUNT: Int = 4
const val MIN_FREQ_HZ: Float = 20f
const val MAX_FREQ_HZ: Float = 20_000f
const val MIN_PEQ_GAIN_DB: Float = -18f
const val MAX_PEQ_GAIN_DB: Float = 18f
const val MIN_GEQ_GAIN_DB: Float = -12f
const val MAX_GEQ_GAIN_DB: Float = 12f
const val MIN_PREAMP_DB: Float = -12f
const val MAX_PREAMP_DB: Float = 12f
const val MIN_Q: Float = 0.1f
const val MAX_Q: Float = 16f
const val DEFAULT_LIMITER_THRESHOLD_DB: Float = -0.3f
const val DEFAULT_LIMITER_RATIO: Float = 10.0f

data class PeqBand(
    val enabled: Boolean = true,
    val type: PeqFilterType = PeqFilterType.PK,
    val frequencyHz: Float = 1000f,
    val gainDb: Float = 0f,
    val q: Float = 1.41f
) {
    fun clamped(): PeqBand = copy(
        frequencyHz = frequencyHz.coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ),
        gainDb = gainDb.coerceIn(MIN_PEQ_GAIN_DB, MAX_PEQ_GAIN_DB),
        q = q.coerceIn(MIN_Q, MAX_Q)
    )
}

fun defaultPeqBands(): List<PeqBand> = listOf(
    PeqBand(enabled = true, type = PeqFilterType.LSC, frequencyHz = 80f, gainDb = 0f, q = 0.71f),
    PeqBand(enabled = true, type = PeqFilterType.PK, frequencyHz = 250f, gainDb = 0f, q = 1.41f),
    PeqBand(enabled = true, type = PeqFilterType.PK, frequencyHz = 1000f, gainDb = 0f, q = 1.41f),
    PeqBand(enabled = true, type = PeqFilterType.PK, frequencyHz = 4000f, gainDb = 0f, q = 1.41f),
    PeqBand(enabled = true, type = PeqFilterType.HSC, frequencyHz = 10_000f, gainDb = 0f, q = 0.71f)
)

data class MbcBandConfig(
    val enabled: Boolean = true,
    val cutoffFrequencyHz: Float,
    val attackTimeMs: Float = 10f,
    val releaseTimeMs: Float = 120f,
    val ratio: Float = 2.0f,
    val thresholdDb: Float = -18f,
    val kneeWidthDb: Float = 6f,
    val noiseGateThresholdDb: Float = -80f,
    val expanderRatio: Float = 1.0f,
    val preGainDb: Float = 0f,
    val postGainDb: Float = 0f
) {
    fun clamped(): MbcBandConfig = copy(
        cutoffFrequencyHz = cutoffFrequencyHz.coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ),
        attackTimeMs = attackTimeMs.coerceIn(0.5f, 200f),
        releaseTimeMs = releaseTimeMs.coerceIn(5f, 1000f),
        ratio = ratio.coerceIn(1.0f, 10.0f),
        thresholdDb = thresholdDb.coerceIn(-40f, 0f),
        kneeWidthDb = kneeWidthDb.coerceIn(0f, 12f),
        noiseGateThresholdDb = noiseGateThresholdDb.coerceIn(-90f, -40f),
        expanderRatio = expanderRatio.coerceIn(1.0f, 10.0f),
        preGainDb = preGainDb.coerceIn(-12f, 12f),
        postGainDb = postGainDb.coerceIn(-12f, 12f)
    )
}

fun defaultMbcBands(): List<MbcBandConfig> = listOf(
    MbcBandConfig(cutoffFrequencyHz = 120f, attackTimeMs = 15f, releaseTimeMs = 180f, ratio = 2.2f, thresholdDb = -16f),
    MbcBandConfig(cutoffFrequencyHz = 700f, attackTimeMs = 10f, releaseTimeMs = 140f, ratio = 2.0f, thresholdDb = -18f),
    MbcBandConfig(cutoffFrequencyHz = 4_000f, attackTimeMs = 8f, releaseTimeMs = 110f, ratio = 2.0f, thresholdDb = -18f),
    MbcBandConfig(cutoffFrequencyHz = 20_000f, attackTimeMs = 5f, releaseTimeMs = 80f, ratio = 1.8f, thresholdDb = -20f)
)

data class MbcConfig(
    val enabled: Boolean = false,
    val bands: List<MbcBandConfig> = defaultMbcBands()
) {
    fun normalized(): MbcConfig {
        val defaults = defaultMbcBands()
        return copy(
            bands = List(MBC_BAND_COUNT) { idx ->
                (bands.getOrNull(idx) ?: defaults[idx]).clamped()
            }
        )
    }
}

data class ToneConfig(
    val enabled: Boolean = false,
    val bassBoostPercent: Int = 0,
    val bassBoostFreqHz: Int = 100,
    val trebleBoostPercent: Int = 0
) {
    fun clamped(): ToneConfig = copy(
        bassBoostPercent = bassBoostPercent.coerceIn(0, 100),
        bassBoostFreqHz = bassBoostFreqHz.coerceIn(40, 250),
        trebleBoostPercent = trebleBoostPercent.coerceIn(0, 100)
    )
}

data class PulsoDspConfig(
    val masterEnabled: Boolean = true,
    val eqEnabled: Boolean = false,
    val peqMode: Boolean = false,
    val bandCount: Int = 10,
    val preampDb: Float = 0f,
    val bandLevels: List<Float> = List(10) { 0f },
    val peqBands: List<PeqBand> = defaultPeqBands(),
    val preset: String = "Flat",
    val tone: ToneConfig = ToneConfig(),
    val limiterEnabled: Boolean = true,
    val balance: Float = 0f,
    val pipelineMode: AudioPipelineMode = AudioPipelineMode.CONTROLLED,
    val peqResolutionBands: Int = 31,
    val mbc: MbcConfig = MbcConfig(),
    val limiterThresholdDb: Float = DEFAULT_LIMITER_THRESHOLD_DB,
    val limiterRatio: Float = DEFAULT_LIMITER_RATIO,
    val channelSplitEnabled: Boolean = false,
    val rightBandLevels: List<Float>? = null,
    val rightPeqBands: List<PeqBand>? = null,
    val spatial: SpatialDspConfig = SpatialDspConfig(),
    val autoHeadroomEnabled: Boolean = true,
    val isoLoudnessEnabled: Boolean = false,
    val isoLoudnessRefPercent: Int = 80,
    val isoLoudnessStrengthPercent: Int = 60
) {
    val safeBandCount: Int get() = normalizeGeqBandCount(bandCount)
    val safeResolutionBands: Int get() = if (peqResolutionBands == 64) 64 else 31
    val safeIsoRefPercent: Int get() = isoLoudnessRefPercent.coerceIn(50, 100)
    val safeIsoStrengthPercent: Int get() = isoLoudnessStrengthPercent.coerceIn(0, 100)
    val effectiveRightBandLevels: List<Float> get() = rightBandLevels ?: bandLevels
    val effectiveRightPeqBands: List<PeqBand> get() = rightPeqBands ?: peqBands
}

fun normalizeGeqBandCount(count: Int): Int = when (count) {
    5, 15, 31 -> count
    else -> 10
}

data class AbCompareState(
    val activeSlot: AbCompareSlot = AbCompareSlot.A,
    val slotA: PulsoDspConfig = PulsoDspConfig(),
    val slotB: PulsoDspConfig = PulsoDspConfig()
) {
    val activeConfig: PulsoDspConfig get() = if (activeSlot == AbCompareSlot.A) slotA else slotB

    fun toggleSlot(): AbCompareState = copy(
        activeSlot = if (activeSlot == AbCompareSlot.A) AbCompareSlot.B else AbCompareSlot.A
    )

    fun copyActiveToOther(): AbCompareState = if (activeSlot == AbCompareSlot.A) {
        copy(slotB = slotA)
    } else {
        copy(slotA = slotB)
    }

    fun updateActive(config: PulsoDspConfig): AbCompareState = if (activeSlot == AbCompareSlot.A) {
        copy(slotA = config)
    } else {
        copy(slotB = config)
    }
}
