package com.kurixutian.pulso

import com.kurixutian.pulso.data.BACKUP_SCHEMA_VERSION
import com.kurixutian.pulso.data.DecodedBackupResult
import com.kurixutian.pulso.data.EqDeviceProfile
import com.kurixutian.pulso.data.HIMIG_EXCLUDED_PACKAGES
import com.kurixutian.pulso.data.PulsoBackupArchive
import com.kurixutian.pulso.data.PulsoBackupSettings
import com.kurixutian.pulso.data.PulsoBackupSnapshot
import com.kurixutian.pulso.data.PulsoPresetBundle
import com.kurixutian.pulso.data.PulsoProfileJsonCodec
import com.kurixutian.pulso.engine.math.MbcConfig
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.pcm.ReverbConfig
import com.kurixutian.pulso.engine.pcm.SpatialDspConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PulsoBackupArchiveTest {
    @Test
    fun v2RoundTrip_preservesAllConfigsProfilesExclusionsAndSettings() {
        val active = PulsoDspConfig(
            masterEnabled = false,
            eqEnabled = true,
            bandCount = 15,
            bandLevels = List(15) { i -> (i - 7) * 0.5f },
            preampDb = -3.5f,
            preset = "Studio 15B",
            autoHeadroomEnabled = false,
            isoLoudnessEnabled = true,
            isoLoudnessRefPercent = 75,
            isoLoudnessStrengthPercent = 80,
            mbc = MbcConfig(enabled = true),
            spatial = SpatialDspConfig(
                stereoExpandPercent = 45,
                crossfeedEnabled = true,
                crossfeedStrengthPercent = 65,
                reverb = ReverbConfig.fromPreset("Hall")
            )
        )
        val snapshot = PulsoBackupSnapshot(
            schemaVersion = BACKUP_SCHEMA_VERSION,
            exportedAtEpochMs = 1_766_700_000_000L,
            appVersion = "1.0.0",
            activeConfig = active,
            deviceProfiles = mapOf("bt:xm5" to EqDeviceProfile.fromDspConfig(active, "Sony XM5")),
            appProfiles = mapOf("app:com.spotify.music" to EqDeviceProfile(label = "Spotify", preset = "Warm & Punchy")),
            customPresets = mapOf("Night Mix" to EqDeviceProfile(label = "Night Mix", preset = "Night Mix", preampDb = -2.0f)),
            userExcludedPackages = setOf("com.example.game"),
            settings = PulsoBackupSettings(
                engineMode = "GLOBAL",
                audioEngineKind = "PRO_PCM",
                pcmBufferSizeMs = 120,
                autoSwitchDeviceProfile = false,
                autoSwitchAppProfile = true,
                dumpTrackingEnabled = true,
                visualizerEnabled = true,
                autoStartOnBoot = true,
                colorThemeMode = "AMBER_GLOW",
                headerStyle = "FULL_WIDTH",
                seamlessBorders = true,
                amoledPureBlack = true,
                liquidGlassEnabled = false,
                glassRefractionPercent = 40,
                glassFrostPercent = 85,
                glassChromaticEnabled = true,
                cinematicBackground = true,
                bgBlurPercent = 50,
                bgDimPercent = 72,
                bgGlowPercent = 40,
                bgSpeedPercent = 25,
                bgSensitivityPercent = 90,
                fontFamily = "SYSTEM"
            )
        )

        val encoded = PulsoBackupArchive.encodeFullBackup(snapshot)
        val decoded = PulsoBackupArchive.decodeBackup(encoded).getOrThrow()
        assertTrue(decoded is DecodedBackupResult.FullV2)
        val out = (decoded as DecodedBackupResult.FullV2).snapshot

        assertEquals(BACKUP_SCHEMA_VERSION, out.schemaVersion)
        assertEquals(1_766_700_000_000L, out.exportedAtEpochMs)
        assertEquals(false, out.activeConfig.masterEnabled)
        assertEquals(15, out.activeConfig.bandCount)
        assertEquals(15, out.activeConfig.bandLevels.size)
        assertEquals(-3.5f, out.activeConfig.preampDb, 1e-4f)
        assertEquals(false, out.activeConfig.autoHeadroomEnabled)
        assertEquals(true, out.activeConfig.isoLoudnessEnabled)
        assertEquals(75, out.activeConfig.isoLoudnessRefPercent)
        assertEquals(80, out.activeConfig.isoLoudnessStrengthPercent)
        assertTrue(out.activeConfig.mbc.enabled)
        assertTrue(out.activeConfig.spatial.crossfeedEnabled)
        assertEquals(45, out.activeConfig.spatial.stereoExpandPercent)
        assertEquals("Hall", out.activeConfig.spatial.reverb.preset)
        assertEquals(1, out.deviceProfiles.size)
        assertEquals(1, out.appProfiles.size)
        assertEquals(1, out.customPresets.size)
        assertTrue(out.userExcludedPackages.contains("com.example.game"))
        assertTrue(out.userExcludedPackages.containsAll(HIMIG_EXCLUDED_PACKAGES))
        assertEquals("GLOBAL", out.settings.engineMode)
        assertEquals("PRO_PCM", out.settings.audioEngineKind)
        assertEquals(120, out.settings.pcmBufferSizeMs)
        assertEquals("AMBER_GLOW", out.settings.colorThemeMode)
        assertEquals("FULL_WIDTH", out.settings.headerStyle)
        assertTrue(out.settings.amoledPureBlack)
        assertTrue(out.settings.seamlessBorders)
        assertEquals("SYSTEM", out.settings.fontFamily)
    }

    @Test
    fun decodeBackup_supportsLegacyV1AndHimigEnvelopes() {
        val v1Json = PulsoProfileJsonCodec.encodeBundle(
            PulsoPresetBundle(
                schemaVersion = 1,
                profiles = mapOf("speaker" to EqDeviceProfile(label = "Speaker", preset = "Vocal Forward")),
                customPresets = mapOf("MyEQ" to EqDeviceProfile(label = "MyEQ", preset = "MyEQ"))
            )
        )
        val v1Decoded = PulsoBackupArchive.decodeBackup(v1Json).getOrThrow()
        assertTrue(v1Decoded is DecodedBackupResult.LegacyProfiles)
        val v1Legacy = v1Decoded as DecodedBackupResult.LegacyProfiles
        assertEquals(1, v1Legacy.bundle.profiles.size)
        assertEquals(1, v1Legacy.bundle.customPresets.size)

        val himigInner = PulsoProfileJsonCodec.encodeProfilesMap(
            mapOf("bt:buds" to EqDeviceProfile(label = "Buds", preset = "Bass Boost", stereoExpandPercent = 30))
        ).replace("\\", "\\\\").replace("\"", "\\\"")
        val himigJson = """{"eq_device_profiles_v1":{"t":"s","v":"$himigInner"}}"""
        val himigDecoded = PulsoBackupArchive.decodeBackup(himigJson).getOrThrow()
        assertTrue(himigDecoded is DecodedBackupResult.LegacyProfiles)
        val himigLegacy = himigDecoded as DecodedBackupResult.LegacyProfiles
        assertEquals(30, himigLegacy.bundle.profiles["bt:buds"]?.stereoExpandPercent)
    }

    @Test
    fun decodeBackup_rejectsMalformedOrEmptyJsonCleanly() {
        assertTrue(PulsoBackupArchive.decodeBackup("").isFailure)
        assertTrue(PulsoBackupArchive.decodeBackup("{broken json").isFailure)
        assertTrue(PulsoBackupArchive.decodeBackup("""{"schemaVersion":2,"activeConfig":""" ).isFailure)
    }
}
