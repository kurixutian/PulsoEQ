package com.kurixutian.pulso

import com.kurixutian.pulso.engine.math.GRAPH_MAX_ABS_DB
import com.kurixutian.pulso.engine.math.PeqGraphMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PeqGraphMathTest {
    @Test
    fun freqRoundTrip_matchesWithinHalfPercentAndClamps() {
        val testFreqs = listOf(20f, 100f, 1000f, 10_000f, 20_000f)
        for (freq in testFreqs) {
            val normX = PeqGraphMath.freqToNormX(freq)
            assertTrue("normX out of range for $freq: $normX", normX in 0f..1f)
            val roundTrip = PeqGraphMath.normXToFreq(normX)
            val relError = abs(roundTrip - freq) / freq
            assertTrue(
                "Round-trip error too high for $freq Hz: got $roundTrip Hz (${relError * 100}%)",
                relError < 0.005f
            )
        }

        // Clamping outside bounds
        assertEquals(0f, PeqGraphMath.freqToNormX(1f), 1e-6f)
        assertEquals(1f, PeqGraphMath.freqToNormX(99_000f), 1e-6f)
        assertEquals(20f, PeqGraphMath.normXToFreq(-0.5f), 1e-3f)
        assertEquals(20_000f, PeqGraphMath.normXToFreq(1.5f), 1e-1f)
    }

    @Test
    fun dbRoundTrip_exactAtEndpointsAndZero() {
        assertEquals(0f, PeqGraphMath.dbToNormY(GRAPH_MAX_ABS_DB), 1e-6f)
        assertEquals(0.5f, PeqGraphMath.dbToNormY(0f), 1e-6f)
        assertEquals(1f, PeqGraphMath.dbToNormY(-GRAPH_MAX_ABS_DB), 1e-6f)

        assertEquals(18f, PeqGraphMath.normYToDb(0f), 1e-4f)
        assertEquals(0f, PeqGraphMath.normYToDb(0.5f), 1e-4f)
        assertEquals(-18f, PeqGraphMath.normYToDb(1f), 1e-4f)

        // 0.1 dB rounding step
        assertEquals(3.6f, PeqGraphMath.normYToDb(PeqGraphMath.dbToNormY(3.6f)), 1e-4f)
        assertEquals(-18f, PeqGraphMath.normYToDb(2.0f), 1e-4f)
        assertEquals(18f, PeqGraphMath.normYToDb(-1.0f), 1e-4f)
    }

    @Test
    fun findNearestPeqNode_selectsClosestWithinRadiusAndMissesOutside() {
        val nodes = listOf(
            100f to 100f,
            200f to 100f,
            300f to 120f
        )
        assertEquals(0, PeqGraphMath.findNearestPeqNode(110f, 105f, nodes, hitRadiusPx = 40f))
        assertEquals(1, PeqGraphMath.findNearestPeqNode(190f, 95f, nodes, hitRadiusPx = 40f))
        assertEquals(2, PeqGraphMath.findNearestPeqNode(310f, 130f, nodes, hitRadiusPx = 40f))
        // Outside hit radius -> yield for scrolling
        assertEquals(-1, PeqGraphMath.findNearestPeqNode(150f, 200f, nodes, hitRadiusPx = 40f))
        assertEquals(-1, PeqGraphMath.findNearestPeqNode(100f, 100f, emptyList(), hitRadiusPx = 40f))
    }

    @Test
    fun formatFreqLabel_formatsHzAndKhzCleanly() {
        assertEquals("105 Hz", PeqGraphMath.formatFreqLabel(105f))
        assertEquals("1.25 kHz", PeqGraphMath.formatFreqLabel(1250f))
        assertEquals("12.5 kHz", PeqGraphMath.formatFreqLabel(12_500f))
    }
}
