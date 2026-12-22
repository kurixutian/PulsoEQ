package com.kurixutian.pulso

import com.kurixutian.pulso.data.AudioDeviceKeyHelper
import com.kurixutian.pulso.data.EqDeviceProfile
import com.kurixutian.pulso.data.PRESET_SCHEMA_VERSION
import com.kurixutian.pulso.data.PulsoPresetBundle
import com.kurixutian.pulso.data.PulsoProfileJsonCodec
import com.kurixutian.pulso.engine.math.MbcConfig
import com.kurixutian.pulso.engine.math.PeqBand
import com.kurixutian.pulso.engine.math.PeqFilterType
import com.kurixutian.pulso.engine.math.defaultMbcBands
import com.kurixutian.pulso.engine.math.parseEqualizerApoTxt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoEqAndProfileCompatTest {

    @Test
    fun parseEqualizerApoTxt_parsesPreampCommentsAndFilterTypes() {
        val sample = """
            # AutoEQ sample profile
            Preamp: -4.5 dB
            Filter 1: ON LSC Fc 105 Hz Gain 5.0 dB Q 0.71
            Filter 2: ON PK Fc 1000 Hz Gain -2.5 dB Q 2.00
            Filter 3: OFF PK Fc 3000 Hz Gain 4.0 dB Q 1.50
            Filter 4: ON HSC Fc 8000 Hz Gain -3.0 dB Q 0.70
            Filter 5: ON LPQ Fc 12000 Hz Gain 1.0 dB Q 12.50
            Filter 6: ON HP Fc 80 Hz Q 0.71
            Filter 7: ON BP Fc 1000 Hz Q 2.00
            Filter 8: ON NO Fc 3500 Hz Q 6.00
        """.trimIndent()

        val parsed = parseEqualizerApoTxt(sample).getOrThrow()
        assertEquals(-4.5f, parsed.preampDb, 0.001f)
        assertEquals(8, parsed.bands.size)

        assertEquals(PeqFilterType.LSC, parsed.bands[0].type)
        assertTrue(parsed.bands[0].enabled)
        assertEquals(105f, parsed.bands[0].frequencyHz, 0.01f)

        assertEquals(PeqFilterType.PK, parsed.bands[1].type)
        assertEquals(-2.5f, parsed.bands[1].gainDb, 0.01f)

        assertFalse(parsed.bands[2].enabled)

        assertEquals(PeqFilterType.HSC, parsed.bands[3].type)

        // LPQ -> LP (and Q > 10 preserved up to 16); HP/BP/NO parse with optional Gain
        assertEquals(PeqFilterType.LP, parsed.bands[4].type)
        assertEquals(12.5f, parsed.bands[4].q, 0.01f)
        assertEquals(PeqFilterType.HP, parsed.bands[5].type)
        assertEquals(80f, parsed.bands[5].frequencyHz, 0.01f)
        assertEquals(PeqFilterType.BP, parsed.bands[6].type)
        assertEquals(2.0f, parsed.bands[6].q, 0.01f)
        assertEquals(PeqFilterType.NO, parsed.bands[7].type)
        assertEquals(3500f, parsed.bands[7].frequencyHz, 0.01f)
    }

    @Test
    fun sanitizeAudioDeviceName_stripsVendorTokens() {
        assertEquals(
            "Sony WH-1000XM5",
            AudioDeviceKeyHelper.sanitizeAudioDeviceName("Sony WH-1000XM5 dontapplycevolume bt_a2dp")
        )
        assertEquals(
            "bt:sony wh-1000xm5",
            AudioDeviceKeyHelper.bluetoothKey("bt_a2dp: Sony WH-1000XM5 applycevolume")
        )
        assertEquals(
            "usb:fiio k7",
            AudioDeviceKeyHelper.usbKey("FiiO K7 audio_device")
        )
        assertEquals("speaker", AudioDeviceKeyHelper.buildKey("Speaker"))
        assertEquals("wired", AudioDeviceKeyHelper.buildKey("Wired"))
    }

    @Test
    fun decodeBundleOrHimig_importsRawHimigProfilesIgnoringUnsupportedFields() {
        val himigJson = """
            {
              "bt:sony wh-1000xm5": {
                "label": "Sony WH-1000XM5",
                "eqEnabled": true,
                "peqMode": true,
                "bandCount": 10,
                "preampDb": -3.5,
                "bandLevels": [1.0, 0.5, 0.0, -0.5, -1.0, 0.0, 1.5, 2.0, 1.0, 0.0],
                "peqBands": [
                  { "enabled": true, "type": "LSC", "freq": 80.0, "gain": 4.0, "q": 0.71 },
                  { "enabled": true, "type": "PK", "freq": 2500.0, "gain": -2.0, "q": 14.0 }
                ],
                "preset": "Parametric",
                "toneEnabled": true,
                "bassBoostPercent": 40,
                "bassBoostFreqHz": 110,
                "trebleBoostPercent": 20,
                "limiterEnabled": true,
                "stereoExpandPercent": 50,
                "crossfeedEnabled": true,
                "crossfeedStrengthPercent": 70,
                "reverbConfig": { "enabled": true, "preset": "Hall", "mix": 0.4 }
              }
            }
        """.trimIndent()

        val bundle = PulsoProfileJsonCodec.decodeBundleOrHimig(himigJson).getOrThrow()
        assertEquals(PRESET_SCHEMA_VERSION, bundle.schemaVersion)
        val imported = bundle.profiles["bt:sony wh-1000xm5"]!!
        assertEquals("Sony WH-1000XM5", imported.label)
        assertTrue(imported.eqEnabled)
        assertTrue(imported.peqMode)
        assertEquals(-3.5f, imported.preampDb, 0.001f)
        assertEquals(10, imported.bandCount)
        assertEquals(1.5f, imported.bandLevels[6], 0.001f)
        assertEquals(2, imported.peqBands.size)
        assertEquals(14.0f, imported.peqBands[1].q, 0.001f)
        assertTrue(imported.toneEnabled)
        assertEquals(40, imported.bassBoostPercent)
        assertEquals(110, imported.bassBoostFreqHz)
        assertEquals(20, imported.trebleBoostPercent)
        assertTrue(imported.limiterEnabled)
        assertEquals(50, imported.stereoExpandPercent)
        assertTrue(imported.crossfeedEnabled)
        assertEquals(70, imported.crossfeedStrengthPercent)
        assertTrue(imported.reverbConfig.enabled)
        assertEquals("Hall", imported.reverbConfig.preset)
        assertEquals(0.4f, imported.reverbConfig.mix, 0.001f)

        // Round-trip encoded JSON preserves spatial & reverb fields accurately
        val roundTripped = PulsoProfileJsonCodec.decodeProfile(PulsoProfileJsonCodec.encodeProfile(imported))!!
        assertEquals(50, roundTripped.stereoExpandPercent)
        assertTrue(roundTripped.crossfeedEnabled)
        assertEquals(70, roundTripped.crossfeedStrengthPercent)
        assertTrue(roundTripped.reverbConfig.enabled)
        assertEquals("Hall", roundTripped.reverbConfig.preset)
        assertEquals(0.4f, roundTripped.reverbConfig.mix, 0.001f)
    }

    @Test
    fun decodeBundleOrHimig_importsFullHimigBackupEnvelopeAndRoundTripsPulsoBundle() {
        val innerRaw = """{"wired":{"label":"IEM","eqEnabled":true,"peqMode":false,"bandCount":5,"preampDb":-1.0,"bandLevels":[2.0,1.0,0.0,1.0,2.0,0,0,0,0,0],"preset":"Custom","limiterEnabled":false}}"""
        val escapedInner = innerRaw.replace("\"", "\\\"")
        val envelope = """{"eq_device_profiles_v1":{"t":"s","v":"$escapedInner"},"unrelated_key":{"t":"b","v":true}}"""

        val imported = PulsoProfileJsonCodec.decodeBundleOrHimig(envelope).getOrThrow()
        val wired = imported.profiles["wired"]!!
        assertEquals("IEM", wired.label)
        assertEquals(5, wired.bandCount)
        assertFalse(wired.limiterEnabled)

        val bundle = PulsoPresetBundle(
            schemaVersion = PRESET_SCHEMA_VERSION,
            profiles = imported.profiles,
            customPresets = mapOf("Warm" to EqDeviceProfile(label = "Warm", preset = "Warm", toneEnabled = true, bassBoostPercent = 30))
        )
        val encoded = PulsoProfileJsonCodec.encodeBundle(bundle)
        val decoded = PulsoProfileJsonCodec.decodeBundleOrHimig(encoded).getOrThrow()
        assertEquals(PRESET_SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals("IEM", decoded.profiles["wired"]?.label)
        assertEquals(30, decoded.customPresets["Warm"]?.bassBoostPercent)
    }

    @Test
    fun mbcAndChannelSplit_roundTripAndBackwardCompatibleDefaults() {
        val customMbc = MbcConfig(
            enabled = true,
            bands = defaultMbcBands().mapIndexed { idx, b ->
                if (idx == 0) b.copy(thresholdDb = -22f, ratio = 3.5f, postGainDb = 1.5f) else b
            }
        )
        val profile = EqDeviceProfile(
            label = "Mastering",
            eqEnabled = true,
            peqMode = true,
            limiterEnabled = true,
            limiterThresholdDb = -1.2f,
            limiterRatio = 14.0f,
            mbc = customMbc,
            channelSplitEnabled = true,
            rightBandLevels = listOf(1f, 2f, 3f, 0f, -1f, -2f, 0f, 1f, 2f, 3f),
            rightPeqBands = listOf(PeqBand(true, PeqFilterType.NO, 4000f, 0f, 5.0f))
        )

        val encoded = PulsoProfileJsonCodec.encodeProfile(profile)
        val decoded = PulsoProfileJsonCodec.decodeProfile(encoded)!!

        assertTrue(decoded.mbc.enabled)
        assertEquals(4, decoded.mbc.bands.size)
        assertEquals(-22f, decoded.mbc.bands[0].thresholdDb, 0.001f)
        assertEquals(3.5f, decoded.mbc.bands[0].ratio, 0.001f)
        assertEquals(1.5f, decoded.mbc.bands[0].postGainDb, 0.001f)
        assertEquals(-1.2f, decoded.limiterThresholdDb, 0.001f)
        assertEquals(14.0f, decoded.limiterRatio, 0.001f)
        assertTrue(decoded.channelSplitEnabled)
        assertEquals(2f, decoded.rightBandLevels?.get(1) ?: 0f, 0.001f)
        assertEquals(PeqFilterType.NO, decoded.rightPeqBands?.first()?.type)

        // Legacy v1 JSON missing v2 fields decodes cleanly with safe defaults
        val legacy = PulsoProfileJsonCodec.decodeProfile("""{"label":"Old","eqEnabled":true}""")!!
        assertFalse(legacy.mbc.enabled)
        assertEquals(4, legacy.mbc.bands.size)
        assertEquals(-0.3f, legacy.limiterThresholdDb, 0.001f)
        assertEquals(10.0f, legacy.limiterRatio, 0.001f)
        assertFalse(legacy.channelSplitEnabled)
    }
}
