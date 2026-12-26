package com.kurixutian.pulso.data

import com.kurixutian.pulso.BuildConfig
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.ui.theme.AppUiFont
import com.kurixutian.pulso.ui.theme.ColorThemeMode

/**
 * Android bridge exporting and restoring full `schemaVersion = 2` backup snapshots
 * through [PulsoPreferences] without bloating the preferences class.
 */
object PulsoBackupHelper {
    fun exportSnapshotJson(prefs: PulsoPreferences): String {
        val snapshot = PulsoBackupSnapshot(
            schemaVersion = BACKUP_SCHEMA_VERSION,
            exportedAtEpochMs = System.currentTimeMillis(),
            appVersion = BuildConfig.VERSION_NAME,
            activeConfig = prefs.getActiveConfig(),
            deviceProfiles = prefs.getDeviceProfiles(),
            appProfiles = prefs.getAppProfiles(),
            customPresets = prefs.getCustomPresets(),
            userExcludedPackages = prefs.getEffectiveExcludedPackages(),
            settings = PulsoBackupSettings(
                engineMode = prefs.getEngineMode().name,
                audioEngineKind = prefs.getAudioEngineKind().name,
                pcmBufferSizeMs = prefs.getPcmBufferSizeMs(),
                autoSwitchDeviceProfile = prefs.isAutoSwitchDeviceProfileEnabled(),
                autoSwitchAppProfile = prefs.isAutoSwitchAppProfileEnabled(),
                dumpTrackingEnabled = prefs.isDumpTrackingEnabled(),
                visualizerEnabled = prefs.isVisualizerEnabled(),
                autoStartOnBoot = prefs.isAutoStartOnBootEnabled(),
                colorThemeMode = prefs.getColorThemeMode().name,
                headerStyle = prefs.getHeaderStyle().name,
                seamlessBorders = prefs.isSeamlessBordersEnabled(),
                amoledPureBlack = prefs.isAmoledPureBlackEnabled(),
                liquidGlassEnabled = prefs.isLiquidGlassEnabled(),
                glassRefractionPercent = prefs.getGlassRefractionPercent(),
                glassFrostPercent = prefs.getGlassFrostPercent(),
                glassChromaticEnabled = prefs.isGlassChromaticEnabled(),
                cinematicBackground = prefs.isCinematicBackgroundEnabled(),
                bgBlurPercent = prefs.getBgBlurPercent(),
                bgDimPercent = prefs.getBgDimPercent(),
                bgGlowPercent = prefs.getBgGlowPercent(),
                bgSpeedPercent = prefs.getBgSpeedPercent(),
                bgSensitivityPercent = prefs.getBgSensitivityPercent(),
                fontFamily = prefs.getAppUiFont().name
            )
        )
        return PulsoBackupArchive.encodeFullBackup(snapshot)
    }

    fun restoreSnapshot(prefs: PulsoPreferences, snapshot: PulsoBackupSnapshot) {
        prefs.saveActiveConfig(snapshot.activeConfig)
        snapshot.deviceProfiles.forEach { (k, p) -> prefs.saveDeviceProfile(k, p) }
        snapshot.appProfiles.forEach { (k, p) -> prefs.saveAppProfile(k, p) }
        snapshot.customPresets.forEach { (k, p) -> prefs.saveCustomPreset(k, p) }
        prefs.setUserExcludedPackages(snapshot.userExcludedPackages + HIMIG_EXCLUDED_PACKAGES)

        val s = snapshot.settings
        runCatching { EngineMode.valueOf(s.engineMode) }.getOrNull()?.let(prefs::setEngineMode)
        runCatching { AudioEngineKind.valueOf(s.audioEngineKind) }.getOrNull()?.let(prefs::setAudioEngineKind)
        prefs.setPcmBufferSizeMs(s.pcmBufferSizeMs)
        prefs.setAutoSwitchDeviceProfileEnabled(s.autoSwitchDeviceProfile)
        prefs.setAutoSwitchAppProfileEnabled(s.autoSwitchAppProfile)
        prefs.setDumpTrackingEnabled(s.dumpTrackingEnabled)
        prefs.setVisualizerEnabled(s.visualizerEnabled)
        prefs.setAutoStartOnBootEnabled(s.autoStartOnBoot)
        runCatching { ColorThemeMode.valueOf(s.colorThemeMode) }.getOrNull()?.let(prefs::setColorThemeMode)
        runCatching { HeaderStyle.valueOf(s.headerStyle) }.getOrNull()?.let(prefs::setHeaderStyle)
        prefs.setSeamlessBordersEnabled(s.seamlessBorders)
        prefs.setAmoledPureBlackEnabled(s.amoledPureBlack)
        prefs.setLiquidGlassEnabled(s.liquidGlassEnabled)
        prefs.saveGlassTuning(s.glassRefractionPercent, s.glassFrostPercent, s.glassChromaticEnabled)
        prefs.saveBackdropVisualizerTuning(
            s.cinematicBackground, s.bgBlurPercent, s.bgDimPercent, s.bgGlowPercent, s.bgSpeedPercent, s.bgSensitivityPercent
        )
        runCatching { AppUiFont.valueOf(s.fontFamily) }.getOrNull()?.let(prefs::setAppUiFont)
    }
}
