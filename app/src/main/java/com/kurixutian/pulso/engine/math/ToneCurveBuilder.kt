package com.kurixutian.pulso.engine.math

import kotlin.math.pow

data class ToneBiquadResult(
    val headroomDb: Float,
    val bands: List<PeqBand>
)

/**
 * Builds the Tone (Bass & Treble) biquad shelf curve matching Himig's
 * `OreoAudioDspEngine.computeTonePeqConfig`.
 */
object ToneCurveBuilder {
    fun build(tone: ToneConfig): ToneBiquadResult {
        val safe = tone.clamped()
        if (!safe.enabled) return ToneBiquadResult(headroomDb = 0f, bands = emptyList())

        val bassFrac = safe.bassBoostPercent / 100.0
        val trebleFrac = safe.trebleBoostPercent / 100.0
        val bassGainDb = if (safe.bassBoostPercent > 0) 12.5 * bassFrac.pow(0.85) else 0.0
        val trebleGainDb = if (safe.trebleBoostPercent > 0) 8.0 * trebleFrac else 0.0
        val headroomDb = (-0.30 * maxOf(bassGainDb, trebleGainDb)).coerceAtLeast(-4.0).toFloat()

        val bands = buildList {
            if (safe.bassBoostPercent > 0) {
                add(
                    PeqBand(
                        enabled = true,
                        type = PeqFilterType.LSC,
                        frequencyHz = safe.bassBoostFreqHz.toFloat(),
                        gainDb = bassGainDb.toFloat(),
                        q = 0.78f
                    )
                )
                if (safe.bassBoostPercent > 25 && safe.bassBoostFreqHz < 180) {
                    add(
                        PeqBand(
                            enabled = true,
                            type = PeqFilterType.PK,
                            frequencyHz = 240f,
                            gainDb = (-1.5 * bassFrac).toFloat(),
                            q = 1.2f
                        )
                    )
                }
            }
            if (safe.trebleBoostPercent > 0) {
                add(
                    PeqBand(
                        enabled = true,
                        type = PeqFilterType.HSC,
                        frequencyHz = 6000f,
                        gainDb = trebleGainDb.toFloat(),
                        q = 0.707f
                    )
                )
            }
        }

        return ToneBiquadResult(headroomDb = headroomDb, bands = bands)
    }
}
