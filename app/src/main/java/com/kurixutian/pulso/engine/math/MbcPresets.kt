package com.kurixutian.pulso.engine.math

data class BuiltInMbcPreset(
    val name: String,
    val subtitle: String,
    val bands: List<MbcBandConfig>
)

/**
 * Curated 4-band MBC presets (`120 / 700 / 4000 / 20000 Hz`). Pure Kotlin.
 */
object MbcPresets {
    val ALL: List<BuiltInMbcPreset> = listOf(
        BuiltInMbcPreset(
            name = "Transparent",
            subtitle = "Gentle peak glue with preserved dynamics",
            bands = listOf(
                MbcBandConfig(cutoffFrequencyHz = 120f, attackTimeMs = 20f, releaseTimeMs = 200f, ratio = 1.6f, thresholdDb = -14f, postGainDb = 0.0f),
                MbcBandConfig(cutoffFrequencyHz = 700f, attackTimeMs = 15f, releaseTimeMs = 160f, ratio = 1.5f, thresholdDb = -16f, postGainDb = 0.0f),
                MbcBandConfig(cutoffFrequencyHz = 4_000f, attackTimeMs = 12f, releaseTimeMs = 130f, ratio = 1.5f, thresholdDb = -16f, postGainDb = 0.0f),
                MbcBandConfig(cutoffFrequencyHz = 20_000f, attackTimeMs = 8f, releaseTimeMs = 100f, ratio = 1.4f, thresholdDb = -18f, postGainDb = 0.0f)
            )
        ),
        BuiltInMbcPreset(
            name = "Late Night",
            subtitle = "Smooth quiet-hour leveler taming loud spikes",
            bands = listOf(
                MbcBandConfig(cutoffFrequencyHz = 120f, attackTimeMs = 12f, releaseTimeMs = 240f, ratio = 3.5f, thresholdDb = -26f, postGainDb = 2.0f),
                MbcBandConfig(cutoffFrequencyHz = 700f, attackTimeMs = 8f, releaseTimeMs = 200f, ratio = 3.2f, thresholdDb = -26f, postGainDb = 2.0f),
                MbcBandConfig(cutoffFrequencyHz = 4_000f, attackTimeMs = 6f, releaseTimeMs = 170f, ratio = 3.0f, thresholdDb = -25f, postGainDb = 1.5f),
                MbcBandConfig(cutoffFrequencyHz = 20_000f, attackTimeMs = 5f, releaseTimeMs = 150f, ratio = 2.5f, thresholdDb = -24f, postGainDb = 1.0f)
            )
        ),
        BuiltInMbcPreset(
            name = "Vocal Clarity",
            subtitle = "Controlled low-mids + gentle presence lift",
            bands = listOf(
                MbcBandConfig(cutoffFrequencyHz = 120f, attackTimeMs = 14f, releaseTimeMs = 180f, ratio = 2.2f, thresholdDb = -20f, postGainDb = -0.5f),
                MbcBandConfig(cutoffFrequencyHz = 700f, attackTimeMs = 10f, releaseTimeMs = 140f, ratio = 2.4f, thresholdDb = -20f, postGainDb = -0.5f),
                MbcBandConfig(cutoffFrequencyHz = 4_000f, attackTimeMs = 8f, releaseTimeMs = 120f, ratio = 2.0f, thresholdDb = -22f, postGainDb = 2.0f),
                MbcBandConfig(cutoffFrequencyHz = 20_000f, attackTimeMs = 6f, releaseTimeMs = 100f, ratio = 1.8f, thresholdDb = -20f, postGainDb = 0.5f)
            )
        ),
        BuiltInMbcPreset(
            name = "Punchy Bass",
            subtitle = "Slow sub attack lets kick transients snap",
            bands = listOf(
                MbcBandConfig(cutoffFrequencyHz = 120f, attackTimeMs = 35f, releaseTimeMs = 160f, ratio = 2.8f, thresholdDb = -18f, postGainDb = 1.5f),
                MbcBandConfig(cutoffFrequencyHz = 700f, attackTimeMs = 18f, releaseTimeMs = 140f, ratio = 1.8f, thresholdDb = -18f, postGainDb = 0.0f),
                MbcBandConfig(cutoffFrequencyHz = 4_000f, attackTimeMs = 12f, releaseTimeMs = 120f, ratio = 1.6f, thresholdDb = -18f, postGainDb = 0.5f),
                MbcBandConfig(cutoffFrequencyHz = 20_000f, attackTimeMs = 8f, releaseTimeMs = 100f, ratio = 1.5f, thresholdDb = -18f, postGainDb = 0.5f)
            )
        ),
        BuiltInMbcPreset(
            name = "Podcast",
            subtitle = "Tight speech leveling across voice frequencies",
            bands = listOf(
                MbcBandConfig(cutoffFrequencyHz = 120f, attackTimeMs = 10f, releaseTimeMs = 160f, ratio = 3.0f, thresholdDb = -28f, postGainDb = -1.5f),
                MbcBandConfig(cutoffFrequencyHz = 700f, attackTimeMs = 6f, releaseTimeMs = 180f, ratio = 3.8f, thresholdDb = -24f, postGainDb = 2.0f),
                MbcBandConfig(cutoffFrequencyHz = 4_000f, attackTimeMs = 5f, releaseTimeMs = 150f, ratio = 3.5f, thresholdDb = -24f, postGainDb = 2.5f),
                MbcBandConfig(cutoffFrequencyHz = 20_000f, attackTimeMs = 5f, releaseTimeMs = 120f, ratio = 2.5f, thresholdDb = -22f, postGainDb = 0.5f)
            )
        )
    )

    fun toMbcConfig(preset: BuiltInMbcPreset): MbcConfig =
        MbcConfig(enabled = true, bands = preset.bands.map { it.clamped() }).normalized()

    fun find(name: String): BuiltInMbcPreset? = ALL.firstOrNull { it.name == name }
}
