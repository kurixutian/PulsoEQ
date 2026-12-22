package com.kurixutian.pulso.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kurixutian.pulso.data.AutoEqCatalogEntry
import com.kurixutian.pulso.data.AutoEqOnlineClient
import com.kurixutian.pulso.data.AutoEqOnlineEntry
import com.kurixutian.pulso.data.EngineMode
import com.kurixutian.pulso.data.EqDeviceProfile
import com.kurixutian.pulso.data.HIMIG_EXCLUDED_PACKAGES
import com.kurixutian.pulso.data.HeaderStyle
import com.kurixutian.pulso.data.ProfileResolutionPolicy
import com.kurixutian.pulso.data.PulsoPreferences
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.math.AbCompareSlot
import com.kurixutian.pulso.engine.math.AbCompareState
import com.kurixutian.pulso.engine.math.AudioPipelineMode
import com.kurixutian.pulso.engine.math.GeqPresets
import com.kurixutian.pulso.engine.math.MAX_PEQ_BANDS
import com.kurixutian.pulso.engine.math.MbcConfig
import com.kurixutian.pulso.engine.math.PeqBand
import com.kurixutian.pulso.engine.math.PulsoCurveSampler
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.math.ToneConfig
import com.kurixutian.pulso.engine.pcm.ReverbConfig
import com.kurixutian.pulso.engine.pcm.SpatialDspConfig
import com.kurixutian.pulso.session.HimigMediaSessionMonitor
import com.kurixutian.pulso.session.PulsoDspService
import com.kurixutian.pulso.session.PulsoRuntimeBus
import com.kurixutian.pulso.session.PulsoRuntimeSnapshot
import com.kurixutian.pulso.session.SystemPowerHelper
import com.kurixutian.pulso.ui.components.BackdropVisualizerTuning
import com.kurixutian.pulso.ui.components.LiquidGlassTuning
import com.kurixutian.pulso.ui.theme.AppUiFont
import com.kurixutian.pulso.ui.theme.ColorThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InstalledAppEntry(val packageName: String, val label: String)

data class PulsoUiState(
    val runtime: PulsoRuntimeSnapshot = PulsoRuntimeSnapshot(),
    val config: PulsoDspConfig = PulsoDspConfig(),
    val displayCurve: List<Pair<Float, Float>> = emptyList(),
    val rightDisplayCurve: List<Pair<Float, Float>> = emptyList(),
    val editingRightChannel: Boolean = false,
    val engineMode: EngineMode = EngineMode.PER_APP,
    val preferredEngineKind: AudioEngineKind = AudioEngineKind.NATIVE_DP,
    val deviceProfiles: Map<String, EqDeviceProfile> = emptyMap(),
    val appProfiles: Map<String, EqDeviceProfile> = emptyMap(),
    val customPresets: Map<String, EqDeviceProfile> = emptyMap(),
    val userExcludedPackages: Set<String> = emptySet(),
    val installedApps: List<InstalledAppEntry> = emptyList(),
    val autoSwitchDeviceProfile: Boolean = true,
    val autoSwitchAppProfile: Boolean = true,
    val dumpTrackingEnabled: Boolean = false,
    val visualizerEnabled: Boolean = false,
    val autoStartOnBoot: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val notificationsAllowed: Boolean = true,
    val liquidGlassEnabled: Boolean = true,
    val glassTuning: LiquidGlassTuning = LiquidGlassTuning(),
    val headerStyle: HeaderStyle = HeaderStyle.PROGRESSIVE_BLUR,
    val seamlessBorders: Boolean = true,
    val appUiFont: AppUiFont = AppUiFont.MANROPE,
    val colorThemeMode: ColorThemeMode = ColorThemeMode.CYBER_CYAN,
    val backdropViz: BackdropVisualizerTuning = BackdropVisualizerTuning(),
    val abCompare: AbCompareState = AbCompareState(),
    val snackbarMessage: String? = null
)

class PulsoViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = PulsoPreferences(application)
    private val ioDelegate = ProfileImportExportDelegate(prefs)
    private var reloadJob: Job? = null
    private var persistJob: Job? = null

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<PulsoUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            PulsoRuntimeBus.snapshot.collect { snap ->
                _uiState.update { s ->
                    val adopt = snap.isServiceRunning && snap.activeOutput.deviceKey != s.runtime.activeOutput.deviceKey
                    val nextCfg = if (adopt) snap.activeConfig else s.config
                    s.copy(
                        runtime = snap,
                        config = nextCfg,
                        abCompare = if (adopt) s.abCompare.updateActive(nextCfg) else s.abCompare,
                        displayCurve = if (adopt) sampleLeft(nextCfg) else s.displayCurve,
                        rightDisplayCurve = if (adopt) sampleRight(nextCfg) else s.rightDisplayCurve
                    )
                }
            }
        }
        viewModelScope.launch {
            val apps = InstalledAppsLoader.load(getApplication())
            _uiState.update { it.copy(installedApps = apps) }
        }
    }

    private fun buildInitialState(): PulsoUiState {
        val cfg = prefs.getActiveConfig()
        val app = getApplication<Application>()
        return PulsoUiState(
            runtime = PulsoRuntimeBus.snapshot.value.copy(
                activeConfig = cfg,
                notificationAccessGranted = HimigMediaSessionMonitor.isNotificationListenerEnabled(app)
            ),
            config = cfg,
            displayCurve = sampleLeft(cfg),
            rightDisplayCurve = sampleRight(cfg),
            engineMode = prefs.getEngineMode(),
            preferredEngineKind = prefs.getAudioEngineKind(),
            deviceProfiles = prefs.getDeviceProfiles(),
            appProfiles = prefs.getAppProfiles(),
            customPresets = prefs.getCustomPresets(),
            userExcludedPackages = prefs.getUserExcludedPackages(),
            autoSwitchDeviceProfile = prefs.isAutoSwitchDeviceProfileEnabled(),
            autoSwitchAppProfile = prefs.isAutoSwitchAppProfileEnabled(),
            dumpTrackingEnabled = prefs.isDumpTrackingEnabled(),
            visualizerEnabled = prefs.isVisualizerEnabled(),
            autoStartOnBoot = prefs.isAutoStartOnBootEnabled(),
            batteryUnrestricted = SystemPowerHelper.isIgnoringBatteryOptimizations(app),
            notificationsAllowed = SystemPowerHelper.areNotificationsAllowed(app),
            liquidGlassEnabled = prefs.isLiquidGlassEnabled(),
            glassTuning = LiquidGlassTuning(prefs.getGlassRefractionPercent(), prefs.getGlassFrostPercent(), prefs.isGlassChromaticEnabled()),
            headerStyle = prefs.getHeaderStyle(),
            seamlessBorders = prefs.isSeamlessBordersEnabled(),
            appUiFont = prefs.getAppUiFont(),
            colorThemeMode = prefs.getColorThemeMode(),
            backdropViz = BackdropVisualizerTuning(
                prefs.isCinematicBackgroundEnabled(), prefs.getBgBlurPercent(), prefs.getBgDimPercent(),
                prefs.getBgGlowPercent(), prefs.getBgSpeedPercent(), prefs.getBgSensitivityPercent()
            ),
            abCompare = AbCompareState(slotA = cfg, slotB = cfg)
        )
    }

    private fun sampleLeft(cfg: PulsoDspConfig) = PulsoCurveSampler.sampleDisplayCurveForChannel(cfg, false, 128)
    private fun sampleRight(cfg: PulsoDspConfig) = if (cfg.channelSplitEnabled) {
        PulsoCurveSampler.sampleDisplayCurveForChannel(cfg, true, 128)
    } else emptyList()

    fun refreshNotificationAccess() {
        val app = getApplication<Application>()
        PulsoRuntimeBus.setNotificationAccessGranted(HimigMediaSessionMonitor.isNotificationListenerEnabled(app))
        _uiState.update {
            it.copy(
                batteryUnrestricted = SystemPowerHelper.isIgnoringBatteryOptimizations(app),
                notificationsAllowed = SystemPowerHelper.areNotificationsAllowed(app)
            )
        }
    }

    fun clearSnackbar() { _uiState.update { it.copy(snackbarMessage = null) } }
    fun postMessage(msg: String) = showMessage(msg)
    private fun showMessage(msg: String) { _uiState.update { it.copy(snackbarMessage = msg) } }

    fun updateConfig(immediateReload: Boolean = false, transform: (PulsoDspConfig) -> PulsoDspConfig) =
        applyConfigInternal(transform(_uiState.value.config), immediateReload)

    fun toggleAbSlot() {
        val nextAb = _uiState.value.abCompare.toggleSlot()
        _uiState.update { it.copy(abCompare = nextAb) }
        applyConfigInternal(nextAb.activeConfig, true)
        showMessage("Switched to Slot ${nextAb.activeSlot.name}")
    }

    fun copyAbSlot() {
        val nextAb = _uiState.value.abCompare.copyActiveToOther()
        val other = if (nextAb.activeSlot == AbCompareSlot.A) "B" else "A"
        _uiState.update { it.copy(abCompare = nextAb) }
        showMessage("Copied Slot ${nextAb.activeSlot.name} to $other")
    }

    private fun applyConfigInternal(next: PulsoDspConfig, persistImmediately: Boolean) {
        _uiState.update {
            it.copy(
                config = next,
                abCompare = it.abCompare.updateActive(next),
                displayCurve = sampleLeft(next),
                rightDisplayCurve = sampleRight(next)
            )
        }
        PulsoRuntimeBus.updateSnapshot { it.copy(activeConfig = next) }
        if (PulsoRuntimeBus.snapshot.value.isServiceRunning) PulsoRuntimeBus.pushLiveConfig(next)
        persistJob?.cancel()
        if (persistImmediately) {
            prefs.saveActiveConfig(next)
        } else {
            persistJob = viewModelScope.launch {
                delay(120L)
                prefs.saveActiveConfig(next)
            }
        }
    }

    fun toggleMasterEnabled() = updateConfig(true) { it.copy(masterEnabled = !it.masterEnabled) }
    fun setEqEnabled(enabled: Boolean) = updateConfig(true) { it.copy(eqEnabled = enabled) }
    fun setPeqMode(enabled: Boolean) = updateConfig(true) { it.copy(peqMode = enabled) }
    fun setBandCount(count: Int) = updateConfig(true) {
        val safe = if (count == 5) 5 else 10
        it.copy(bandCount = safe, peqMode = false, bandLevels = GeqPresets.levelsFor(it.preset, safe))
    }
    fun setChannelSplitEnabled(enabled: Boolean) {
        _uiState.update { it.copy(editingRightChannel = if (enabled) it.editingRightChannel else false) }
        updateConfig(true) { cfg ->
            cfg.copy(
                channelSplitEnabled = enabled,
                rightBandLevels = if (enabled) cfg.effectiveRightBandLevels else cfg.rightBandLevels,
                rightPeqBands = if (enabled) cfg.effectiveRightPeqBands else cfg.rightPeqBands
            )
        }
    }
    fun setEditingRightChannel(isRight: Boolean) { _uiState.update { it.copy(editingRightChannel = isRight) } }

    fun setBandLevel(index: Int, db: Float) = updateConfig { cfg ->
        val editRight = cfg.channelSplitEnabled && _uiState.value.editingRightChannel
        val src = if (editRight) cfg.effectiveRightBandLevels else cfg.bandLevels
        val updated = src.toMutableList().apply { while (size < 10) add(0f); if (index in 0..9) this[index] = db.coerceIn(-12f, 12f) }
        if (editRight) cfg.copy(rightBandLevels = updated, preset = "Custom", eqEnabled = true)
        else cfg.copy(bandLevels = updated, preset = "Custom", eqEnabled = true)
    }

    fun applyBuiltInPreset(name: String) = updateConfig(true) {
        it.copy(eqEnabled = name != "Flat", peqMode = false, bandLevels = GeqPresets.levelsFor(name, it.safeBandCount), preset = name)
    }

    fun updatePeqBand(index: Int, band: PeqBand) = updateConfig { cfg ->
        val editRight = cfg.channelSplitEnabled && _uiState.value.editingRightChannel
        val list = (if (editRight) cfg.effectiveRightPeqBands else cfg.peqBands).toMutableList()
        if (index !in list.indices) return@updateConfig cfg
        list[index] = band.clamped()
        if (editRight) cfg.copy(rightPeqBands = list, preset = "Parametric", eqEnabled = true)
        else cfg.copy(peqBands = list, preset = "Parametric", eqEnabled = true)
    }

    fun addPeqBand() = updateConfig(true) { cfg ->
        val editRight = cfg.channelSplitEnabled && _uiState.value.editingRightChannel
        val list = if (editRight) cfg.effectiveRightPeqBands else cfg.peqBands
        if (list.size >= MAX_PEQ_BANDS) return@updateConfig cfg
        if (editRight) cfg.copy(rightPeqBands = list + PeqBand(), preset = "Parametric")
        else cfg.copy(peqBands = list + PeqBand(), preset = "Parametric")
    }

    fun removePeqBand(index: Int) = updateConfig(true) { cfg ->
        val editRight = cfg.channelSplitEnabled && _uiState.value.editingRightChannel
        val list = if (editRight) cfg.effectiveRightPeqBands else cfg.peqBands
        if (list.size <= 1 || index !in list.indices) return@updateConfig cfg
        val next = list.filterIndexed { i, _ -> i != index }
        if (editRight) cfg.copy(rightPeqBands = next, preset = "Parametric")
        else cfg.copy(peqBands = next, preset = "Parametric")
    }

    fun setPreampDb(db: Float) = updateConfig { it.copy(preampDb = db.coerceIn(-12f, 12f)) }
    fun setLimiterEnabled(enabled: Boolean) = updateConfig(true) { it.copy(limiterEnabled = enabled) }
    fun setLimiterThresholdDb(db: Float) = updateConfig { it.copy(limiterThresholdDb = db.coerceIn(-24f, 0f)) }
    fun setLimiterRatio(ratio: Float) = updateConfig { it.copy(limiterRatio = ratio.coerceIn(1f, 20f)) }
    fun setBalance(balance: Float) = updateConfig { it.copy(balance = balance.coerceIn(-1f, 1f)) }
    fun setPipelineMode(mode: AudioPipelineMode) = updateConfig(true) { it.copy(pipelineMode = mode) }
    fun setPeqResolutionBands(count: Int) = updateConfig(true) { it.copy(peqResolutionBands = if (count == 64) 64 else 31) }
    fun updateTone(transform: (ToneConfig) -> ToneConfig) = updateConfig { it.copy(tone = transform(it.tone).clamped()) }
    fun updateMbc(transform: (MbcConfig) -> MbcConfig) = updateConfig { it.copy(mbc = transform(it.mbc).normalized()) }
    fun updateSpatial(transform: (SpatialDspConfig) -> SpatialDspConfig) = updateConfig { it.copy(spatial = transform(it.spatial).clamped()) }
    fun applyReverbPreset(preset: String) = updateConfig(true) { it.copy(spatial = it.spatial.copy(reverb = ReverbConfig.fromPreset(preset))) }

    fun setEngineMode(mode: EngineMode) {
        prefs.setEngineMode(mode)
        _uiState.update { it.copy(engineMode = mode) }
        PulsoRuntimeBus.updateSnapshot { it.copy(engineStatus = it.engineStatus.copy(engineMode = mode)) }
        dispatchReload(true)
    }

    fun setAutoSwitchDeviceProfile(enabled: Boolean) { prefs.setAutoSwitchDeviceProfileEnabled(enabled); _uiState.update { it.copy(autoSwitchDeviceProfile = enabled) } }
    fun setAutoSwitchAppProfile(enabled: Boolean) { prefs.setAutoSwitchAppProfileEnabled(enabled); _uiState.update { it.copy(autoSwitchAppProfile = enabled) } }
    fun setDumpTrackingEnabled(enabled: Boolean) { prefs.setDumpTrackingEnabled(enabled); _uiState.update { it.copy(dumpTrackingEnabled = enabled) }; dispatchReload(true) }
    fun setVisualizerEnabled(enabled: Boolean) { prefs.setVisualizerEnabled(enabled); _uiState.update { it.copy(visualizerEnabled = enabled) } }
    fun setAutoStartOnBoot(enabled: Boolean) { prefs.setAutoStartOnBootEnabled(enabled); _uiState.update { it.copy(autoStartOnBoot = enabled) } }
    fun setLiquidGlassEnabled(enabled: Boolean) { prefs.setLiquidGlassEnabled(enabled); _uiState.update { it.copy(liquidGlassEnabled = enabled) } }
    fun updateGlassTuning(tuning: LiquidGlassTuning) { prefs.saveGlassTuning(tuning.refractionPercent, tuning.frostPercent, tuning.chromaticAberrationEnabled); _uiState.update { it.copy(glassTuning = tuning) } }
    fun setHeaderStyle(style: HeaderStyle) { prefs.setHeaderStyle(style); _uiState.update { it.copy(headerStyle = style) } }
    fun setSeamlessBorders(enabled: Boolean) { prefs.setSeamlessBordersEnabled(enabled); _uiState.update { it.copy(seamlessBorders = enabled) } }
    fun setAppUiFont(font: AppUiFont) { prefs.setAppUiFont(font); _uiState.update { it.copy(appUiFont = font) } }
    fun setColorThemeMode(mode: ColorThemeMode) { prefs.setColorThemeMode(mode); _uiState.update { it.copy(colorThemeMode = mode) } }
    fun updateBackdropViz(t: BackdropVisualizerTuning) {
        prefs.saveBackdropVisualizerTuning(t.enabled, t.blurPercent, t.dimPercent, t.glowPercent, t.speedPercent, t.sensitivityPercent)
        _uiState.update { it.copy(backdropViz = t) }
    }

    fun saveCurrentToActiveDevice() {
        val out = _uiState.value.runtime.activeOutput
        prefs.saveDeviceProfile(out.deviceKey, EqDeviceProfile.fromDspConfig(_uiState.value.config, out.displayName))
        _uiState.update { it.copy(deviceProfiles = prefs.getDeviceProfiles()) }
        showMessage("Saved profile for ${out.displayName}")
    }

    fun saveCurrentForApp(packageName: String, label: String) {
        if (packageName in HIMIG_EXCLUDED_PACKAGES) return
        val key = ProfileResolutionPolicy.appGlobalKey(packageName)
        prefs.saveAppProfile(key, EqDeviceProfile.fromDspConfig(_uiState.value.config, label))
        _uiState.update { it.copy(appProfiles = prefs.getAppProfiles()) }
        showMessage("Assigned current EQ to $label")
    }

    fun deleteAppProfile(key: String) {
        prefs.deleteAppProfile(key)
        _uiState.update { it.copy(appProfiles = prefs.getAppProfiles()) }
    }

    fun applyProfile(profile: EqDeviceProfile) {
        val displayPreset = profile.label.ifBlank { profile.preset }
        updateConfig(true) {
            profile.toDspConfig(masterEnabled = it.masterEnabled).copy(
                preset = if (profile.preset == "Custom" || profile.preset.isBlank()) displayPreset else profile.preset
            )
        }
        showMessage("Applied $displayPreset")
    }

    fun applyAutoEqEntry(entry: AutoEqCatalogEntry) {
        updateConfig(true) { it.copy(eqEnabled = true, peqMode = true, preampDb = entry.preampDb, peqBands = entry.bands, preset = entry.name) }
        showMessage("Applied ${entry.name}")
    }

    fun applyOnlineAutoEqEntry(entry: AutoEqOnlineEntry) {
        showMessage("Downloading ${entry.name}…")
        viewModelScope.launch {
            AutoEqOnlineClient.fetchParametricEqTxt(entry)
                .onSuccess { rawTxt -> importAutoEqTxt(rawTxt, entry.name) }
                .onFailure { err -> showMessage("Download failed: ${err.message ?: "no network"}") }
        }
    }

    fun deleteDeviceProfile(key: String) { prefs.deleteDeviceProfile(key); _uiState.update { it.copy(deviceProfiles = prefs.getDeviceProfiles()) }; showMessage("Removed device profile") }
    fun saveCustomPreset(name: String) {
        val trimmed = name.trim().takeIf { it.isNotEmpty() } ?: return
        val labeled = _uiState.value.config.copy(preset = trimmed)
        prefs.saveCustomPreset(trimmed, EqDeviceProfile.fromDspConfig(labeled, trimmed))
        _uiState.update { it.copy(customPresets = prefs.getCustomPresets()) }
        applyConfigInternal(labeled, true)
        showMessage("Saved preset \"$trimmed\"")
    }
    fun deleteCustomPreset(name: String) {
        prefs.deleteCustomPreset(name)
        _uiState.update { it.copy(customPresets = prefs.getCustomPresets()) }
        showMessage("Deleted preset \"$name\"")
    }
    fun toggleExcludedApp(pkg: String) {
        if (pkg in HIMIG_EXCLUDED_PACKAGES) return
        val next = _uiState.value.userExcludedPackages.toMutableSet().apply { if (!add(pkg)) remove(pkg) }
        prefs.setUserExcludedPackages(next)
        _uiState.update { it.copy(userExcludedPackages = next) }
        dispatchReload(true)
    }

    fun importAutoEqTxt(rawText: String, fileName: String?) {
        val (cfg, msg) = ioDelegate.importAutoEqTxt(rawText, fileName, _uiState.value.config)
        if (cfg != null) applyConfigInternal(cfg, true)
        showMessage(msg)
    }

    fun importProfileJson(rawJson: String) {
        val (ok, msg) = ioDelegate.importProfileJson(rawJson)
        if (ok) _uiState.update { it.copy(deviceProfiles = prefs.getDeviceProfiles(), customPresets = prefs.getCustomPresets()) }
        showMessage(msg)
    }

    fun exportCurrentProfilesJson(): String = ioDelegate.exportJson()

    private fun dispatchReload(immediate: Boolean) {
        if (!PulsoRuntimeBus.snapshot.value.isServiceRunning) return
        if (persistJob?.isActive == true) { persistJob?.cancel(); prefs.saveActiveConfig(_uiState.value.config) }
        reloadJob?.cancel()
        reloadJob = viewModelScope.launch {
            if (!immediate) delay(45L)
            val app = getApplication<Application>()
            runCatching { app.startService(Intent(app, PulsoDspService::class.java).apply { action = PulsoDspService.ACTION_RELOAD_CONFIG }) }
        }
    }
}
