package com.kurixutian.pulso

import com.kurixutian.pulso.engine.math.EqPresetCategory
import com.kurixutian.pulso.engine.math.GeqPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeqPresetsTest {

    @Test
    fun allFiveCategories_arePopulatedAndWithinBounds() {
        EqPresetCategory.entries.forEach { cat ->
            val items = GeqPresets.byCategory(cat)
            assertTrue("Category $cat should have at least 1 preset", items.isNotEmpty())
            items.forEach { preset ->
                assertEquals("${preset.name} must have 10 bands", 10, preset.bands10.size)
                assertTrue("${preset.name} subtitle must be non-blank", preset.subtitle.isNotBlank())
                assertTrue("${preset.name} bands must stay in -12..+12 dB", preset.bands10.all { it in -12f..12f })
            }
        }
        assertEquals(GeqPresets.ALL.size, GeqPresets.NAMES.distinct().size)
    }

    @Test
    fun flatPreset_isAllZeroAcross10And5Bands() {
        val flat10 = GeqPresets.levelsFor("Flat", 10)
        val flat5 = GeqPresets.levelsFor("Flat", 5)
        assertTrue(flat10.all { it == 0f })
        assertTrue(flat5.all { it == 0f })
    }

    @Test
    fun deepSubBass_boostsSubAndAppliesAntiMudDipAt250Hz() {
        val sub = GeqPresets.find("Deep Sub-Bass")!!
        assertTrue("31 Hz boosted", sub.bands10[0] >= 4f)
        assertTrue("62 Hz boosted", sub.bands10[1] >= 4f)
        assertTrue("250 Hz <= 0 dB anti-mud", sub.bands10[3] <= 0f)
    }

    @Test
    fun fiveBandLogInterpolation_tracksTenBandCurveAccurately() {
        // Test linear ramp on log2 scale: each octave +1 dB from 31->16k (idx 0..9).
        val ramp = List(10) { it.toFloat() }
        val mapped5 = GeqPresets.interpolateToBandCount(ramp, 5)
        assertEquals(10, mapped5.size)
        // 60 Hz sits just below 62 Hz (idx 1) -> ~0.95 dB
        assertTrue("60 Hz expected ~0.95, got ${mapped5[0]}", mapped5[0] in 0.85f..1.05f)
        // 230 Hz sits between 125 Hz (2) and 250 Hz (3) -> ~2.88 dB
        assertTrue("230 Hz expected ~2.88, got ${mapped5[1]}", mapped5[1] in 2.75f..3.00f)
        // 910 Hz sits between 500 Hz (4) and 1000 Hz (5) -> ~4.86 dB
        assertTrue("910 Hz expected ~4.86, got ${mapped5[2]}", mapped5[2] in 4.70f..5.00f)
        // 3600 Hz sits between 2000 Hz (6) and 4000 Hz (7) -> ~6.85 dB
        assertTrue("3600 Hz expected ~6.85, got ${mapped5[3]}", mapped5[3] in 6.70f..7.00f)
        // 14000 Hz sits between 8000 Hz (8) and 16000 Hz (9) -> ~8.81 dB
        assertTrue("14000 Hz expected ~8.81, got ${mapped5[4]}", mapped5[4] in 8.65f..8.95f)
        // Unused trailing slots stay 0f
        assertTrue((5..9).all { mapped5[it] == 0f })
    }

    @Test
    fun allPresets_fiveBandInterpolation_staysWithinBounds() {
        GeqPresets.ALL.forEach { preset ->
            val b5 = preset.bandsForCount(5)
            assertEquals(10, b5.size)
            assertTrue("${preset.name} 5-band bounds", b5.all { it in -12f..12f })
        }
    }
}
