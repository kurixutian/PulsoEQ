package com.kurixutian.pulso

import com.kurixutian.pulso.data.AutoEqCatalog
import com.kurixutian.pulso.data.EqDeviceProfile
import com.kurixutian.pulso.data.ProfileResolutionPolicy
import com.kurixutian.pulso.engine.dsp.FftSpectrumMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileResolutionAndFftTest {

    @Test
    fun profileResolution_respectsExactPrecedenceAndSkipsHimig() {
        val appDevice = EqDeviceProfile(label = "YouTube+XM5")
        val appGlobal = EqDeviceProfile(label = "YouTube")
        val deviceOnly = EqDeviceProfile(label = "XM5")

        val appProfiles = mapOf(
            ProfileResolutionPolicy.appDeviceKey("com.google.android.youtube", "bt:xm5") to appDevice,
            ProfileResolutionPolicy.appGlobalKey("com.google.android.youtube") to appGlobal
        )
        val deviceProfiles = mapOf("bt:xm5" to deviceOnly)

        assertEquals(
            "YouTube+XM5",
            ProfileResolutionPolicy.resolve("com.google.android.youtube", "bt:xm5", appProfiles, deviceProfiles)?.label
        )
        assertEquals(
            "YouTube",
            ProfileResolutionPolicy.resolve("com.google.android.youtube", "speaker", appProfiles, deviceProfiles)?.label
        )
        assertEquals(
            "XM5",
            ProfileResolutionPolicy.resolve("com.spotify.music", "bt:xm5", appProfiles, deviceProfiles)?.label
        )
        assertNull(
            ProfileResolutionPolicy.resolve("com.spotify.music", "speaker", appProfiles, deviceProfiles)
        )
        assertNull(
            ProfileResolutionPolicy.resolve("com.kurixutian.himig", "bt:xm5", appProfiles, deviceProfiles)
        )
        assertNull(
            ProfileResolutionPolicy.resolve("com.kurixutian.himig.debug", "bt:xm5", appProfiles, deviceProfiles)
        )
    }

    @Test
    fun fftSpectrumMapper_normalizesToUnitBoundsAndSmoothsDecay() {
        val fft = ByteArray(256)
        // Put strong energy at bin ~10 (~1875 Hz at 48 kHz / 256)
        fft[20] = 100
        fft[21] = 80

        val attackBins = FftSpectrumMapper.mapFftToLogBins(fft, sampleRateHz = 48_000, binCount = 32)
        assertEquals(32, attackBins.size)
        assertTrue(attackBins.all { it in 0f..1f })
        assertTrue("Expected non-zero energy in active FFT bin", attackBins.maxOrNull()!! > 0.4f)

        val decayBins = FftSpectrumMapper.mapFftToLogBins(
            fftBytes = ByteArray(256),
            sampleRateHz = 48_000,
            binCount = 32,
            previous = attackBins
        )
        val peakIdx = attackBins.indices.maxByOrNull { attackBins[it] }!!
        assertTrue(
            "Decay should stay strictly between 0 and previous peak",
            decayBins[peakIdx] > 0.01f && decayBins[peakIdx] < attackBins[peakIdx]
        )
    }

    @Test
    fun autoEqCatalog_hasCuratedEntriesAndSupportsCaseInsensitiveSearch() {
        assertTrue(AutoEqCatalog.entries.size >= 20)
        assertTrue(AutoEqCatalog.search("").size == AutoEqCatalog.entries.size)

        val sony = AutoEqCatalog.search("xm5")
        assertTrue(sony.any { it.name.contains("Sony WH-1000XM5") })
        assertNotNull(AutoEqCatalog.search("MOONDROP").firstOrNull { it.name.contains("Chu II") })
        assertTrue(AutoEqCatalog.search("nonexistent_headphone_xyz").isEmpty())
    }
}
