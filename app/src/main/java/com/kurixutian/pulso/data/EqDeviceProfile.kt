package com.kurixutian.pulso.data

import com.kurixutian.pulso.engine.math.AudioPipelineMode
import com.kurixutian.pulso.engine.math.DEFAULT_LIMITER_RATIO
import com.kurixutian.pulso.engine.math.DEFAULT_LIMITER_THRESHOLD_DB
import com.kurixutian.pulso.engine.math.MbcConfig
import com.kurixutian.pulso.engine.math.PeqBand
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.math.ToneConfig
import com.kurixutian.pulso.engine.math.defaultPeqBands
import com.kurixutian.pulso.engine.math.normalizeGeqBandCount
import com.kurixutian.pulso.engine.pcm.ReverbConfig
import com.kurixutian.pulso.engine.pcm.SpatialDspConfig

enum class EngineMode {
    PER_APP,
    GLOBAL_SESSION_0
}

/**
 * Standalone device EQ profile preserving 1:1 Himig spatial/reverb parameters
 * (`stereoExpandPercent`, `crossfeedEnabled`, `crossfeedStrengthPercent`,
 * `monoDownmix`, and full `reverbConfig`) alongside native `DynamicsProcessing` fields.
 */
data class EqDeviceProfile(
    val label: String = "",
    val eqEnabled: Boolean = false,
    val peqMode: Boolean = false,
    val bandCount: Int = 10,
    val preampDb: Float = 0f,
    val bandLevels: List<Float> = List(10) { 0f },
    val peqBands: List<PeqBand> = defaultPeqBands(),
    val preset: String = "Flat",
    val toneEnabled: Boolean = false,
    val bassBoostPercent: Int = 0,
    val bassBoostFreqHz: Int = 100,
    val trebleBoostPercent: Int = 0,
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
    val stereoExpandPercent: Int = 0,
    val crossfeedEnabled: Boolean = false,
    val crossfeedStrengthPercent: Int = 50,
    val monoDownmix: Boolean = false,
    val reverbConfig: ReverbConfig = ReverbConfig(),
    val autoHeadroomEnabled: Boolean = true,
    val isoLoudnessEnabled: Boolean = false,
    val isoLoudnessRefPercent: Int = 80,
    val isoLoudnessStrengthPercent: Int = 60
) {
    fun toDspConfig(masterEnabled: Boolean = true): PulsoDspConfig {
        val safeBands = normalizeGeqBandCount(bandCount)
        val slotCount = if (safeBands == 15 || safeBands == 31) safeBands else 10
        return PulsoDspConfig(
            masterEnabled = masterEnabled,
            eqEnabled = eqEnabled,
            peqMode = peqMode,
            bandCount = safeBands,
            preampDb = preampDb.coerceIn(-12f, 12f),
            bandLevels = List(slotCount) { idx -> (bandLevels.getOrNull(idx) ?: 0f).coerceIn(-12f, 12f) },
            peqBands = peqBands.map { it.clamped() },
            preset = preset.ifBlank { "Flat" },
            tone = ToneConfig(
                enabled = toneEnabled,
                bassBoostPercent = bassBoostPercent.coerceIn(0, 100),
                bassBoostFreqHz = bassBoostFreqHz.coerceIn(40, 250),
                trebleBoostPercent = trebleBoostPercent.coerceIn(0, 100)
            ),
            limiterEnabled = limiterEnabled,
            balance = balance.coerceIn(-1f, 1f),
            pipelineMode = pipelineMode,
            peqResolutionBands = if (peqResolutionBands == 64) 64 else 31,
            mbc = mbc.normalized(),
            limiterThresholdDb = limiterThresholdDb.coerceIn(-24f, 0f),
            limiterRatio = limiterRatio.coerceIn(1.0f, 20.0f),
            channelSplitEnabled = channelSplitEnabled,
            rightBandLevels = rightBandLevels?.let { list ->
                List(slotCount) { idx -> (list.getOrNull(idx) ?: 0f).coerceIn(-12f, 12f) }
            },
            rightPeqBands = rightPeqBands?.map { it.clamped() },
            spatial = SpatialDspConfig(
                stereoExpandPercent = stereoExpandPercent,
                crossfeedEnabled = crossfeedEnabled,
                crossfeedStrengthPercent = crossfeedStrengthPercent,
                monoDownmix = monoDownmix,
                reverb = reverbConfig
            ).clamped(),
            autoHeadroomEnabled = autoHeadroomEnabled,
            isoLoudnessEnabled = isoLoudnessEnabled,
            isoLoudnessRefPercent = isoLoudnessRefPercent.coerceIn(50, 100),
            isoLoudnessStrengthPercent = isoLoudnessStrengthPercent.coerceIn(0, 100)
        )
    }

    companion object {
        fun fromDspConfig(config: PulsoDspConfig, label: String = ""): EqDeviceProfile {
            val safeBands = config.safeBandCount
            val slotCount = if (safeBands == 15 || safeBands == 31) safeBands else 10
            return EqDeviceProfile(
                label = label,
                eqEnabled = config.eqEnabled,
                peqMode = config.peqMode,
                bandCount = safeBands,
                preampDb = config.preampDb.coerceIn(-12f, 12f),
                bandLevels = List(slotCount) { idx ->
                    (config.bandLevels.getOrNull(idx) ?: 0f).coerceIn(-12f, 12f)
                },
                peqBands = config.peqBands.map { it.clamped() },
                preset = config.preset.ifBlank { "Flat" },
                toneEnabled = config.tone.enabled,
                bassBoostPercent = config.tone.bassBoostPercent.coerceIn(0, 100),
                bassBoostFreqHz = config.tone.bassBoostFreqHz.coerceIn(40, 250),
                trebleBoostPercent = config.tone.trebleBoostPercent.coerceIn(0, 100),
                limiterEnabled = config.limiterEnabled,
                balance = config.balance.coerceIn(-1f, 1f),
                pipelineMode = config.pipelineMode,
                peqResolutionBands = config.safeResolutionBands,
                mbc = config.mbc.normalized(),
                limiterThresholdDb = config.limiterThresholdDb.coerceIn(-24f, 0f),
                limiterRatio = config.limiterRatio.coerceIn(1.0f, 20.0f),
                channelSplitEnabled = config.channelSplitEnabled,
                rightBandLevels = config.rightBandLevels?.let { list ->
                    List(slotCount) { idx -> (list.getOrNull(idx) ?: 0f).coerceIn(-12f, 12f) }
                },
                rightPeqBands = config.rightPeqBands?.map { it.clamped() },
                stereoExpandPercent = config.spatial.stereoExpandPercent.coerceIn(0, 100),
                crossfeedEnabled = config.spatial.crossfeedEnabled,
                crossfeedStrengthPercent = config.spatial.crossfeedStrengthPercent.coerceIn(10, 100),
                monoDownmix = config.spatial.monoDownmix,
                reverbConfig = config.spatial.reverb.clamped(),
                autoHeadroomEnabled = config.autoHeadroomEnabled,
                isoLoudnessEnabled = config.isoLoudnessEnabled,
                isoLoudnessRefPercent = config.safeIsoRefPercent,
                isoLoudnessStrengthPercent = config.safeIsoStrengthPercent
            )
        }
    }
}
