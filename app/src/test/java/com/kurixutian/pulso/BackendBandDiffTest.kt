package com.kurixutian.pulso

import com.kurixutian.pulso.engine.dsp.DspBackendDiffTracker
import com.kurixutian.pulso.engine.math.MbcConfig
import com.kurixutian.pulso.engine.math.PulsoCurveSampler
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendBandDiffTest {
    private val clampEq: (Float) -> Float = { it.coerceIn(-24f, 24f) }
    private val clampIn: (Float) -> Float = { it.coerceIn(-60f, 24f) }
    private val clampThresh: (Float) -> Float = { it.coerceIn(-24f, 0f) }
    private val clampRatio: (Float) -> Float = { it.coerceIn(1f, 20f) }

    @Test
    fun initialWrite_updatesAllBandsAndStages() {
        val tracker = DspBackendDiffTracker(10)
        val plan = PulsoCurveSampler.buildPlan(PulsoDspConfig(masterEnabled = true, eqEnabled = true, bandCount = 10))
        val diff = tracker.computeDiff(plan, clampEq, clampIn, clampThresh, clampRatio)

        assertEquals(10, diff.changedLinkedIndices.size)
        assertTrue(diff.updateInputGain)
        assertTrue(diff.updateMbc)
        assertTrue(diff.updateLimiter)
    }

    @Test
    fun singleBandChange_tenBandGeq_updatesOnlyThatBand() {
        val tracker = DspBackendDiffTracker(10)
        val base = PulsoDspConfig(
            masterEnabled = true,
            eqEnabled = true,
            bandCount = 10,
            autoHeadroomEnabled = false,
            bandLevels = List(10) { 0f }
        )
        val basePlan = PulsoCurveSampler.buildPlan(base)
        tracker.commit(basePlan, clampEq, clampIn, clampThresh, clampRatio)

        val noOp = tracker.computeDiff(basePlan, clampEq, clampIn, clampThresh, clampRatio)
        assertEquals(0, noOp.changedLinkedIndices.size)
        assertFalse(noOp.updateInputGain)
        assertFalse(noOp.updateMbc)
        assertFalse(noOp.updateLimiter)

        val tweakedLevels = base.bandLevels.toMutableList().apply { this[3] = 4.5f }
        val nextPlan = PulsoCurveSampler.buildPlan(base.copy(bandLevels = tweakedLevels))
        val diff = tracker.computeDiff(nextPlan, clampEq, clampIn, clampThresh, clampRatio)

        assertArrayEquals(intArrayOf(3), diff.changedLinkedIndices)
        assertFalse(diff.updateInputGain)
        assertFalse(diff.updateMbc)
        assertFalse(diff.updateLimiter)

        val autoHeadroomPlan = PulsoCurveSampler.buildPlan(
            base.copy(autoHeadroomEnabled = true, bandLevels = tweakedLevels)
        )
        val autoDiff = tracker.computeDiff(autoHeadroomPlan, clampEq, clampIn, clampThresh, clampRatio)
        assertArrayEquals(intArrayOf(3), autoDiff.changedLinkedIndices)
        assertTrue(autoDiff.updateInputGain)
        assertEquals(-4.5f, autoHeadroomPlan.autoHeadroomOffsetDb, 1e-4f)
    }

    @Test
    fun channelSplitChange_updatesOnlyModifiedChannelSide() {
        val tracker = DspBackendDiffTracker(10)
        val base = PulsoDspConfig(
            masterEnabled = true,
            eqEnabled = true,
            bandCount = 10,
            channelSplitEnabled = true,
            bandLevels = List(10) { 0f },
            rightBandLevels = List(10) { 0f }
        )
        tracker.commit(PulsoCurveSampler.buildPlan(base), clampEq, clampIn, clampThresh, clampRatio)

        val tweakedRight = List(10) { if (it == 7) -3.0f else 0f }
        val nextPlan = PulsoCurveSampler.buildPlan(base.copy(rightBandLevels = tweakedRight))
        val diff = tracker.computeDiff(nextPlan, clampEq, clampIn, clampThresh, clampRatio)

        assertEquals(0, diff.changedLeftIndices.size)
        assertArrayEquals(intArrayOf(7), diff.changedRightIndices)
        assertFalse(diff.updateInputGain)
        assertFalse(diff.updateMbc)
        assertFalse(diff.updateLimiter)
    }

    @Test
    fun reset_forcesFullRewriteOnNextApply() {
        val tracker = DspBackendDiffTracker(10)
        val plan = PulsoCurveSampler.buildPlan(PulsoDspConfig(masterEnabled = true, eqEnabled = true, bandCount = 10))
        tracker.commit(plan, clampEq, clampIn, clampThresh, clampRatio)

        tracker.reset()
        val diff = tracker.computeDiff(plan, clampEq, clampIn, clampThresh, clampRatio)
        assertEquals(10, diff.changedLinkedIndices.size)
        assertTrue(diff.updateInputGain)
        assertTrue(diff.updateMbc)
        assertTrue(diff.updateLimiter)
    }

    @Test
    fun highRes64Band_singleBandDiff_skipsUnchangedBands() {
        val tracker = DspBackendDiffTracker(64)
        val basePlan = PulsoCurveSampler.buildPlan(
            PulsoDspConfig(masterEnabled = true, eqEnabled = true, peqMode = true, peqResolutionBands = 64)
        )
        tracker.commit(basePlan, clampEq, clampIn, clampThresh, clampRatio)

        val modifiedPre = basePlan.preEqGainsDb.toMutableList().apply { this[42] = 2.0f }
        val nextPlan = basePlan.copy(preEqGainsDb = modifiedPre, mbc = MbcConfig(enabled = false))
        val diff = tracker.computeDiff(nextPlan, clampEq, clampIn, clampThresh, clampRatio)

        assertArrayEquals(intArrayOf(42), diff.changedLinkedIndices)
        assertFalse(diff.updateInputGain)
        assertFalse(diff.updateMbc)
        assertFalse(diff.updateLimiter)
    }
}
