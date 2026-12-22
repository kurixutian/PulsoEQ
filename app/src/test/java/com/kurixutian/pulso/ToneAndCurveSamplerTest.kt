package com.kurixutian.pulso

import com.kurixutian.pulso.engine.math.AbCompareSlot
import com.kurixutian.pulso.engine.math.AbCompareState
import com.kurixutian.pulso.engine.math.AudioPipelineMode
import com.kurixutian.pulso.engine.math.GeqPresets
import com.kurixutian.pulso.engine.math.PeqBand
import com.kurixutian.pulso.engine.math.PeqFilterType
import com.kurixutian.pulso.engine.math.PulsoCurveSampler
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.math.ToneConfig
import com.kurixutian.pulso.engine.math.ToneCurveBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToneAndCurveSamplerTest {

    @Test
    fun toneAntiMudDip_triggersOnlyWhenBassOver25AndFreqBelow180() {
        val withDip = ToneCurveBuilder.build(ToneConfig(enabled = true, bassBoostPercent = 50, bassBoostFreqHz = 100))
        assertTrue(withDip.bands.any { it.type == PeqFilterType.PK && it.frequencyHz == 240f && it.gainDb < 0f })

        val lowBass = ToneCurveBuilder.build(ToneConfig(enabled = true, bassBoostPercent = 25, bassBoostFreqHz = 100))
        assertFalse(lowBass.bands.any { it.type == PeqFilterType.PK && it.frequencyHz == 240f })

        val highFreq = ToneCurveBuilder.build(ToneConfig(enabled = true, bassBoostPercent = 80, bassBoostFreqHz = 180))
        assertFalse(highFreq.bands.any { it.type == PeqFilterType.PK && it.frequencyHz == 240f })
    }

    @Test
    fun toneHeadroomPreCut_capsAtMinus4Db() {
        val maxBass = ToneCurveBuilder.build(ToneConfig(enabled = true, bassBoostPercent = 100, bassBoostFreqHz = 100))
        // 12.5 * -0.30 = -3.75 dB (just under cap)
        assertEquals(-3.75f, maxBass.headroomDb, 0.01f)
        assertTrue(maxBass.headroomDb >= -4.0f)
    }

    @Test
    fun pipelineModes_splitPreEqAndPostEqCorrectly() {
        val base = PulsoDspConfig(
            masterEnabled = true,
            eqEnabled = true,
            peqMode = false,
            bandCount = 10,
            bandLevels = GeqPresets.levelsFor("Rock", 10)
        )

        val controlled = PulsoCurveSampler.buildPlan(base.copy(pipelineMode = AudioPipelineMode.CONTROLLED))
        assertEquals(4.0f, controlled.preEqGainsDb[0], 0.001f)
        assertTrue(controlled.postEqGainsDb.all { it == 0f })

        val transparent = PulsoCurveSampler.buildPlan(base.copy(pipelineMode = AudioPipelineMode.TRANSPARENT))
        assertTrue(transparent.preEqGainsDb.all { it == 0f })
        assertEquals(4.0f, transparent.postEqGainsDb[0], 0.001f)

        val maximum = PulsoCurveSampler.buildPlan(base.copy(pipelineMode = AudioPipelineMode.MAXIMUM))
        assertEquals(2.0f, maximum.preEqGainsDb[0], 0.001f)
        assertEquals(2.0f, maximum.postEqGainsDb[0], 0.001f)
    }

    @Test
    fun channelBalance_respectsDeadzoneAndDbAttenuation() {
        val center = PulsoCurveSampler.buildPlan(PulsoDspConfig(balance = 0.005f))
        assertEquals(0f, center.leftInputGainDb, 0.001f)
        assertEquals(0f, center.rightInputGainDb, 0.001f)

        val rightHalf = PulsoCurveSampler.buildPlan(PulsoDspConfig(balance = 0.5f))
        assertEquals(-6.02f, rightHalf.leftInputGainDb, 0.05f)
        assertEquals(0f, rightHalf.rightInputGainDb, 0.001f)

        val fullLeft = PulsoCurveSampler.buildPlan(PulsoDspConfig(balance = -1f))
        assertEquals(0f, fullLeft.leftInputGainDb, 0.001f)
        assertEquals(-60f, fullLeft.rightInputGainDb, 0.001f)
    }

    @Test
    fun peqResolutionBands_supports31And64LogSpacedBands() {
        val base = PulsoDspConfig(
            eqEnabled = true,
            peqMode = true,
            peqBands = listOf(PeqBand(true, PeqFilterType.PK, 1000f, 6f, 1.41f))
        )

        val plan31 = PulsoCurveSampler.buildPlan(base.copy(peqResolutionBands = 31))
        assertEquals(31, plan31.bandFrequenciesHz.size)
        assertEquals(20f, plan31.bandFrequenciesHz.first(), 0.05f)
        assertEquals(20_000f, plan31.bandFrequenciesHz.last(), 1.0f)

        val plan64 = PulsoCurveSampler.buildPlan(base.copy(peqResolutionBands = 64))
        assertEquals(64, plan64.bandFrequenciesHz.size)
        assertEquals(20f, plan64.bandFrequenciesHz.first(), 0.05f)
        assertEquals(20_000f, plan64.bandFrequenciesHz.last(), 1.0f)
    }

    @Test
    fun masterBypass_zeroesGainsAndDisablesLimiter() {
        val plan = PulsoCurveSampler.buildPlan(
            PulsoDspConfig(
                masterEnabled = false,
                eqEnabled = true,
                preampDb = -4f,
                bandLevels = GeqPresets.levelsFor("Bass Boost", 10),
                limiterEnabled = true,
                balance = 0.5f
            )
        )
        assertTrue(plan.isBypassed)
        assertFalse(plan.limiterEnabled)
        assertEquals(0f, plan.leftInputGainDb, 0.001f)
        assertEquals(0f, plan.rightInputGainDb, 0.001f)
        assertTrue(plan.preEqGainsDb.all { it == 0f })
        assertTrue(plan.postEqGainsDb.all { it == 0f })
    }

    @Test
    fun displayCurve_returnsRequestedLogSpacedPoints() {
        val curve = PulsoCurveSampler.sampleDisplayCurve(
            PulsoDspConfig(
                eqEnabled = true,
                peqMode = true,
                peqBands = listOf(PeqBand(true, PeqFilterType.PK, 1000f, 6f, 1.41f))
            ),
            points = 128
        )
        assertEquals(128, curve.size)
        val peak = curve.maxByOrNull { it.second }!!
        assertTrue(peak.first in 900f..1100f)
        assertEquals(6f, peak.second, 0.25f)
    }

    @Test
    fun channelSplitPlanAndDisplayCurve_computeLeftAndRightIndependently() {
        val leftLevels = List(10) { if (it == 0) 6f else 0f }
        val rightLevels = List(10) { if (it == 9) -4f else 0f }
        val cfg = PulsoDspConfig(
            masterEnabled = true,
            eqEnabled = true,
            peqMode = false,
            bandCount = 10,
            bandLevels = leftLevels,
            channelSplitEnabled = true,
            rightBandLevels = rightLevels,
            pipelineMode = AudioPipelineMode.CONTROLLED
        )

        val plan = PulsoCurveSampler.buildPlan(cfg)
        assertTrue(plan.channelSplitEnabled)
        assertEquals(6f, plan.preEqGainsDb[0], 0.001f)
        assertEquals(0f, plan.preEqGainsDb[9], 0.001f)
        assertEquals(0f, plan.rightPreEqGainsDb[0], 0.001f)
        assertEquals(-4f, plan.rightPreEqGainsDb[9], 0.001f)

        val leftCurve = PulsoCurveSampler.sampleDisplayCurveForChannel(cfg, isRightChannel = false, points = 64)
        val rightCurve = PulsoCurveSampler.sampleDisplayCurveForChannel(cfg, isRightChannel = true, points = 64)
        assertEquals(6f, leftCurve.first().second, 0.2f)
        assertEquals(0f, rightCurve.first().second, 0.2f)
        assertEquals(-4f, rightCurve.last().second, 0.2f)
    }

    @Test
    fun abCompareState_togglesCopiesAndUpdatesActiveSlot() {
        val cfgA = PulsoDspConfig(preampDb = 2f, preset = "A")
        val cfgB = PulsoDspConfig(preampDb = -3f, preset = "B")
        var state = AbCompareState(activeSlot = AbCompareSlot.A, slotA = cfgA, slotB = cfgB)

        assertEquals("A", state.activeConfig.preset)
        state = state.toggleSlot()
        assertEquals(AbCompareSlot.B, state.activeSlot)
        assertEquals("B", state.activeConfig.preset)

        val updatedB = cfgB.copy(preampDb = -5f)
        state = state.updateActive(updatedB)
        assertEquals(-5f, state.slotB.preampDb, 0.001f)
        assertEquals(2f, state.slotA.preampDb, 0.001f)

        state = state.copyActiveToOther()
        assertEquals(-5f, state.slotA.preampDb, 0.001f)
        assertEquals("B", state.slotA.preset)
    }

    @Test
    fun geqPresets_all14EntriesHaveValid10And5BandCurves() {
        val expected = listOf(
            "Flat", "Bass Boost", "Vocal", "Rock", "Electronic", "Acoustic",
            "Pop", "Jazz", "Classical", "Hip-Hop", "R&B", "Warm", "Treble Boost", "V-Shape"
        )
        assertEquals(expected, GeqPresets.NAMES)
        GeqPresets.NAMES.forEach { name ->
            val g10 = GeqPresets.levelsFor(name, 10)
            val g5 = GeqPresets.levelsFor(name, 5)
            assertEquals("$name 10-band size", 10, g10.size)
            assertEquals("$name 5-band size", 10, g5.size)
            assertTrue("$name bounds", g10.all { it in -12f..12f })
            assertEquals("$name 5-band map[0]", g10[0], g5[0], 0.001f)
            assertEquals("$name 5-band map[1]", g10[2], g5[1], 0.001f)
            assertEquals("$name 5-band map[2]", g10[5], g5[2], 0.001f)
            assertEquals("$name 5-band map[3]", g10[7], g5[3], 0.001f)
            assertEquals("$name 5-band map[4]", g10[9], g5[4], 0.001f)
        }
    }
}
