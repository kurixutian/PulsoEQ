package com.kurixutian.pulso

import com.kurixutian.pulso.engine.math.Iso226Loudness
import com.kurixutian.pulso.engine.math.PeqBand
import com.kurixutian.pulso.engine.math.PeqFilterType
import com.kurixutian.pulso.engine.math.PulsoCurveSampler
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.math.ToneConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoHeadroomAndIso226Test {

    @Test
    fun autoHeadroom_computesExactNegativePeakForGeqPeqAndTone() {
        val geq = PulsoDspConfig(
            masterEnabled = true, eqEnabled = true, bandCount = 10,
            bandLevels = listOf(5.5f, 3.0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            autoHeadroomEnabled = true
        )
        val geqPlan = PulsoCurveSampler.buildPlan(geq)
        assertEquals(-5.5f, geqPlan.autoHeadroomOffsetDb, 0.01f)
        assertEquals(-5.5f, geqPlan.leftInputGainDb, 0.01f)

        val peq = PulsoDspConfig(
            masterEnabled = true, eqEnabled = true, peqMode = true,
            peqBands = listOf(PeqBand(true, PeqFilterType.PK, 1000f, 8.0f, 1.41f)),
            autoHeadroomEnabled = true
        )
        val peqPlan = PulsoCurveSampler.buildPlan(peq)
        assertEquals(-8.0f, peqPlan.autoHeadroomOffsetDb, 0.35f)

        val toneOnly = PulsoDspConfig(
            masterEnabled = true, eqEnabled = false,
            tone = ToneConfig(enabled = true, bassBoostPercent = 100, bassBoostFreqHz = 100),
            autoHeadroomEnabled = true
        )
        val tonePlan = PulsoCurveSampler.buildPlan(toneOnly)
        assertTrue("Tone auto-headroom should cut >= 8 dB, got ${tonePlan.autoHeadroomOffsetDb}", tonePlan.autoHeadroomOffsetDb <= -8.0f)
    }

    @Test
    fun autoHeadroom_returnsZeroWhenDisabledOrCutOnly() {
        val cutOnly = PulsoDspConfig(
            masterEnabled = true, eqEnabled = true, bandCount = 10,
            bandLevels = listOf(-4f, -2f, 0f, -1f, -3f, 0f, 0f, 0f, 0f, 0f),
            autoHeadroomEnabled = true
        )
        assertEquals(0f, PulsoCurveSampler.buildPlan(cutOnly).autoHeadroomOffsetDb, 0.001f)

        val disabled = cutOnly.copy(
            bandLevels = listOf(6f, 4f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            autoHeadroomEnabled = false
        )
        val plan = PulsoCurveSampler.buildPlan(disabled)
        assertEquals(0f, plan.autoHeadroomOffsetDb, 0.001f)
        assertEquals(0f, plan.leftInputGainDb, 0.001f)
    }

    @Test
    fun autoHeadroom_clampsExtremeGainToMinus18Db() {
        val extreme = PulsoDspConfig(
            masterEnabled = true, eqEnabled = true, peqMode = true,
            peqBands = listOf(
                PeqBand(true, PeqFilterType.PK, 1000f, 18f, 1.0f),
                PeqBand(true, PeqFilterType.PK, 1000f, 12f, 1.0f)
            ),
            autoHeadroomEnabled = true
        )
        val plan = PulsoCurveSampler.buildPlan(extreme)
        assertEquals(-18f, plan.autoHeadroomOffsetDb, 0.001f)
    }

    @Test
    fun iso226_isFlatAtOrAboveReferenceAndScalesSmoothlyBelow() {
        assertTrue(Iso226Loudness.buildBands(0.80f, refPercent = 80, strengthPercent = 100).isEmpty())
        assertTrue(Iso226Loudness.buildBands(1.00f, refPercent = 80, strengthPercent = 100).isEmpty())
        assertTrue(Iso226Loudness.buildBands(0.20f, refPercent = 80, strengthPercent = 0).isEmpty())

        val lowFull = Iso226Loudness.previewLowBoostDb(0.20f, refPercent = 80, strengthPercent = 100)
        val lowHalf = Iso226Loudness.previewLowBoostDb(0.20f, refPercent = 80, strengthPercent = 50)
        val midVol = Iso226Loudness.previewLowBoostDb(0.50f, refPercent = 80, strengthPercent = 100)

        assertTrue("Expected low boost > mid volume boost", lowFull > midVol)
        assertTrue("Expected mid volume boost > 0", midVol > 0.5f)
        assertEquals(lowFull * 0.5f, lowHalf, 0.01f)
        assertTrue("High shelf smaller than low shelf", Iso226Loudness.previewHighBoostDb(0.2f, 80, 100) < lowFull)
    }
}
