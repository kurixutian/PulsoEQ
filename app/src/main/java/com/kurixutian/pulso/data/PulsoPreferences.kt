package com.kurixutian.pulso.data

import android.content.Context
import android.content.SharedPreferences
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.ui.theme.AppUiFont
import com.kurixutian.pulso.ui.theme.ColorThemeMode

enum class HeaderStyle(val label: String) {
    PROGRESSIVE_BLUR("Default · Rounded"),
    FULL_WIDTH("Full-width Sharp"),
    FLOATING_GLASS("Floating Glass")
}

class PulsoPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        const val PREFS_NAME = "pulso_eq_prefs"

        private const val KEY_ACTIVE_PROFILE = "active_profile_v1"
        private const val KEY_MASTER_ENABLED = "master_enabled_v1"
        private const val KEY_DEVICE_PROFILES = "device_profiles_v1"
        private const val KEY_APP_PROFILES = "app_profiles_v1"
        private const val KEY_CUSTOM_PRESETS = "custom_presets_v1"
        private const val KEY_ENGINE_MODE = "engine_mode_v1"
        private const val KEY_AUDIO_ENGINE_KIND = "audio_engine_kind_v1"
        private const val KEY_USER_EXCLUDED_PACKAGES = "user_excluded_packages_v1"
        private const val KEY_AUTO_SWITCH_DEVICE = "auto_switch_device_profile_v1"
        private const val KEY_AUTO_SWITCH_APP = "auto_switch_app_profile_v1"
        private const val KEY_DUMP_TRACKING = "dump_tracking_enabled_v1"
        private const val KEY_VISUALIZER_ENABLED = "visualizer_enabled_v1"
        private const val KEY_AUTO_START_ON_BOOT = "auto_start_on_boot_v1"
        private const val KEY_LIQUID_GLASS_ENABLED = "liquid_glass_enabled_v1"
        private const val KEY_GLASS_REFRACTION = "glass_refraction_percent_v1"
        private const val KEY_GLASS_FROST = "glass_frost_percent_v1"
        private const val KEY_GLASS_CHROMATIC = "glass_chromatic_aberration_v1"
        private const val KEY_HEADER_STYLE = "header_style_v1"
        private const val KEY_SEAMLESS_BORDERS = "seamless_borders_v1"
        private const val KEY_UI_FONT = "ui_font_v1"
        private const val KEY_COLOR_THEME_MODE = "color_theme_mode_v1"
        private const val KEY_CINEMATIC_BG = "cinematic_background_v1"
        private const val KEY_BG_BLUR = "bg_viz_blur_v1"
        private const val KEY_BG_DIM = "bg_viz_dim_v1"
        private const val KEY_BG_GLOW = "bg_viz_glow_v1"
        private const val KEY_BG_SPEED = "bg_viz_speed_v1"
        private const val KEY_BG_SENS = "bg_viz_sensitivity_v1"
    }

    fun getMasterEnabled(): Boolean = prefs.getBoolean(KEY_MASTER_ENABLED, true)

    fun setMasterEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MASTER_ENABLED, enabled).apply()
    }

    fun getActiveConfig(): PulsoDspConfig {
        val raw = prefs.getString(KEY_ACTIVE_PROFILE, null)
        val profile = raw?.let(PulsoProfileJsonCodec::decodeProfile) ?: EqDeviceProfile()
        return profile.toDspConfig(masterEnabled = getMasterEnabled())
    }

    fun saveActiveConfig(config: PulsoDspConfig) {
        val encoded = PulsoProfileJsonCodec.encodeProfile(EqDeviceProfile.fromDspConfig(config))
        prefs.edit()
            .putBoolean(KEY_MASTER_ENABLED, config.masterEnabled)
            .putString(KEY_ACTIVE_PROFILE, encoded)
            .apply()
    }

    fun getDeviceProfiles(): Map<String, EqDeviceProfile> {
        val raw = prefs.getString(KEY_DEVICE_PROFILES, null) ?: return emptyMap()
        return PulsoProfileJsonCodec.decodeProfilesMap(raw)
    }

    fun saveDeviceProfile(deviceKey: String, profile: EqDeviceProfile) {
        if (deviceKey.isBlank()) return
        val updated = getDeviceProfiles().toMutableMap().apply { put(deviceKey, profile) }
        prefs.edit()
            .putString(KEY_DEVICE_PROFILES, PulsoProfileJsonCodec.encodeProfilesMap(updated))
            .apply()
    }

    fun deleteDeviceProfile(deviceKey: String) {
        if (deviceKey == AudioDeviceKeyHelper.KEY_SPEAKER) return
        val updated = getDeviceProfiles().toMutableMap()
        if (updated.remove(deviceKey) != null) {
            prefs.edit()
                .putString(KEY_DEVICE_PROFILES, PulsoProfileJsonCodec.encodeProfilesMap(updated))
                .apply()
        }
    }

    fun getAppProfiles(): Map<String, EqDeviceProfile> {
        val raw = prefs.getString(KEY_APP_PROFILES, null) ?: return emptyMap()
        return PulsoProfileJsonCodec.decodeProfilesMap(raw)
    }

    fun saveAppProfile(key: String, profile: EqDeviceProfile) {
        if (key.isBlank()) return
        val updated = getAppProfiles().toMutableMap().apply { put(key, profile) }
        prefs.edit()
            .putString(KEY_APP_PROFILES, PulsoProfileJsonCodec.encodeProfilesMap(updated))
            .apply()
    }

    fun deleteAppProfile(key: String) {
        val updated = getAppProfiles().toMutableMap()
        if (updated.remove(key) != null) {
            prefs.edit()
                .putString(KEY_APP_PROFILES, PulsoProfileJsonCodec.encodeProfilesMap(updated))
                .apply()
        }
    }

    fun getCustomPresets(): Map<String, EqDeviceProfile> {
        val raw = prefs.getString(KEY_CUSTOM_PRESETS, null) ?: return emptyMap()
        return PulsoProfileJsonCodec.decodeProfilesMap(raw)
    }

    fun saveCustomPreset(name: String, profile: EqDeviceProfile) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val updated = getCustomPresets().toMutableMap().apply {
            put(trimmed, profile.copy(preset = trimmed))
        }
        prefs.edit()
            .putString(KEY_CUSTOM_PRESETS, PulsoProfileJsonCodec.encodeProfilesMap(updated))
            .apply()
    }

    fun deleteCustomPreset(name: String) {
        val updated = getCustomPresets().toMutableMap()
        if (updated.remove(name) != null) {
            prefs.edit()
                .putString(KEY_CUSTOM_PRESETS, PulsoProfileJsonCodec.encodeProfilesMap(updated))
                .apply()
        }
    }

    fun getEngineMode(): EngineMode {
        val raw = prefs.getString(KEY_ENGINE_MODE, EngineMode.PER_APP.name)
        return raw?.let { runCatching { EngineMode.valueOf(it) }.getOrNull() } ?: EngineMode.PER_APP
    }

    fun setEngineMode(mode: EngineMode) {
        prefs.edit().putString(KEY_ENGINE_MODE, mode.name).apply()
    }

    fun getAudioEngineKind(): AudioEngineKind {
        val raw = prefs.getString(KEY_AUDIO_ENGINE_KIND, AudioEngineKind.NATIVE_DP.name)
        return raw?.let { runCatching { AudioEngineKind.valueOf(it) }.getOrNull() }
            ?: AudioEngineKind.NATIVE_DP
    }

    fun setAudioEngineKind(kind: AudioEngineKind) {
        prefs.edit().putString(KEY_AUDIO_ENGINE_KIND, kind.name).apply()
    }

    fun getUserExcludedPackages(): Set<String> =
        prefs.getStringSet(KEY_USER_EXCLUDED_PACKAGES, emptySet())
            ?.filter { it.isNotBlank() }
            ?.toSet()
            .orEmpty()

    /** Always unioned with [HIMIG_EXCLUDED_PACKAGES] so Himig can never be un-excluded. */
    fun getEffectiveExcludedPackages(): Set<String> =
        getUserExcludedPackages() + HIMIG_EXCLUDED_PACKAGES

    fun setUserExcludedPackages(packages: Set<String>) {
        val cleaned = packages.filter { it.isNotBlank() }.toSet()
        prefs.edit().putStringSet(KEY_USER_EXCLUDED_PACKAGES, cleaned).apply()
    }

    fun exportBundleJson(): String = PulsoProfileJsonCodec.encodeBundle(
        PulsoPresetBundle(
            schemaVersion = PRESET_SCHEMA_VERSION,
            profiles = getDeviceProfiles(),
            customPresets = getCustomPresets()
        )
    )

    fun isAutoSwitchDeviceProfileEnabled(): Boolean =
        prefs.getBoolean(KEY_AUTO_SWITCH_DEVICE, true)

    fun setAutoSwitchDeviceProfileEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SWITCH_DEVICE, enabled).apply()
    }

    fun isAutoSwitchAppProfileEnabled(): Boolean =
        prefs.getBoolean(KEY_AUTO_SWITCH_APP, true)

    fun setAutoSwitchAppProfileEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SWITCH_APP, enabled).apply()
    }

    fun isDumpTrackingEnabled(): Boolean =
        prefs.getBoolean(KEY_DUMP_TRACKING, false)

    fun setDumpTrackingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DUMP_TRACKING, enabled).apply()
    }

    fun isVisualizerEnabled(): Boolean =
        prefs.getBoolean(KEY_VISUALIZER_ENABLED, false)

    fun setVisualizerEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VISUALIZER_ENABLED, enabled).apply()
    }

    fun isAutoStartOnBootEnabled(): Boolean =
        prefs.getBoolean(KEY_AUTO_START_ON_BOOT, false)

    fun setAutoStartOnBootEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_START_ON_BOOT, enabled).apply()
    }

    fun isLiquidGlassEnabled(): Boolean = prefs.getBoolean(KEY_LIQUID_GLASS_ENABLED, true)

    fun setLiquidGlassEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LIQUID_GLASS_ENABLED, enabled).apply()
    }

    fun getGlassRefractionPercent(): Int = prefs.getInt(KEY_GLASS_REFRACTION, 65).coerceIn(0, 100)
    fun getGlassFrostPercent(): Int = prefs.getInt(KEY_GLASS_FROST, 35).coerceIn(0, 100)
    fun isGlassChromaticEnabled(): Boolean = prefs.getBoolean(KEY_GLASS_CHROMATIC, false)

    fun saveGlassTuning(refractionPercent: Int, frostPercent: Int, chromaticEnabled: Boolean) {
        prefs.edit()
            .putInt(KEY_GLASS_REFRACTION, refractionPercent.coerceIn(0, 100))
            .putInt(KEY_GLASS_FROST, frostPercent.coerceIn(0, 100))
            .putBoolean(KEY_GLASS_CHROMATIC, chromaticEnabled)
            .apply()
    }

    fun getHeaderStyle(): HeaderStyle {
        val raw = prefs.getString(KEY_HEADER_STYLE, HeaderStyle.PROGRESSIVE_BLUR.name)
        return raw?.let { runCatching { HeaderStyle.valueOf(it) }.getOrNull() }
            ?: HeaderStyle.PROGRESSIVE_BLUR
    }

    fun setHeaderStyle(style: HeaderStyle) {
        prefs.edit().putString(KEY_HEADER_STYLE, style.name).apply()
    }

    fun isSeamlessBordersEnabled(): Boolean = prefs.getBoolean(KEY_SEAMLESS_BORDERS, true)

    fun setSeamlessBordersEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SEAMLESS_BORDERS, enabled).apply()
    }

    fun getAppUiFont(): AppUiFont {
        val raw = prefs.getString(KEY_UI_FONT, AppUiFont.MANROPE.name)
        return raw?.let { runCatching { AppUiFont.valueOf(it) }.getOrNull() }
            ?: AppUiFont.MANROPE
    }

    fun setAppUiFont(font: AppUiFont) {
        prefs.edit().putString(KEY_UI_FONT, font.name).apply()
    }

    fun getColorThemeMode(): ColorThemeMode {
        val raw = prefs.getString(KEY_COLOR_THEME_MODE, ColorThemeMode.CYBER_CYAN.name)
        return raw?.let { runCatching { ColorThemeMode.valueOf(it) }.getOrNull() }
            ?: ColorThemeMode.CYBER_CYAN
    }

    fun setColorThemeMode(mode: ColorThemeMode) {
        prefs.edit().putString(KEY_COLOR_THEME_MODE, mode.name).apply()
    }

    fun isCinematicBackgroundEnabled(): Boolean = prefs.getBoolean(KEY_CINEMATIC_BG, true)
    fun setCinematicBackgroundEnabled(enabled: Boolean) { prefs.edit().putBoolean(KEY_CINEMATIC_BG, enabled).apply() }

    fun getBgBlurPercent(): Int = prefs.getInt(KEY_BG_BLUR, 30).coerceIn(0, 100)
    fun getBgDimPercent(): Int = prefs.getInt(KEY_BG_DIM, 20).coerceIn(0, 100)
    fun getBgGlowPercent(): Int = prefs.getInt(KEY_BG_GLOW, 80).coerceIn(0, 150)
    fun getBgSpeedPercent(): Int = prefs.getInt(KEY_BG_SPEED, 55).coerceIn(0, 150)
    fun getBgSensitivityPercent(): Int = prefs.getInt(KEY_BG_SENS, 80).coerceIn(0, 150)

    fun saveBackdropVisualizerTuning(enabled: Boolean, blur: Int, dim: Int, glow: Int, speed: Int, sensitivity: Int) {
        prefs.edit()
            .putBoolean(KEY_CINEMATIC_BG, enabled)
            .putInt(KEY_BG_BLUR, blur.coerceIn(0, 100))
            .putInt(KEY_BG_DIM, dim.coerceIn(0, 100))
            .putInt(KEY_BG_GLOW, glow.coerceIn(0, 150))
            .putInt(KEY_BG_SPEED, speed.coerceIn(0, 150))
            .putInt(KEY_BG_SENS, sensitivity.coerceIn(0, 150))
            .apply()
    }
}
