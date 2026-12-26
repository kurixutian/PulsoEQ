package com.kurixutian.pulso.engine.math

import kotlin.math.pow

/**
 * Pure-Kotlin ISO-226 / Fletcher-Munson–inspired dynamic loudness compensation.
 * Flat at/above [refPercent]; adds smooth low/high shelves as listening volume drops.
 */
object Iso226Loudness {
    const val MAX_LOW_SHELF_DB: Float = 7.5f
    const val MAX_HIGH_SHELF_DB: Float = 3.5f
    private const val LOW_SHELF_HZ = 80f
    private const val HIGH_SHELF_HZ = 9_000f

    /** Returns normalized drop severity `0f..1f` below [refPercent] scaled by [strengthPercent]. */
    fun computeScale(volumeFraction: Float, refPercent: Int, strengthPercent: Int): Float {
        val ref = (refPercent.coerceIn(50, 100) / 100f)
        val vol = volumeFraction.coerceIn(0f, 1f)
        val strength = strengthPercent.coerceIn(0, 100) / 100f
        if (vol >= ref || strength <= 0f || ref <= 0.01f) return 0f
        val deficit = ((ref - vol) / ref).coerceIn(0f, 1f)
        // Mildly concave response matches perceptual equal-loudness compression at low SPL.
        return deficit.toDouble().pow(0.85).toFloat() * strength
    }

    fun previewLowBoostDb(volumeFraction: Float, refPercent: Int, strengthPercent: Int): Float =
        MAX_LOW_SHELF_DB * computeScale(volumeFraction, refPercent, strengthPercent)

    fun previewHighBoostDb(volumeFraction: Float, refPercent: Int, strengthPercent: Int): Float =
        MAX_HIGH_SHELF_DB * computeScale(volumeFraction, refPercent, strengthPercent)

    fun buildBands(
        volumeFraction: Float,
        refPercent: Int,
        strengthPercent: Int
    ): List<PeqBand> {
        val scale = computeScale(volumeFraction, refPercent, strengthPercent)
        if (scale <= 0.01f) return emptyList()
        return listOf(
            PeqBand(
                enabled = true,
                type = PeqFilterType.LSC,
                frequencyHz = LOW_SHELF_HZ,
                gainDb = MAX_LOW_SHELF_DB * scale,
                q = 0.71f
            ),
            PeqBand(
                enabled = true,
                type = PeqFilterType.HSC,
                frequencyHz = HIGH_SHELF_HZ,
                gainDb = MAX_HIGH_SHELF_DB * scale,
                q = 0.71f
            )
        )
    }
}
