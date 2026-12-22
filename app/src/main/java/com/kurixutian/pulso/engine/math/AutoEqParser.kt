package com.kurixutian.pulso.engine.math

import java.util.Locale

data class ParsedAutoEqProfile(
    val preampDb: Float,
    val bands: List<PeqBand>
)

private val PREAMP_REGEX = Regex("""(?i)^\s*Preamp\s*:\s*([+-]?\d+(?:[.,]\d+)?)\s*dB""")
private val FILTER_REGEX = Regex(
    """(?i)^\s*Filter(?:\s+\d+)?\s*:\s*(ON|OFF)\s+([A-Z]+)\s+Fc\s+(\d+(?:[.,]\d+)?)\s*(?:Hz)?(?:\s+Gain\s+([+-]?\d+(?:[.,]\d+)?)\s*dB)?(?:\s+Q\s+(\d+(?:[.,]\d+)?))?"""
)

fun parseEqualizerApoTxt(rawText: String): Result<ParsedAutoEqProfile> {
    if (rawText.isBlank()) {
        return Result.failure(IllegalArgumentException("The selected file is empty."))
    }

    var preampDb = 0f
    val bands = mutableListOf<PeqBand>()

    rawText.lineSequence().forEach { line ->
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach

        PREAMP_REGEX.find(trimmed)?.let { m ->
            preampDb = (m.groupValues[1].replace(',', '.').toFloatOrNull() ?: 0f)
                .coerceIn(MIN_PREAMP_DB, MAX_PREAMP_DB)
            return@forEach
        }

        FILTER_REGEX.find(trimmed)?.let { m ->
            if (bands.size >= MAX_PEQ_BANDS) return@forEach
            val isOn = m.groupValues[1].equals("ON", ignoreCase = true)
            val rawType = m.groupValues[2].uppercase(Locale.ROOT)
            val filterType = when {
                rawType.startsWith("LS") -> PeqFilterType.LSC
                rawType.startsWith("HS") -> PeqFilterType.HSC
                rawType == "LP" || rawType == "LPQ" -> PeqFilterType.LP
                rawType == "HP" || rawType == "HPQ" -> PeqFilterType.HP
                rawType.startsWith("BP") -> PeqFilterType.BP
                rawType == "NO" || rawType == "NOTCH" -> PeqFilterType.NO
                else -> PeqFilterType.PK
            }
            val fc = (m.groupValues[3].replace(',', '.').toFloatOrNull() ?: 1000f)
                .coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ)
            val gain = (m.groupValues[4].replace(',', '.').toFloatOrNull() ?: 0f)
                .coerceIn(MIN_PEQ_GAIN_DB, MAX_PEQ_GAIN_DB)
            val q = (m.groupValues[5].replace(',', '.').toFloatOrNull() ?: 1.41f)
                .coerceIn(MIN_Q, MAX_Q)

            bands.add(
                PeqBand(
                    enabled = isOn,
                    type = filterType,
                    frequencyHz = fc,
                    gainDb = gain,
                    q = q
                )
            )
        }
    }

    if (bands.isEmpty()) {
        return Result.failure(
            IllegalArgumentException("No Equalizer APO / AutoEQ filter bands found in file.")
        )
    }

    return Result.success(ParsedAutoEqProfile(preampDb = preampDb, bands = bands))
}
