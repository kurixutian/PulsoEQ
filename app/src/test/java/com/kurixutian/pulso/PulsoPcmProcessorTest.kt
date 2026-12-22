package com.kurixutian.pulso

import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.pcm.PulsoPcmProcessor
import com.kurixutian.pulso.engine.pcm.ReverbConfig
import com.kurixutian.pulso.engine.pcm.SpatialDspConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class PulsoPcmProcessorTest {

    private fun rms(samples: FloatArray, channel: Int, startFrame: Int = 0, endFrame: Int = samples.size / 2): Double {
        var sumSq = 0.0
        var count = 0
        for (f in startFrame until endFrame) {
            val s = samples[f * 2 + channel].toDouble()
            sumSq += s * s
            count++
        }
        return if (count == 0) 0.0 else sqrt(sumSq / count)
    }

    @Test
    fun flatAndBypass_passSineWaveUnmodified() {
        val sr = 48_000
        val frames = 1024
        val input = FloatArray(frames * 2) { i ->
            val f = i / 2
            (0.5 * sin(2.0 * PI * 1000.0 * f / sr)).toFloat()
        }
        val expected = input.copyOf()

        val proc = PulsoPcmProcessor(sr)
        proc.updateConfig(PulsoDspConfig(masterEnabled = true, eqEnabled = false, limiterEnabled = true))
        proc.processStereoInterleaved(input, frames)

        for (i in input.indices) {
            assertEquals(expected[i], input[i], 1e-6f)
        }
    }

    @Test
    fun schroederReverb_producesDecayingTailAndCathedralOutlastsStudio() {
        val sr = 44_100
        val frames = 22_050 // 0.5 s

        fun renderTailEnergy(preset: String): Double {
            val buf = FloatArray(frames * 2)
            // Short 16-sample impulse burst so RMS across the decaying tail is clear.
            for (i in 0 until 16) {
                buf[i * 2] = 0.8f
                buf[i * 2 + 1] = 0.8f
            }
            val proc = PulsoPcmProcessor(sr)
            proc.updateConfig(
                PulsoDspConfig(
                    masterEnabled = true,
                    limiterEnabled = true,
                    spatial = SpatialDspConfig(reverb = ReverbConfig.fromPreset(preset))
                )
            )
            proc.processStereoInterleaved(buf, frames)
            return rms(buf, channel = 0, startFrame = 4_000, endFrame = frames)
        }

        val studioTail = renderTailEnergy("Studio")
        val cathedralTail = renderTailEnergy("Cathedral")
        assertTrue("Expected measurable Studio reverb tail, got $studioTail", studioTail > 1e-4)
        assertTrue(
            "Expected Cathedral tail ($cathedralTail) > Studio tail ($studioTail)",
            cathedralTail > studioTail * 1.5
        )
    }

    @Test
    fun bs2bCrossfeed_bleedsLowPassedDelayedLeftSignalIntoRight() {
        val sr = 48_000
        val frames = 2048
        val buf = FloatArray(frames * 2)
        for (f in 0 until frames) {
            buf[f * 2] = (0.6 * sin(2.0 * PI * 200.0 * f / sr)).toFloat()
            buf[f * 2 + 1] = 0f
        }

        val proc = PulsoPcmProcessor(sr)
        proc.updateConfig(
            PulsoDspConfig(
                masterEnabled = true,
                spatial = SpatialDspConfig(crossfeedEnabled = true, crossfeedStrengthPercent = 100)
            )
        )
        proc.processStereoInterleaved(buf, frames)

        val rightRms = rms(buf, channel = 1, startFrame = 256, endFrame = frames)
        assertTrue("Expected crossfeed bleed into Right channel, got $rightRms", rightRms > 0.05)
    }

    @Test
    fun midSideStereoExpand_widensStereoDifferenceWhilePreservingMonoCenter() {
        val sr = 48_000
        val frames = 1024
        val bufStereo = FloatArray(frames * 2)
        val bufMono = FloatArray(frames * 2)
        for (f in 0 until frames) {
            val l = (0.5 * sin(2.0 * PI * 440.0 * f / sr)).toFloat()
            val r = (-0.5 * sin(2.0 * PI * 440.0 * f / sr)).toFloat()
            bufStereo[f * 2] = l
            bufStereo[f * 2 + 1] = r
            bufMono[f * 2] = l
            bufMono[f * 2 + 1] = l
        }
        val origDiffRms = rms(FloatArray(frames * 2) { i ->
            if (i % 2 == 0) bufStereo[i] - bufStereo[i + 1] else 0f
        }, channel = 0)

        val proc = PulsoPcmProcessor(sr)
        proc.updateConfig(
            PulsoDspConfig(
                masterEnabled = true,
                spatial = SpatialDspConfig(stereoExpandPercent = 100)
            )
        )
        proc.processStereoInterleaved(bufStereo, frames)
        proc.reset()
        proc.processStereoInterleaved(bufMono, frames)

        val expandedDiffRms = rms(FloatArray(frames * 2) { i ->
            if (i % 2 == 0) bufStereo[i] - bufStereo[i + 1] else 0f
        }, channel = 0)
        assertTrue("Expected widened L-R difference ($expandedDiffRms > $origDiffRms)", expandedDiffRms > origDiffRms * 1.4)

        // Pure mono center stays strictly L == R
        for (f in 0 until frames) {
            assertEquals(bufMono[f * 2], bufMono[f * 2 + 1], 1e-6f)
        }
    }

    @Test
    fun trueMonoDownmix_producesIdenticalLeftAndRightFromAsymmetricInput() {
        val sr = 48_000
        val frames = 256
        val buf = FloatArray(frames * 2) { i ->
            if (i % 2 == 0) 0.8f else -0.2f
        }
        val proc = PulsoPcmProcessor(sr)
        proc.updateConfig(
            PulsoDspConfig(
                masterEnabled = true,
                spatial = SpatialDspConfig(monoDownmix = true)
            )
        )
        proc.processStereoInterleaved(buf, frames)

        for (f in 0 until frames) {
            assertEquals(0.3f, buf[f * 2], 1e-5f)
            assertEquals(buf[f * 2], buf[f * 2 + 1], 1e-6f)
        }
    }

    @Test
    fun softLimiter_capsExtremeOverdriveAtOrBelowCeiling() {
        val sr = 48_000
        val frames = 512
        // +18 dB overdrive (~7.94x amplitude)
        val buf = FloatArray(frames * 2) { i -> if (i % 4 < 2) 8.0f else -8.0f }
        val proc = PulsoPcmProcessor(sr)
        proc.updateConfig(PulsoDspConfig(masterEnabled = true, limiterEnabled = true))
        proc.processStereoInterleaved(buf, frames)

        for (sample in buf) {
            assertTrue("Expected |sample| <= 0.985, got $sample", abs(sample) <= 0.9851f)
        }
    }
}
