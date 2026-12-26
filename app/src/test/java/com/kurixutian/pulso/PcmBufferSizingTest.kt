package com.kurixutian.pulso

import com.kurixutian.pulso.engine.pcm.HalBufferInfo
import com.kurixutian.pulso.engine.pcm.PcmBufferSizing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PcmBufferSizingTest {

    @Test
    fun computeBufferBytes_alignsToStereoFloatFramesAndRespectsMin() {
        val frame = PcmBufferSizing.STEREO_FLOAT_BYTES_PER_FRAME
        val minBuf = 3841 // deliberately misaligned odd byte count
        PcmBufferSizing.PRESET_MS.forEach { ms ->
            val size = PcmBufferSizing.computeBufferBytes(
                sampleRateHz = 48_000,
                bytesPerFrame = frame,
                minBufferBytes = minBuf,
                targetBufferMs = ms
            )
            assertEquals("Must align to 8-byte stereo float frame for $ms ms", 0, size % frame)
            assertTrue("Must respect minBufferBytes for $ms ms", size >= minBuf)
        }
    }

    @Test
    fun computeBufferBytes_scalesMonotonicallyAcrossTimedPresets() {
        val frame = PcmBufferSizing.STEREO_FLOAT_BYTES_PER_FRAME
        val minBuf = 512 * frame
        val b40 = PcmBufferSizing.computeBufferBytes(48_000, frame, minBuf, 40)
        val b80 = PcmBufferSizing.computeBufferBytes(48_000, frame, minBuf, 80)
        val b120 = PcmBufferSizing.computeBufferBytes(48_000, frame, minBuf, 120)
        val b160 = PcmBufferSizing.computeBufferBytes(48_000, frame, minBuf, 160)

        assertTrue("Expected 40 < 80 ($b40 vs $b80)", b40 < b80)
        assertTrue("Expected 80 < 120 ($b80 vs $b120)", b80 < b120)
        assertTrue("Expected 120 < 160 ($b120 vs $b160)", b120 < b160)
    }

    @Test
    fun lowLatencyMode_enabledForAutoAnd40msOnly() {
        assertTrue(PcmBufferSizing.useLowLatencyMode(0))
        assertTrue(PcmBufferSizing.useLowLatencyMode(40))
        assertFalse(PcmBufferSizing.useLowLatencyMode(80))
        assertFalse(PcmBufferSizing.useLowLatencyMode(120))
        assertFalse(PcmBufferSizing.useLowLatencyMode(160))
    }

    @Test
    fun halBufferInfo_formatsValidAndUnavailableCleanly() {
        val info = HalBufferInfo(sampleRateHz = 48_000, framesPerBuffer = 240)
        assertTrue(info.isValid)
        assertEquals(5.0f, info.bufferMs, 0.01f)
        assertEquals("48 kHz · 240 frames (5.0 ms)", info.formatLabel())

        val invalid = HalBufferInfo()
        assertFalse(invalid.isValid)
        assertEquals("Unavailable", invalid.formatLabel())
    }
}
