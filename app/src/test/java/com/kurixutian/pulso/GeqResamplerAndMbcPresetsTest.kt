package com.kurixutian.pulso

import com.kurixutian.pulso.engine.math.GeqPresets
import com.kurixutian.pulso.engine.math.MBC_BAND_COUNT
import com.kurixutian.pulso.engine.math.MbcPresets
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.ui.ConfigHistoryStack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeqResamplerAndMbcPresetsTest {

    @Test
    fun resampleGeqBands_preservesFlatAndMonotonicTiltsAcrossAllCounts() {
        val flat10 = List(10) { 0f }
        listOf(5, 10, 15, 31).forEach { count ->
            val resampled = GeqPresets.resampleGeqBands(flat10, GeqPresets.BAND_FREQS_10.toList(), GeqPresets.frequenciesFor(count).toList())
            assertEquals(count, resampled.size)
            assertTrue("Flat must stay 0 for $count", resampled.all { it == 0f })
        }

        // Descending bass tilt: +6 dB down to -4 dB
        val tilt10 = List(10) { i -> 6f - i * (10f / 9f) }
        val f10 = GeqPresets.BAND_FREQS_10.toList()
        val r15 = GeqPresets.resampleGeqBands(tilt10, f10, GeqPresets.BAND_FREQS_15.toList())
        val r31 = GeqPresets.resampleGeqBands(r15, GeqPresets.BAND_FREQS_15.toList(), GeqPresets.BAND_FREQS_31.toList())
        val r5 = GeqPresets.resampleGeqBands(r31, GeqPresets.BAND_FREQS_31.toList(), GeqPresets.BAND_FREQS_5.toList())

        assertTrue("15-band tilt monotonic", r15.zipWithNext().all { (a, b) -> a >= b - 0.001f })
        assertTrue("31-band tilt monotonic", r31.zipWithNext().all { (a, b) -> a >= b - 0.001f })
        assertTrue("5-band tilt monotonic", r5.zipWithNext().all { (a, b) -> a >= b - 0.001f })
        assertTrue("All clamped to -12..+12", r31.all { it in -12f..12f })
    }

    @Test
    fun mbcPresets_allFiveHaveFourMonotonicBandsAndSafeBounds() {
        assertEquals(5, MbcPresets.ALL.size)
        MbcPresets.ALL.forEach { preset ->
            val cfg = MbcPresets.toMbcConfig(preset)
            assertTrue(cfg.enabled)
            assertEquals(MBC_BAND_COUNT, cfg.bands.size)
            assertTrue("${preset.name} monotonic cutoffs", cfg.bands.zipWithNext().all { (a, b) -> a.cutoffFrequencyHz < b.cutoffFrequencyHz })
            cfg.bands.forEach { b ->
                assertTrue("${preset.name} ratio", b.ratio in 1.0f..10.0f)
                assertTrue("${preset.name} threshold", b.thresholdDb in -40.0f..0.0f)
                assertTrue("${preset.name} postGain", b.postGainDb in -12.0f..12.0f)
            }
        }
    }

    @Test
    fun configHistoryStack_pushesPopsCapsAt20AndClearsRedoOnNewEdit() {
        val stack = ConfigHistoryStack(maxDepth = 20)
        var cur = PulsoDspConfig(preampDb = 0f)
        assertFalse(stack.canUndo)
        assertFalse(stack.canRedo)
        assertNull(stack.undo(cur))

        for (i in 1..25) {
            val next = PulsoDspConfig(preampDb = i * 0.5f)
            stack.recordBeforeChange(cur, next)
            cur = next
        }
        assertEquals(20, stack.undoSize)
        assertTrue(stack.canUndo)

        val undone1 = stack.undo(cur)!!
        assertEquals(12.0f, undone1.preampDb, 0.001f)
        cur = undone1
        assertTrue(stack.canRedo)

        val redone = stack.redo(cur)!!
        assertEquals(12.5f, redone.preampDb, 0.001f)
        cur = redone
        assertFalse(stack.canRedo)

        cur = stack.undo(cur)!!
        assertTrue(stack.canRedo)
        val branched = PulsoDspConfig(preampDb = -3.0f)
        stack.recordBeforeChange(cur, branched)
        assertFalse("New edit must clear redo stack", stack.canRedo)
    }
}
