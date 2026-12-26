package com.kurixutian.pulso.data

import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.pcm.PcmBufferSizing

const val BACKUP_SCHEMA_VERSION = 2

data class PulsoBackupSettings(
    val engineMode: String = EngineMode.PER_APP.name,
    val audioEngineKind: String = AudioEngineKind.NATIVE_DP.name,
    val pcmBufferSizeMs: Int = 0,
    val autoSwitchDeviceProfile: Boolean = true,
    val autoSwitchAppProfile: Boolean = true,
    val dumpTrackingEnabled: Boolean = false,
    val visualizerEnabled: Boolean = false,
    val autoStartOnBoot: Boolean = false,
    val colorThemeMode: String = "CYBER_CYAN",
    val headerStyle: String = "PROGRESSIVE_BLUR",
    val seamlessBorders: Boolean = false,
    val amoledPureBlack: Boolean = false,
    val liquidGlassEnabled: Boolean = true,
    val glassRefractionPercent: Int = 65,
    val glassFrostPercent: Int = 35,
    val glassChromaticEnabled: Boolean = false,
    val cinematicBackground: Boolean = false,
    val bgBlurPercent: Int = 60,
    val bgDimPercent: Int = 68,
    val bgGlowPercent: Int = 35,
    val bgSpeedPercent: Int = 35,
    val bgSensitivityPercent: Int = 80,
    val fontFamily: String = "MANROPE"
)

data class PulsoBackupSnapshot(
    val schemaVersion: Int = BACKUP_SCHEMA_VERSION,
    val exportedAtEpochMs: Long = 0L,
    val appVersion: String = "1.0.0",
    val activeConfig: PulsoDspConfig = PulsoDspConfig(),
    val deviceProfiles: Map<String, EqDeviceProfile> = emptyMap(),
    val appProfiles: Map<String, EqDeviceProfile> = emptyMap(),
    val customPresets: Map<String, EqDeviceProfile> = emptyMap(),
    val userExcludedPackages: Set<String> = emptySet(),
    val settings: PulsoBackupSettings = PulsoBackupSettings()
)

sealed class DecodedBackupResult {
    data class FullV2(val snapshot: PulsoBackupSnapshot) : DecodedBackupResult()
    data class LegacyProfiles(val bundle: PulsoPresetBundle, val sourceLabel: String) : DecodedBackupResult()
}

/**
 * Pure-Kotlin versioned backup archive codec (`schemaVersion = 2`) using [SimpleJson].
 * Supports full v2 Pulso snapshots, legacy v1 Pulso profile bundles, and Himig backups.
 */
object PulsoBackupArchive {
    fun encodeFullBackup(snapshot: PulsoBackupSnapshot): String {
        val s = snapshot.settings
        val root = linkedMapOf<String, Any?>(
            "schemaVersion" to BACKUP_SCHEMA_VERSION,
            "exportedAtEpochMs" to snapshot.exportedAtEpochMs,
            "appVersion" to snapshot.appVersion,
            "activeMasterEnabled" to snapshot.activeConfig.masterEnabled,
            "activeConfig" to PulsoProfileJsonCodec.profileToMap(EqDeviceProfile.fromDspConfig(snapshot.activeConfig)),
            "deviceProfiles" to snapshot.deviceProfiles.mapValues { (_, p) -> PulsoProfileJsonCodec.profileToMap(p) },
            "appProfiles" to snapshot.appProfiles.mapValues { (_, p) -> PulsoProfileJsonCodec.profileToMap(p) },
            "customPresets" to snapshot.customPresets.mapValues { (_, p) -> PulsoProfileJsonCodec.profileToMap(p) },
            "userExcludedPackages" to (snapshot.userExcludedPackages + HIMIG_EXCLUDED_PACKAGES).sorted(),
            "settings" to linkedMapOf<String, Any?>(
                "engineMode" to s.engineMode,
                "audioEngineKind" to s.audioEngineKind,
                "pcmBufferSizeMs" to PcmBufferSizing.normalizeMs(s.pcmBufferSizeMs),
                "autoSwitchDeviceProfile" to s.autoSwitchDeviceProfile,
                "autoSwitchAppProfile" to s.autoSwitchAppProfile,
                "dumpTrackingEnabled" to s.dumpTrackingEnabled,
                "visualizerEnabled" to s.visualizerEnabled,
                "autoStartOnBoot" to s.autoStartOnBoot,
                "colorThemeMode" to s.colorThemeMode,
                "headerStyle" to s.headerStyle,
                "seamlessBorders" to s.seamlessBorders,
                "amoledPureBlack" to s.amoledPureBlack,
                "liquidGlassEnabled" to s.liquidGlassEnabled,
                "glassRefractionPercent" to s.glassRefractionPercent.coerceIn(0, 100),
                "glassFrostPercent" to s.glassFrostPercent.coerceIn(0, 100),
                "glassChromaticEnabled" to s.glassChromaticEnabled,
                "cinematicBackground" to s.cinematicBackground,
                "bgBlurPercent" to s.bgBlurPercent.coerceIn(0, 100),
                "bgDimPercent" to s.bgDimPercent.coerceIn(0, 100),
                "bgGlowPercent" to s.bgGlowPercent.coerceIn(0, 150),
                "bgSpeedPercent" to s.bgSpeedPercent.coerceIn(0, 150),
                "bgSensitivityPercent" to s.bgSensitivityPercent.coerceIn(0, 150),
                "fontFamily" to s.fontFamily
            )
        )
        return SimpleJson.stringify(root)
    }

    fun decodeBackup(rawJson: String): Result<DecodedBackupResult> {
        if (rawJson.isBlank()) {
            return Result.failure(IllegalArgumentException("Backup file is empty."))
        }
        val root = SimpleJson.parseObject(rawJson)
            ?: return Result.failure(IllegalArgumentException("Malformed or truncated JSON backup."))

        val schema = (root["schemaVersion"] as? Number)?.toInt()
        if (schema == BACKUP_SCHEMA_VERSION) {
            return Result.success(DecodedBackupResult.FullV2(decodeV2(root)))
        }

        val isHimig = root.containsKey("eq_device_profiles_v1")
        return PulsoProfileJsonCodec.decodeBundleOrHimig(rawJson).map { bundle ->
            val label = when {
                schema == PRESET_SCHEMA_VERSION -> "v1 profile bundle"
                isHimig -> "Himig backup"
                else -> "profile JSON"
            }
            DecodedBackupResult.LegacyProfiles(bundle, label)
        }
    }

    private fun decodeV2(root: Map<String, Any?>): PulsoBackupSnapshot {
        val masterOn = root["activeMasterEnabled"] as? Boolean ?: true
        val activeProfile = asMap(root["activeConfig"])?.let(PulsoProfileJsonCodec::mapToProfile) ?: EqDeviceProfile()
        val rawExclusions = (root["userExcludedPackages"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotEmpty) }
            ?.toSet()
            .orEmpty()

        return PulsoBackupSnapshot(
            schemaVersion = BACKUP_SCHEMA_VERSION,
            exportedAtEpochMs = (root["exportedAtEpochMs"] as? Number)?.toLong() ?: 0L,
            appVersion = (root["appVersion"] as? String)?.ifBlank { "1.0.0" } ?: "1.0.0",
            activeConfig = activeProfile.toDspConfig(masterEnabled = masterOn),
            deviceProfiles = decodeProfilesMap(asMap(root["deviceProfiles"])),
            appProfiles = decodeProfilesMap(asMap(root["appProfiles"])),
            customPresets = decodeProfilesMap(asMap(root["customPresets"])),
            userExcludedPackages = rawExclusions + HIMIG_EXCLUDED_PACKAGES,
            settings = decodeSettings(asMap(root["settings"]))
        )
    }

    private fun decodeProfilesMap(map: Map<String, Any?>?): Map<String, EqDeviceProfile> {
        if (map == null) return emptyMap()
        val out = linkedMapOf<String, EqDeviceProfile>()
        map.forEach { (k, v) ->
            if (k.isNotBlank()) asMap(v)?.let { out[k] = PulsoProfileJsonCodec.mapToProfile(it) }
        }
        return out
    }

    private fun decodeSettings(m: Map<String, Any?>?): PulsoBackupSettings {
        val d = PulsoBackupSettings()
        if (m == null) return d
        return PulsoBackupSettings(
            engineMode = (m["engineMode"] as? String)?.ifBlank { d.engineMode } ?: d.engineMode,
            audioEngineKind = (m["audioEngineKind"] as? String)?.ifBlank { d.audioEngineKind } ?: d.audioEngineKind,
            pcmBufferSizeMs = PcmBufferSizing.normalizeMs((m["pcmBufferSizeMs"] as? Number)?.toInt() ?: d.pcmBufferSizeMs),
            autoSwitchDeviceProfile = m["autoSwitchDeviceProfile"] as? Boolean ?: d.autoSwitchDeviceProfile,
            autoSwitchAppProfile = m["autoSwitchAppProfile"] as? Boolean ?: d.autoSwitchAppProfile,
            dumpTrackingEnabled = m["dumpTrackingEnabled"] as? Boolean ?: d.dumpTrackingEnabled,
            visualizerEnabled = m["visualizerEnabled"] as? Boolean ?: d.visualizerEnabled,
            autoStartOnBoot = m["autoStartOnBoot"] as? Boolean ?: d.autoStartOnBoot,
            colorThemeMode = (m["colorThemeMode"] as? String)?.ifBlank { d.colorThemeMode } ?: d.colorThemeMode,
            headerStyle = (m["headerStyle"] as? String)?.ifBlank { d.headerStyle } ?: d.headerStyle,
            seamlessBorders = m["seamlessBorders"] as? Boolean ?: d.seamlessBorders,
            amoledPureBlack = m["amoledPureBlack"] as? Boolean ?: d.amoledPureBlack,
            liquidGlassEnabled = m["liquidGlassEnabled"] as? Boolean ?: d.liquidGlassEnabled,
            glassRefractionPercent = ((m["glassRefractionPercent"] as? Number)?.toInt() ?: d.glassRefractionPercent).coerceIn(0, 100),
            glassFrostPercent = ((m["glassFrostPercent"] as? Number)?.toInt() ?: d.glassFrostPercent).coerceIn(0, 100),
            glassChromaticEnabled = m["glassChromaticEnabled"] as? Boolean ?: d.glassChromaticEnabled,
            cinematicBackground = m["cinematicBackground"] as? Boolean ?: d.cinematicBackground,
            bgBlurPercent = ((m["bgBlurPercent"] as? Number)?.toInt() ?: d.bgBlurPercent).coerceIn(0, 100),
            bgDimPercent = ((m["bgDimPercent"] as? Number)?.toInt() ?: d.bgDimPercent).coerceIn(0, 100),
            bgGlowPercent = ((m["bgGlowPercent"] as? Number)?.toInt() ?: d.bgGlowPercent).coerceIn(0, 150),
            bgSpeedPercent = ((m["bgSpeedPercent"] as? Number)?.toInt() ?: d.bgSpeedPercent).coerceIn(0, 150),
            bgSensitivityPercent = ((m["bgSensitivityPercent"] as? Number)?.toInt() ?: d.bgSensitivityPercent).coerceIn(0, 150),
            fontFamily = (m["fontFamily"] as? String)?.ifBlank { d.fontFamily } ?: d.fontFamily
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun asMap(value: Any?): Map<String, Any?>? = value as? Map<String, Any?>
}
