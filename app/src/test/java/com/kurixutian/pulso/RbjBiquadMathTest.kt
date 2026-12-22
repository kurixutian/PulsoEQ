package com.kurixutian.pulso

import com.kurixutian.pulso.engine.math.PeqBand
import com.kurixutian.pulso.engine.math.PeqFilterType
import com.kurixutian.pulso.engine.math.RbjBiquadMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RbjBiquadMathTest {

    @Test
    fun zeroGainBand_isFlatAcrossSpectrum() {
        val band = PeqBand(enabled = true, type = PeqFilterType.PK, frequencyHz = 1000f, gainDb = 0f, q = 1.41f)
        val coeffs = RbjBiquadMath.computeCoeffs(band)
        for (freq in listOf(20.0, 60.0, 250.0, 1000.0, 4000.0, 10_000.0, 18_000.0)) {
            assertEquals("Expected 0 dB at $freq Hz", 0.0, RbjBiquadMath.magnitudeDb(coeffs, freq), 1e-6)
        }
    }

    @Test
    fun disabledBand_contributesZeroDb() {
        val band = PeqBand(enabled = false, type = PeqFilterType.PK, frequencyHz = 1000f, gainDb = 10f, q = 1.0f)
        assertEquals(0.0, RbjBiquadMath.cascadeMagnitudeDb(listOf(band), 1000.0), 1e-6)
    }

    @Test
    fun peakingFilter_hitsTargetGainAtCenterAndReturnsNearZeroFarAway() {
        val band = PeqBand(enabled = true, type = PeqFilterType.PK, frequencyHz = 1000f, gainDb = 6f, q = 1.41f)
        val coeffs = RbjBiquadMath.computeCoeffs(band, sampleRateHz = 48_000.0)

        assertEquals(6.0, RbjBiquadMath.magnitudeDb(coeffs, 1000.0, 48_000.0), 0.05)
        assertTrue(kotlin.math.abs(RbjBiquadMath.magnitudeDb(coeffs, 50.0, 48_000.0)) < 0.15)
        assertTrue(kotlin.math.abs(RbjBiquadMath.magnitudeDb(coeffs, 15_000.0, 48_000.0)) < 0.15)
    }

    @Test
    fun lowShelf_boostsLowsAndStaysFlatAtHighs() {
        val band = PeqBand(enabled = true, type = PeqFilterType.LSC, frequencyHz = 100f, gainDb = 6f, q = 0.707f)
        val coeffs = RbjBiquadMath.computeCoeffs(band, sampleRateHz = 48_000.0)

        assertTrue(RbjBiquadMath.magnitudeDb(coeffs, 25.0, 48_000.0) > 5.5)
        assertEquals(0.0, RbjBiquadMath.magnitudeDb(coeffs, 10_000.0, 48_000.0), 0.05)
    }

    @Test
    fun highShelf_boostsHighsAndStaysFlatAtLows() {
        val band = PeqBand(enabled = true, type = PeqFilterType.HSC, frequencyHz = 6000f, gainDb = 6f, q = 0.707f)
        val coeffs = RbjBiquadMath.computeCoeffs(band, sampleRateHz = 48_000.0)

        assertEquals(0.0, RbjBiquadMath.magnitudeDb(coeffs, 50.0, 48_000.0), 0.05)
        assertTrue(RbjBiquadMath.magnitudeDb(coeffs, 18_000.0, 48_000.0) > 5.0)
    }

    @Test
    fun qFactorAboveTen_isSupportedUpToSixteen() {
        val wide = PeqBand(enabled = true, type = PeqFilterType.PK, frequencyHz = 1000f, gainDb = 6f, q = 1.0f)
        val narrow = PeqBand(enabled = true, type = PeqFilterType.PK, frequencyHz = 1000f, gainDb = 6f, q = 16.0f).clamped()
        assertEquals(16f, narrow.q, 0.001f)

        val wideAtOffset = RbjBiquadMath.cascadeMagnitudeDb(listOf(wide), 1200.0)
        val narrowAtOffset = RbjBiquadMath.cascadeMagnitudeDb(listOf(narrow), 1200.0)
        assertTrue("Expected narrower Q=16 band to drop faster off-center", narrowAtOffset < wideAtOffset)
    }

    @Test
    fun lowPassAndHighPass_shapeSpectrumEvenAtZeroGain() {
        val lp = PeqBand(enabled = true, type = PeqFilterType.LP, frequencyHz = 1000f, gainDb = 0f, q = 0.707f)
        assertEquals(0.0, RbjBiquadMath.cascadeMagnitudeDb(listOf(lp), 100.0), 0.1)
        assertEquals(-3.01, RbjBiquadMath.cascadeMagnitudeDb(listOf(lp), 1000.0), 0.2)
        assertTrue(RbjBiquadMath.cascadeMagnitudeDb(listOf(lp), 8000.0) < -30.0)

        val hp = PeqBand(enabled = true, type = PeqFilterType.HP, frequencyHz = 1000f, gainDb = 0f, q = 0.707f)
        assertTrue(RbjBiquadMath.cascadeMagnitudeDb(listOf(hp), 100.0) < -30.0)
        assertEquals(-3.01, RbjBiquadMath.cascadeMagnitudeDb(listOf(hp), 1000.0), 0.2)
        assertEquals(0.0, RbjBiquadMath.cascadeMagnitudeDb(listOf(hp), 8000.0), 0.1)
    }

    @Test
    fun bandPassAndNotch_shapeSpectrumEvenAtZeroGain() {
        val bp = PeqBand(enabled = true, type = PeqFilterType.BP, frequencyHz = 1000f, gainDb = 0f, q = 2.0f)
        assertEquals(0.0, RbjBiquadMath.cascadeMagnitudeDb(listOf(bp), 1000.0), 0.05)
        assertTrue(RbjBiquadMath.cascadeMagnitudeDb(listOf(bp), 100.0) < -20.0)
        assertTrue(RbjBiquadMath.cascadeMagnitudeDb(listOf(bp), 10_000.0) < -20.0)

        val notch = PeqBand(enabled = true, type = PeqFilterType.NO, frequencyHz = 1000f, gainDb = 0f, q = 4.0f)
        assertTrue(RbjBiquadMath.cascadeMagnitudeDb(listOf(notch), 1000.0) < -40.0)
        assertEquals(0.0, RbjBiquadMath.cascadeMagnitudeDb(listOf(notch), 100.0), 0.1)
        assertEquals(0.0, RbjBiquadMath.cascadeMagnitudeDb(listOf(notch), 10_000.0), 0.1)
    }
}
