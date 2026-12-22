package com.kurixutian.pulso

import com.kurixutian.pulso.engine.dsp.GainRampInterpolator
import com.kurixutian.pulso.engine.math.GeqPresets
import com.kurixutian.pulso.engine.math.PulsoCurveSampler
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class GainRampInterpolatorTest {

    @Test
    fun computeBandCutoffsHz_isStrictlyIncreasingAndEndsAtMaxCutoff() {
        for (count in listOf(5, 10, 31, 64)) {
            val centers = if (count == 5 || count == 10) {
                GeqPresets.frequenciesFor(count).toList()
            } else {
                PulsoCurveSampler.logSpacedFrequencies(count)
            }
            val cutoffs = GainRampInterpolator.computeBandCutoffsHz(centers, maxCutoffHz = 20_000f)
            assertEquals(count, cutoffs.size)
            for (i in 0 until cutoffs.lastIndex) {
                assertTrue(
                    "Expected strictly increasing cutoffs for $count bands at $i: ${cutoffs[i]} vs ${cutoffs[i + 1]}",
                    cutoffs[i + 1] > cutoffs[i]
                )
            }
            val expectedFirst = sqrt(centers[0].toDouble() * centers[1].toDouble()).toFloat()
            assertEquals(expectedFirst, cutoffs[0], 0.05f)
            assertEquals(20_000f, cutoffs.last(), 0.01f)
        }
    }

    @Test
    fun interpolatePlan_scalesGainsAndPreampAccurately() {
        val plan = PulsoCurveSampler.buildPlan(
            PulsoDspConfig(
                masterEnabled = true,
                eqEnabled = true,
                bandCount = 10,
                preampDb = -4f,
                bandLevels = GeqPresets.levelsFor("Rock", 10),
                balance = 0.5f
            )
        )

        val zeroed = GainRampInterpolator.interpolatePlan(plan, 0f)
        assertTrue(zeroed.preEqGainsDb.all { it == 0f })
        assertTrue(zeroed.postEqGainsDb.all { it == 0f })
        assertEquals(0f, zeroed.leftInputGainDb, 0.001f)
        assertEquals(0f, zeroed.rightInputGainDb, 0.001f)
        assertEquals(plan.bandFrequenciesHz, zeroed.bandFrequenciesHz)
        assertEquals(plan.limiterEnabled, zeroed.limiterEnabled)

        val full = GainRampInterpolator.interpolatePlan(plan, 1f)
        assertEquals(plan, full)

        val half = GainRampInterpolator.interpolatePlan(plan, 0.5f)
        assertEquals(plan.preEqGainsDb[0] * 0.5f, half.preEqGainsDb[0], 0.001f)
        assertEquals(plan.leftInputGainDb * 0.5f, half.leftInputGainDb, 0.001f)
        assertEquals(plan.rightInputGainDb * 0.5f, half.rightInputGainDb, 0.001f)
    }

    @Test
    fun buildRampSteps_reachesExactTarget() {
        val down = GainRampInterpolator.buildRampSteps(1f, 0f, steps = 8)
        assertEquals(8, down.size)
        assertEquals(0f, down.last(), 0.0001f)
        assertTrue(down.first() < 1f)

        val up = GainRampInterpolator.buildRampSteps(0f, 1f, steps = 8)
        assertEquals(8, up.size)
        assertEquals(1f, up.last(), 0.0001f)
        assertTrue(up.first() > 0f)
    }
}
