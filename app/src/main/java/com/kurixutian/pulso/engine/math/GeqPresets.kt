package com.kurixutian.pulso.engine.math

object GeqPresets {
    val BAND_FREQS_5: FloatArray = floatArrayOf(60f, 230f, 910f, 3600f, 14_000f)
    val BAND_LABELS_5: List<String> = listOf("60", "230", "910", "3.6K", "14K")

    val BAND_FREQS_10: FloatArray = floatArrayOf(
        31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16_000f
    )
    val BAND_LABELS_10: List<String> = listOf(
        "31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K"
    )

    val NAMES: List<String> = listOf(
        "Flat",
        "Bass Boost",
        "Vocal",
        "Rock",
        "Electronic",
        "Acoustic",
        "Pop",
        "Jazz",
        "Classical",
        "Hip-Hop",
        "R&B",
        "Warm",
        "Treble Boost",
        "V-Shape"
    )

    private val PRESETS_10: Map<String, List<Float>> = mapOf(
        "Flat" to List(10) { 0f },
        "Bass Boost" to listOf(5.5f, 4.5f, 3.0f, 1.0f, 0f, 0f, 0f, 0f, 0.5f, 1.0f),
        "Vocal" to listOf(-2.0f, -1.0f, 0f, 1.5f, 3.5f, 4.5f, 3.5f, 1.5f, 0f, -1.0f),
        "Rock" to listOf(4.0f, 3.0f, 1.5f, -0.5f, -1.5f, 0f, 2.0f, 3.5f, 4.5f, 4.0f),
        "Electronic" to listOf(5.0f, 4.0f, 1.5f, 0f, -2.0f, 0.5f, 2.0f, 3.5f, 4.5f, 5.0f),
        "Acoustic" to listOf(2.5f, 2.0f, 1.0f, 0.5f, 1.5f, 1.5f, 2.0f, 3.0f, 2.5f, 1.5f),
        "Pop" to listOf(2.0f, 1.5f, 0f, -1.0f, 0f, 2.0f, 3.0f, 2.5f, 1.5f, 1.0f),
        "Jazz" to listOf(3.0f, 2.0f, 1.0f, 1.5f, -1.0f, -1.0f, 0f, 1.5f, 2.5f, 3.0f),
        "Classical" to listOf(3.5f, 2.5f, 1.5f, 0f, -1.0f, -1.0f, 0f, 1.5f, 3.0f, 4.0f),
        "Hip-Hop" to listOf(5.5f, 4.5f, 2.5f, 1.0f, -1.0f, -0.5f, 1.0f, 1.5f, 2.5f, 3.0f),
        "R&B" to listOf(4.5f, 4.0f, 2.0f, 0.5f, -1.0f, 0f, 1.5f, 2.0f, 2.5f, 3.0f),
        "Warm" to listOf(3.0f, 2.5f, 2.0f, 1.5f, 0.5f, 0f, -0.5f, -1.5f, -2.0f, -2.5f),
        "Treble Boost" to listOf(0f, 0f, 0f, 0f, 0f, 0.5f, 2.0f, 3.5f, 4.5f, 5.5f),
        "V-Shape" to listOf(5.0f, 4.0f, 2.0f, -0.5f, -2.5f, -2.5f, -0.5f, 2.5f, 4.0f, 5.0f)
    )

    fun frequenciesFor(bandCount: Int): FloatArray =
        if (bandCount == 5) BAND_FREQS_5 else BAND_FREQS_10

    fun labelsFor(bandCount: Int): List<String> =
        if (bandCount == 5) BAND_LABELS_5 else BAND_LABELS_10

    /**
     * Returns a 10-element gain list matching Himig's `applyEqPresetImpl`:
     * when [bandCount] is 5, indices 0..4 hold the 5-band picks (0, 2, 5, 7, 9).
     */
    fun levelsFor(presetName: String, bandCount: Int = 10): List<Float> {
        val bands10 = PRESETS_10[presetName] ?: List(10) { 0f }
        return if (bandCount == 5) {
            listOf(
                bands10[0], bands10[2], bands10[5], bands10[7], bands10[9],
                bands10[5], bands10[6], bands10[7], bands10[8], bands10[9]
            )
        } else {
            bands10
        }
    }
}
