package com.kurixutian.pulso.engine.math

import kotlin.math.ln

enum class EqPresetCategory(val label: String) {
    REFERENCE("Reference"),
    BASS_ENERGY("Bass & Energy"),
    VOCAL_CLARITY("Vocal & Clarity"),
    GENRE("Genre"),
    LISTENING("Listening")
}

data class BuiltInEqPreset(
    val name: String,
    val category: EqPresetCategory,
    val subtitle: String,
    val bands10: List<Float>
) {
    /** Maps this 10-band curve onto [bandCount] (5, 10, 15, or 31) via log-frequency interpolation. */
    fun bandsForCount(bandCount: Int): List<Float> =
        GeqPresets.interpolateToBandCount(bands10, bandCount)
}

/**
 * Acoustically calibrated, categorized GEQ presets supporting 5, 10, 15, and 31 ISO bands
 * with curve-preserving log-frequency resampling.
 */
object GeqPresets {
    val SUPPORTED_BAND_COUNTS: List<Int> = listOf(5, 10, 15, 31)

    val BAND_FREQS_5: FloatArray = floatArrayOf(60f, 230f, 910f, 3600f, 14_000f)
    val BAND_LABELS_5: List<String> = listOf("60", "230", "910", "3.6K", "14K")

    val BAND_FREQS_10: FloatArray = floatArrayOf(
        31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16_000f
    )
    val BAND_LABELS_10: List<String> = listOf(
        "31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K"
    )

    val BAND_FREQS_15: FloatArray = floatArrayOf(
        25f, 40f, 63f, 100f, 160f, 250f, 400f, 630f,
        1000f, 1600f, 2500f, 4000f, 6300f, 10_000f, 16_000f
    )
    val BAND_LABELS_15: List<String> = listOf(
        "25", "40", "63", "100", "160", "250", "400", "630",
        "1K", "1.6K", "2.5K", "4K", "6.3K", "10K", "16K"
    )

    val BAND_FREQS_31: FloatArray = floatArrayOf(
        20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f,
        200f, 250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f,
        2000f, 2500f, 3150f, 4000f, 5000f, 6300f, 8000f, 10_000f, 12_500f, 16_000f, 20_000f
    )
    val BAND_LABELS_31: List<String> = listOf(
        "20", "25", "31", "40", "50", "63", "80", "100", "125", "160",
        "200", "250", "315", "400", "500", "630", "800", "1K", "1.2K", "1.6K",
        "2K", "2.5K", "3.1K", "4K", "5K", "6.3K", "8K", "10K", "12K", "16K", "20K"
    )

    val ALL: List<BuiltInEqPreset> = listOf(
        BuiltInEqPreset("Flat", EqPresetCategory.REFERENCE, "Unity response · zero coloration",
            List(10) { 0f }),
        BuiltInEqPreset("Harman Neutral", EqPresetCategory.REFERENCE, "Gentle sub shelf + balanced upper-mid presence",
            listOf(2.5f, 2.0f, 0.5f, -0.5f, -0.5f, 0.0f, 1.5f, 2.0f, 1.0f, 0.0f)),
        BuiltInEqPreset("Studio Monitor", EqPresetCategory.REFERENCE, "Trimmed low-mid warmth + crisp upper air",
            listOf(0.5f, 0.5f, -0.5f, -1.0f, -0.5f, 0.0f, 0.5f, 1.0f, 1.5f, 2.0f)),

        BuiltInEqPreset("Deep Sub-Bass", EqPresetCategory.BASS_ENERGY, "Focused 31–62 Hz rumble with anti-mud 250 Hz dip",
            listOf(5.0f, 4.5f, 1.5f, -1.0f, -0.5f, 0.0f, 0.0f, 0.5f, 1.0f, 1.0f)),
        BuiltInEqPreset("Warm & Punchy", EqPresetCategory.BASS_ENERGY, "Smooth low-end body with relaxed 4–8 kHz",
            listOf(3.5f, 3.0f, 2.0f, 0.5f, 0.0f, -0.5f, -0.5f, -1.0f, -1.0f, -0.5f)),
        BuiltInEqPreset("Bass Boost", EqPresetCategory.BASS_ENERGY, "Musical sub-to-bass shelf without boominess",
            listOf(4.5f, 3.5f, 2.0f, -0.5f, -0.5f, 0.0f, 0.5f, 0.5f, 1.0f, 0.5f)),

        BuiltInEqPreset("Vocal Forward", EqPresetCategory.VOCAL_CLARITY, "Clean 1–4 kHz presence · trimmed 125–250 Hz mud",
            listOf(-1.5f, -1.0f, -1.5f, -1.0f, 1.0f, 2.5f, 3.0f, 2.5f, 1.0f, 0.0f)),
        BuiltInEqPreset("Podcast / Speech", EqPresetCategory.VOCAL_CLARITY, "Rumble roll-off + clear spoken intelligibility",
            listOf(-4.5f, -3.5f, -1.5f, -0.5f, 0.5f, 2.5f, 3.5f, 3.0f, 1.0f, -0.5f)),
        BuiltInEqPreset("Treble Sparkle", EqPresetCategory.VOCAL_CLARITY, "Airy 8–16 kHz sheen without 4 kHz sibilance",
            listOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.5f, 0.5f, 3.0f, 4.0f)),

        BuiltInEqPreset("Rock", EqPresetCategory.GENRE, "Tight kick punch, clean mids & guitar bite",
            listOf(3.0f, 2.5f, 1.0f, -1.0f, -1.5f, -0.5f, 1.5f, 2.5f, 3.0f, 2.5f)),
        BuiltInEqPreset("Electronic", EqPresetCategory.GENRE, "Deep sub extension + crisp synth transients",
            listOf(4.5f, 3.5f, 1.0f, -1.0f, -1.5f, 0.0f, 1.5f, 2.5f, 3.5f, 3.5f)),
        BuiltInEqPreset("Acoustic", EqPresetCategory.GENRE, "Natural body, open strings & airy room decay",
            listOf(1.5f, 1.5f, 0.5f, -0.5f, 0.5f, 1.0f, 1.5f, 2.0f, 2.0f, 1.5f)),
        BuiltInEqPreset("Hip-Hop / R&B", EqPresetCategory.GENRE, "Weighty 808s, clear vocal pocket & smooth highs",
            listOf(5.0f, 4.0f, 1.5f, -0.5f, -1.0f, 0.0f, 1.5f, 2.0f, 2.0f, 1.5f)),
        BuiltInEqPreset("Classical / Orchestral", EqPresetCategory.GENRE, "Rich cellos, restrained glare & concert-hall air",
            listOf(2.0f, 1.5f, 0.5f, -0.5f, -0.5f, -0.5f, 0.5f, 1.0f, 2.0f, 3.0f)),
        BuiltInEqPreset("Jazz", EqPresetCategory.GENRE, "Upright bass warmth, liquid horns & crisp cymbals",
            listOf(2.5f, 2.0f, 0.5f, -0.5f, -0.5f, 0.5f, 1.5f, 2.0f, 2.5f, 2.0f)),

        BuiltInEqPreset("Late Night", EqPresetCategory.LISTENING, "Gentle low-volume loudness contour (sub + air)",
            listOf(3.0f, 2.0f, 0.5f, -0.5f, -0.5f, -0.5f, 0.0f, 0.5f, 1.5f, 2.5f)),
        BuiltInEqPreset("Cinema / Gaming", EqPresetCategory.LISTENING, "Sub rumble + crisp detail & footstep separation",
            listOf(4.0f, 3.0f, 0.5f, -1.5f, -1.0f, 0.5f, 2.5f, 3.5f, 3.0f, 2.0f))
    )

    private val BY_NAME: Map<String, BuiltInEqPreset> = ALL.associateBy { it.name }
    val NAMES: List<String> = ALL.map { it.name }

    fun find(name: String): BuiltInEqPreset? = BY_NAME[name]
    fun byCategory(category: EqPresetCategory): List<BuiltInEqPreset> = ALL.filter { it.category == category }

    fun frequenciesFor(bandCount: Int): FloatArray = when (bandCount) {
        5 -> BAND_FREQS_5
        15 -> BAND_FREQS_15
        31 -> BAND_FREQS_31
        else -> BAND_FREQS_10
    }

    fun labelsFor(bandCount: Int): List<String> = when (bandCount) {
        5 -> BAND_LABELS_5
        15 -> BAND_LABELS_15
        31 -> BAND_LABELS_31
        else -> BAND_LABELS_10
    }

    fun levelsFor(presetName: String, bandCount: Int = 10): List<Float> =
        interpolateToBandCount(BY_NAME[presetName]?.bands10 ?: List(10) { 0f }, bandCount)

    fun interpolateToBandCount(bands10: List<Float>, bandCount: Int): List<Float> {
        val safe10 = List(10) { idx -> (bands10.getOrNull(idx) ?: 0f).coerceIn(MIN_GEQ_GAIN_DB, MAX_GEQ_GAIN_DB) }
        val safeCount = normalizeGeqBandCount(bandCount)
        if (safeCount == 10) return safe10
        val resampled = resampleGeqBands(safe10, BAND_FREQS_10.toList(), frequenciesFor(safeCount).toList())
        return if (safeCount == 5) List(10) { idx -> resampled.getOrElse(idx) { 0f } } else resampled
    }

    /**
     * Smooth log-frequency linear interpolation preserving sculpted EQ curves when
     * switching between 5, 10, 15, and 31 graphic bands.
     */
    fun resampleGeqBands(
        sourceLevels: List<Float>,
        sourceFreqs: List<Float>,
        targetFreqs: List<Float>
    ): List<Float> {
        if (targetFreqs.isEmpty()) return emptyList()
        if (sourceFreqs.isEmpty() || sourceLevels.isEmpty()) return List(targetFreqs.size) { 0f }
        val count = minOf(sourceFreqs.size, sourceLevels.size)
        val clamped = List(count) { i -> sourceLevels[i].coerceIn(MIN_GEQ_GAIN_DB, MAX_GEQ_GAIN_DB) }
        return targetFreqs.map { targetHz ->
            sampleLogLinear(clamped, sourceFreqs.take(count), targetHz).coerceIn(MIN_GEQ_GAIN_DB, MAX_GEQ_GAIN_DB)
        }
    }

    private fun sampleLogLinear(levels: List<Float>, freqs: List<Float>, targetHz: Float): Float {
        if (targetHz <= freqs.first()) return levels.first()
        if (targetHz >= freqs.last()) return levels.last()
        val targetLog = ln(targetHz.toDouble())
        for (i in 0 until freqs.lastIndex) {
            val f0 = freqs[i]
            val f1 = freqs[i + 1]
            if (targetHz in f0..f1 && f1 > f0) {
                val t = ((targetLog - ln(f0.toDouble())) / (ln(f1.toDouble()) - ln(f0.toDouble()))).toFloat()
                return levels[i] + (levels[i + 1] - levels[i]) * t
            }
        }
        return 0f
    }
}
