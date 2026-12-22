package com.kurixutian.pulso.engine.pcm

/**
 * Pure Kotlin spatial & reverb DSP configuration ported 1:1 from Himig's
 * `PeqModelsAndAutoEqParser.kt`. Zero Android/Media3 imports.
 */
data class ReverbConfig(
    val enabled: Boolean = false,
    val preset: String = "Studio",
    val mix: Float = 0.30f,
    val size: Float = 0.45f,
    val damp: Float = 0.50f,
    val preDelay: Float = 0.20f,
    val preDelayMix: Float = 0.40f,
    val filter: Float = 0.65f,
    val fade: Float = 0.60f
) {
    fun clamped(): ReverbConfig = copy(
        preset = preset.ifBlank { "Studio" },
        mix = mix.coerceIn(0f, 1f),
        size = size.coerceIn(0f, 1f),
        damp = damp.coerceIn(0f, 1f),
        preDelay = preDelay.coerceIn(0f, 1f),
        preDelayMix = preDelayMix.coerceIn(0f, 1f),
        filter = filter.coerceIn(0f, 1f),
        fade = fade.coerceIn(0f, 1f)
    )

    companion object {
        val PRESETS: List<String> = listOf("Studio", "Room", "Hall", "Plate", "Cathedral")

        fun fromPreset(name: String): ReverbConfig = when (name) {
            "Studio" -> ReverbConfig(
                enabled = true, preset = "Studio",
                mix = 0.24f, size = 0.32f, damp = 0.62f,
                preDelay = 0.14f, preDelayMix = 0.42f, filter = 0.70f, fade = 0.48f
            )
            "Room" -> ReverbConfig(
                enabled = true, preset = "Room",
                mix = 0.30f, size = 0.48f, damp = 0.52f,
                preDelay = 0.22f, preDelayMix = 0.45f, filter = 0.64f, fade = 0.60f
            )
            "Hall" -> ReverbConfig(
                enabled = true, preset = "Hall",
                mix = 0.38f, size = 0.78f, damp = 0.38f,
                preDelay = 0.45f, preDelayMix = 0.50f, filter = 0.58f, fade = 0.82f
            )
            "Plate" -> ReverbConfig(
                enabled = true, preset = "Plate",
                mix = 0.32f, size = 0.58f, damp = 0.24f,
                preDelay = 0.08f, preDelayMix = 0.30f, filter = 0.82f, fade = 0.74f
            )
            "Cathedral" -> ReverbConfig(
                enabled = true, preset = "Cathedral",
                mix = 0.46f, size = 0.94f, damp = 0.32f,
                preDelay = 0.65f, preDelayMix = 0.55f, filter = 0.52f, fade = 0.92f
            )
            else -> ReverbConfig(enabled = true, preset = "Studio")
        }
    }
}

data class SpatialDspConfig(
    val stereoExpandPercent: Int = 0,
    val crossfeedEnabled: Boolean = false,
    val crossfeedStrengthPercent: Int = 50,
    val monoDownmix: Boolean = false,
    val reverb: ReverbConfig = ReverbConfig()
) {
    fun clamped(): SpatialDspConfig = copy(
        stereoExpandPercent = stereoExpandPercent.coerceIn(0, 100),
        crossfeedStrengthPercent = crossfeedStrengthPercent.coerceIn(10, 100),
        reverb = reverb.clamped()
    )
}
