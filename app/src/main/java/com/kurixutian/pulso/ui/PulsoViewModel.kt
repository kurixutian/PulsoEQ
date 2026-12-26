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
import com.kurixutian.pulso.engine.math.BuiltInMbcPreset
import com.kurixutian.pulso.engine.math.GeqPresets
import com.kurixutian.pulso.engine.math.MAX_PEQ_BANDS
import com.kurixutian.pulso.engine.math.MbcConfig
import com.kurixutian.pulso.engine.math.MbcPresets
import com.kurixutian.pulso.engine.math.PeqBand
import com.kurixutian.pulso.engine.math.PulsoCurveSampler
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.math.ToneConfig
import com.kurixutian.pulso.engine.math.normalizeGeqBandCount
import com.kurixutian.pulso.engine.pcm.ReverbConfig
import com.kurixutian.pulso.engine.pcm.SpatialDspConfig
import com.kurixutian.pulso.session.HimigMediaSessionMonitor
import com.kurixutian.pulso.session.PulsoDspService
import com.kurixutian.pulso.session.PulsoRuntimeBus
import com.kurixutian.pulso.session.SystemPowerHelper
import com.kurixutian.pulso.ui.components.BackdropVisualizerTuning
import com.kurixutian.pulso.ui.components.LiquidGlassTuning
import com.kurixutian.pulso.ui.theme.AppUiFont
import com.kurixutian.pulso.ui.theme.ColorThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PulsoViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = PulsoPreferences(application)
    private val ioDelegate = ProfileImportExportDelegate(prefs)
    private val history = ConfigHistoryStack()
    private var reloadJob: Job? = null
    private var persistJob: Job? = null
    private var previewJob: Job? = null
    private var pendingPreviewConfig: PulsoDspConfig? = null
    private var lastPreviewPushAtMs: Long = 0L

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<PulsoUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            PulsoRuntimeBus.snapshot.collect { snap ->
                val cur = _uiState.value
                if (!PulsoStateSyncPolicy.shouldUpdateUiState(cur.runtime, snap)) return@collect
                val adopt = PulsoStateSyncPolicy.shouldAdoptConfig(cur.runtime, snap)
                _uiState.update { s ->
                    val nextCfg = if (adopt) snap.activeConfig else s.config
                    s.copy(
                        runtime = snap,
                        config = nextCfg,
                        abCompare = if (adopt) s.abCompare.updateActive(nextCfg) else s.abCompare,
                        displayCurve = if (adopt) sampleLeft(nextCfg, snap.currentVolumeFraction) else if (s.currentVolumeFraction != snap.currentVolumeFraction && nextCfg.isoLoudnessEnabled) sampleLeft(nextCfg, snap.currentVolumeFraction) else s.displayCurve,
                        rightDisplayCurve = if (adopt) sampleRight(nextCfg, snap.currentVolumeFraction) else if (s.currentVolumeFraction != snap.currentVolumeFraction && nextCfg.isoLoudnessEnabled) sampleRight(nextCfg, snap.currentVolumeFraction) else s.rightDisplayCurve,
                        currentVolumeFraction = snap.currentVolumeFraction,
                        activeAutoHeadroomDb = if (adopt || s.currentVolumeFraction != snap.currentVolumeFraction) PulsoCurveSampler.computeAutoHeadroomDb(nextCfg, currentVolumeFraction = snap.currentVolumeFraction) else s.activeAutoHeadroomDb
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
        val initialSnap = PulsoRuntimeBus.snapshot.value
        val vol = initialSnap.currentVolumeFraction
        return PulsoUiState(
            runtime = initialSnap.copy(activeConfig = cfg, notificationAccessGranted = HimigMediaSessionMonitor.isNotificationListenerEnabled(app)),
            config = cfg, displayCurve = sampleLeft(cfg, vol), rightDisplayCurve = sampleRight(cfg, vol),
            currentVolumeFraction = vol,
            activeAutoHeadroomDb = PulsoCurveSampler.computeAutoHeadroomDb(cfg, currentVolumeFraction = vol),
            engineMode = prefs.getEngineMode(), preferredEngineKind = prefs.getAudioEngineKind(),
            deviceProfiles = prefs.getDeviceProfiles(), appProfiles = prefs.getAppProfiles(),
            customPresets = prefs.getCustomPresets(), userExcludedPackages = prefs.getUserExcludedPackages(),
            autoSwitchDeviceProfile = prefs.isAutoSwitchDeviceProfileEnabled(), autoSwitchAppProfile = prefs.isAutoSwitchAppProfileEnabled(),
            dumpTrackingEnabled = prefs.isDumpTrackingEnabled(), visualizerEnabled = prefs.isVisualizerEnabled(),
            autoStartOnBoot = prefs.isAutoStartOnBootEnabled(), pcmBufferSizeMs = prefs.getPcmBufferSizeMs(),
            batteryUnrestricted = SystemPowerHelper.isIgnoringBatteryOptimizations(app),
            notificationsAllowed = SystemPowerHelper.areNotificationsAllowed(app), liquidGlassEnabled = prefs.isLiquidGlassEnabled(),
            glassTuning = LiquidGlassTuning(prefs.getGlassRefractionPercent(), prefs.getGlassFrostPercent(), prefs.isGlassChromaticEnabled()),
            headerStyle = prefs.getHeaderStyle(), seamlessBorders = prefs.isSeamlessBordersEnabled(),
            amoledPureBlack = prefs.isAmoledPureBlackEnabled(),
            appUiFont = prefs.getAppUiFont(), colorThemeMode = prefs.getColorThemeMode(),
            backdropViz = BackdropVisualizerTuning(prefs.isCinematicBackgroundEnabled(), prefs.getBgBlurPercent(), prefs.getBgDimPercent(), prefs.getBgGlowPercent(), prefs.getBgSpeedPercent(), prefs.getBgSensitivityPercent()),
            abCompare = AbCompareState(slotA = cfg, slotB = cfg)
        )
    }

    private fun sampleLeft(cfg: PulsoDspConfig, vol: Float = _uiState.value.currentVolumeFraction) =
        PulsoCurveSampler.sampleDisplayCurveForChannel(cfg, false, 128, currentVolumeFraction = vol)
    private fun sampleRight(cfg: PulsoDspConfig, vol: Float = _uiState.value.currentVolumeFraction) =
        if (cfg.channelSplitEnabled) PulsoCurveSampler.sampleDisplayCurveForChannel(cfg, true, 128, currentVolumeFraction = vol) else emptyList()

    fun refreshNotificationAccess() {
        val app = getApplication<Application>()
        val halBuf = com.kurixutian.pulso.engine.dsp.HalEffectProbe.probeBufferInfo(app)
        PulsoRuntimeBus.updateSnapshot { it.copy(notificationAccessGranted = HimigMediaSessionMonitor.isNotificationListenerEnabled(app), halBufferInfo = halBuf) }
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

    fun updateConfig(immediateReload: Boolean = false, transform: (PulsoDspConfig) -> PulsoDspConfig) = applyConfigInternal(transform(_uiState.value.config), immediateReload)
    fun toggleAbSlot() { val n = _uiState.value.abCompare.toggleSlot(); _uiState.update { it.copy(abCompare = n) }; applyConfigInternal(n.activeConfig, true); showMessage("Switched to Slot ${n.activeSlot.name}") }
    fun copyAbSlot() { val n = _uiState.value.abCompare.copyActiveToOther(); _uiState.update { it.copy(abCompare = n) }; showMessage("Copied Slot ${n.activeSlot.name} to ${if (n.activeSlot == AbCompareSlot.A) "B" else "A"}") }

    private fun applyConfigInternal(next: PulsoDspConfig, persistImmediately: Boolean, recordHistory: Boolean = persistImmediately) {
        previewJob?.cancel(); pendingPreviewConfig = null
        val prev = _uiState.value.config
        if (recordHistory) history.recordBeforeChange(prev, next)
        val vol = _uiState.value.currentVolumeFraction
        val headroom = if (next.autoHeadroomEnabled) PulsoCurveSampler.computeAutoHeadroomDb(next, currentVolumeFraction = vol) else 0f
        _uiState.update { it.copy(config = next, abCompare = it.abCompare.updateActive(next), displayCurve = sampleLeft(next, vol), rightDisplayCurve = sampleRight(next, vol), canUndo = history.canUndo, canRedo = history.canRedo, activeAutoHeadroomDb = headroom) }
        if (PulsoRuntimeBus.snapshot.value.isServiceRunning) PulsoRuntimeBus.pushLiveConfig(next)
        persistConfigAsync(next, delayMs = if (persistImmediately) 0L else 120L)
    }
    fun undo() { val prev = history.undo(_uiState.value.config) ?: return; applyConfigInternal(prev, persistImmediately = true, recordHistory = false); showMessage("Undone") }
    fun redo() { val next = history.redo(_uiState.value.config) ?: return; applyConfigInternal(next, persistImmediately = true, recordHistory = false); showMessage("Redone") }

    /** Throttled (~30 Hz) live DSP preview during active drags — zero `_uiState` churn or disk writes. */
    private fun pushLivePreview(next: PulsoDspConfig) {
        if (!PulsoRuntimeBus.snapshot.value.isServiceRunning) return
        pendingPreviewConfig = next
        val now = android.os.SystemClock.elapsedRealtime()
        val elapsed = now - lastPreviewPushAtMs
        if (elapsed >= PREVIEW_THROTTLE_MS) {
            lastPreviewPushAtMs = now; previewJob?.cancel(); pendingPreviewConfig = null; PulsoRuntimeBus.pushLiveConfig(next)
        } else if (previewJob?.isActive != true) {
            previewJob = viewModelScope.launch {
                delay((PREVIEW_THROTTLE_MS - elapsed).coerceAtLeast(1L))
                pendingPreviewConfig?.let { lastPreviewPushAtMs = android.os.SystemClock.elapsedRealtime(); pendingPreviewConfig = null; PulsoRuntimeBus.pushLiveConfig(it) }
            }
        }
    }

    private fun persistConfigAsync(cfg: PulsoDspConfig, delayMs: Long) {
        persistJob?.cancel()
        persistJob = viewModelScope.launch {
            if (delayMs > 0L) delay(delayMs)
            withContext(Dispatchers.IO) { prefs.saveActiveConfig(cfg) }
        }
    }

    private fun withUpdatedBand(cfg: PulsoDspConfig, index: Int, db: Float): PulsoDspConfig {
        val editRight = cfg.channelSplitEnabled && _uiState.value.editingRightChannel
        val src = if (editRight) cfg.effectiveRightBandLevels else cfg.bandLevels
        val count = if (cfg.safeBandCount == 15 || cfg.safeBandCount == 31) cfg.safeBandCount else 10
        val updated = src.toMutableList().apply { while (size < count) add(0f); if (index in 0 until count) this[index] = db.coerceIn(-12f, 12f) }
        return if (editRight) cfg.copy(rightBandLevels = updated, preset = "Custom", eqEnabled = true)
        else cfg.copy(bandLevels = updated, preset = "Custom", eqEnabled = true)
    }

    fun toggleMasterEnabled() = updateConfig(true) { it.copy(masterEnabled = !it.masterEnabled) }
    fun setEqEnabled(enabled: Boolean) = updateConfig(true) { it.copy(eqEnabled = enabled) }
    fun setPeqMode(enabled: Boolean) = updateConfig(true) { it.copy(peqMode = enabled) }
    fun setBandCount(count: Int) = updateConfig(true) { cfg ->
        val targetCount = normalizeGeqBandCount(count)
        if (targetCount == cfg.safeBandCount && !cfg.peqMode) return@updateConfig cfg
        val srcFreqs = GeqPresets.frequenciesFor(cfg.safeBandCount).toList()
        val tgtFreqs = GeqPresets.frequenciesFor(targetCount).toList()
        val resampledL = GeqPresets.resampleGeqBands(cfg.bandLevels, srcFreqs, tgtFreqs)
        val paddedL = if (targetCount == 5) List(10) { i -> resampledL.getOrElse(i) { 0f } } else resampledL
        val paddedR = cfg.rightBandLevels?.let { r ->
            val resampledR = GeqPresets.resampleGeqBands(r, srcFreqs, tgtFreqs)
            if (targetCount == 5) List(10) { i -> resampledR.getOrElse(i) { 0f } } else resampledR
        }
        cfg.copy(bandCount = targetCount, peqMode = false, bandLevels = paddedL, rightBandLevels = paddedR)
    }
    fun toggleAutoHeadroom() = updateConfig(true) { it.copy(autoHeadroomEnabled = !it.autoHeadroomEnabled) }
    fun bakeAutoHeadroomToPreamp() = updateConfig(true) { cfg ->
        val offset = PulsoCurveSampler.computeAutoHeadroomDb(cfg, currentVolumeFraction = _uiState.value.currentVolumeFraction)
        cfg.copy(autoHeadroomEnabled = false, preampDb = (cfg.preampDb + offset).coerceIn(-12f, 12f))
    }
    fun applyMbcPreset(preset: BuiltInMbcPreset) = updateConfig(true) { it.copy(mbc = MbcPresets.toMbcConfig(preset)) }
    fun setIsoLoudnessEnabled(on: Boolean) = updateConfig(true) { it.copy(isoLoudnessEnabled = on) }
    fun setIsoLoudnessRefPercent(pct: Int) = updateConfig { it.copy(isoLoudnessRefPercent = pct.coerceIn(50, 100)) }
    fun setIsoLoudnessStrengthPercent(pct: Int) = updateConfig { it.copy(isoLoudnessStrengthPercent = pct.coerceIn(0, 100)) }
    fun setChannelSplitEnabled(enabled: Boolean) {
        _uiState.update { it.copy(editingRightChannel = if (enabled) it.editingRightChannel else false) }
        updateConfig(true) { c -> c.copy(channelSplitEnabled = enabled, rightBandLevels = if (enabled) c.effectiveRightBandLevels else c.rightBandLevels, rightPeqBands = if (enabled) c.effectiveRightPeqBands else c.rightPeqBands) }
    }
    fun setEditingRightChannel(isRight: Boolean) { _uiState.update { it.copy(editingRightChannel = isRight) } }

    fun previewBandLevel(index: Int, db: Float) {
        val base = pendingPreviewConfig ?: _uiState.value.config
        pushLivePreview(withUpdatedBand(base, index, db))
    }

    fun setBandLevel(index: Int, db: Float) {
        val base = pendingPreviewConfig ?: _uiState.value.config
        applyConfigInternal(withUpdatedBand(base, index, db), persistImmediately = true)
    }

    fun applyBuiltInPreset(name: String) = updateConfig(true) {
        it.copy(eqEnabled = name != "Flat", peqMode = false, bandLevels = GeqPresets.levelsFor(name, it.safeBandCount), preset = name)
    }

    private fun withUpdatedPeqBand(cfg: PulsoDspConfig, index: Int, band: PeqBand): PulsoDspConfig {
        val editRight = cfg.channelSplitEnabled && _uiState.value.editingRightChannel
        val list = (if (editRight) cfg.effectiveRightPeqBands else cfg.peqBands).toMutableList()
        if (index !in list.indices) return cfg
        list[index] = band.clamped()
        return if (editRight) cfg.copy(rightPeqBands = list, preset = "Parametric", eqEnabled = true)
        else cfg.copy(peqBands = list, preset = "Parametric", eqEnabled = true)
    }

    fun updatePeqBand(index: Int, band: PeqBand) = updateConfig { cfg -> withUpdatedPeqBand(cfg, index, band) }

    fun previewPeqBand(index: Int, band: PeqBand) {
        val base = pendingPreviewConfig ?: _uiState.value.config
        pushLivePreview(withUpdatedPeqBand(base, index, band))
    }

    fun commitPeqBand(index: Int, band: PeqBand) {
        val base = pendingPreviewConfig ?: _uiState.value.config
        applyConfigInternal(withUpdatedPeqBand(base, index, band), persistImmediately = true)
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
    fun setEngineMode(mode: EngineMode) { prefs.setEngineMode(mode); _uiState.update { it.copy(engineMode = mode) }; PulsoRuntimeBus.updateSnapshot { it.copy(engineStatus = it.engineStatus.copy(engineMode = mode)) }; dispatchReload(true) }

    fun setAutoSwitchDeviceProfile(enabled: Boolean) { prefs.setAutoSwitchDeviceProfileEnabled(enabled); _uiState.update { it.copy(autoSwitchDeviceProfile = enabled) } }
    fun setAutoSwitchAppProfile(enabled: Boolean) { prefs.setAutoSwitchAppProfileEnabled(enabled); _uiState.update { it.copy(autoSwitchAppProfile = enabled) } }
    fun setDumpTrackingEnabled(enabled: Boolean) { prefs.setDumpTrackingEnabled(enabled); _uiState.update { it.copy(dumpTrackingEnabled = enabled) }; dispatchReload(true) }
    fun setVisualizerEnabled(enabled: Boolean) { prefs.setVisualizerEnabled(enabled); _uiState.update { it.copy(visualizerEnabled = enabled) } }
    fun setAutoStartOnBoot(enabled: Boolean) { prefs.setAutoStartOnBootEnabled(enabled); _uiState.update { it.copy(autoStartOnBoot = enabled) } }
    fun setPcmBufferSizeMs(ms: Int) { val s = com.kurixutian.pulso.engine.pcm.PcmBufferSizing.normalizeMs(ms); prefs.setPcmBufferSizeMs(s); _uiState.update { it.copy(pcmBufferSizeMs = s) }; dispatchReload(true) }
    fun setLiquidGlassEnabled(enabled: Boolean) { prefs.setLiquidGlassEnabled(enabled); _uiState.update { it.copy(liquidGlassEnabled = enabled) } }
    fun updateGlassTuning(tuning: LiquidGlassTuning) { prefs.saveGlassTuning(tuning.refractionPercent, tuning.frostPercent, tuning.chromaticAberrationEnabled); _uiState.update { it.copy(glassTuning = tuning) } }
    fun setHeaderStyle(style: HeaderStyle) { prefs.setHeaderStyle(style); _uiState.update { it.copy(headerStyle = style) } }
    fun setSeamlessBorders(enabled: Boolean) { prefs.setSeamlessBordersEnabled(enabled); _uiState.update { it.copy(seamlessBorders = enabled) } }
    fun setAmoledPureBlack(enabled: Boolean) { prefs.setAmoledPureBlackEnabled(enabled); _uiState.update { it.copy(amoledPureBlack = enabled) } }
    fun setAppUiFont(font: AppUiFont) { prefs.setAppUiFont(font); _uiState.update { it.copy(appUiFont = font) } }
    fun setColorThemeMode(mode: ColorThemeMode) { prefs.setColorThemeMode(mode); _uiState.update { it.copy(colorThemeMode = mode) } }
    fun updateBackdropViz(t: BackdropVisualizerTuning) {
        prefs.saveBackdropVisualizerTuning(t.enabled, t.blurPercent, t.dimPercent, t.glowPercent, t.speedPercent, t.sensitivityPercent)
        _uiState.update { it.copy(backdropViz = t) }
    }

    fun saveCurrentToActiveDevice() { val o = _uiState.value.runtime.activeOutput; prefs.saveDeviceProfile(o.deviceKey, EqDeviceProfile.fromDspConfig(_uiState.value.config, o.displayName)); _uiState.update { it.copy(deviceProfiles = prefs.getDeviceProfiles()) }; showMessage("Saved profile for ${o.displayName}") }
    fun saveCurrentForApp(pkg: String, label: String) { if (pkg in HIMIG_EXCLUDED_PACKAGES) return; prefs.saveAppProfile(ProfileResolutionPolicy.appGlobalKey(pkg), EqDeviceProfile.fromDspConfig(_uiState.value.config, label)); _uiState.update { it.copy(appProfiles = prefs.getAppProfiles()) }; showMessage("Assigned current EQ to $label") }
    fun deleteAppProfile(key: String) { prefs.deleteAppProfile(key); _uiState.update { it.copy(appProfiles = prefs.getAppProfiles()) } }

    fun applyProfile(profile: EqDeviceProfile) {
        val displayPreset = profile.label.ifBlank { profile.preset }
        updateConfig(true) { profile.toDspConfig(masterEnabled = it.masterEnabled).copy(preset = if (profile.preset == "Custom" || profile.preset.isBlank()) displayPreset else profile.preset) }
        showMessage("Applied $displayPreset")
    }
    fun applyAutoEqEntry(entry: AutoEqCatalogEntry) {
        updateConfig(true) { it.copy(eqEnabled = true, peqMode = true, preampDb = entry.preampDb, peqBands = entry.bands, preset = entry.name) }; showMessage("Applied ${entry.name}")
    }
    fun applyOnlineAutoEqEntry(entry: AutoEqOnlineEntry) {
        showMessage("Downloading ${entry.name}…")
        viewModelScope.launch {
            AutoEqOnlineClient.fetchParametricEqTxt(entry).onSuccess { importAutoEqTxt(it, entry.name) }.onFailure { showMessage("Download failed: ${it.message ?: "no network"}") }
        }
    }

    fun deleteDeviceProfile(key: String) { prefs.deleteDeviceProfile(key); _uiState.update { it.copy(deviceProfiles = prefs.getDeviceProfiles()) }; showMessage("Removed device profile") }
    fun saveCustomPreset(name: String) { val t = name.trim().takeIf { it.isNotEmpty() } ?: return; val l = _uiState.value.config.copy(preset = t); prefs.saveCustomPreset(t, EqDeviceProfile.fromDspConfig(l, t)); _uiState.update { it.copy(customPresets = prefs.getCustomPresets()) }; applyConfigInternal(l, true); showMessage("Saved preset \"$t\"") }
    fun deleteCustomPreset(name: String) { prefs.deleteCustomPreset(name); _uiState.update { it.copy(customPresets = prefs.getCustomPresets()) }; showMessage("Deleted preset \"$name\"") }
    fun toggleExcludedApp(pkg: String) { if (pkg in HIMIG_EXCLUDED_PACKAGES) return; val n = _uiState.value.userExcludedPackages.toMutableSet().apply { if (!add(pkg)) remove(pkg) }; prefs.setUserExcludedPackages(n); _uiState.update { it.copy(userExcludedPackages = n) }; dispatchReload(true) }

    fun importAutoEqTxt(rawText: String, fileName: String?) { val (cfg, msg) = ioDelegate.importAutoEqTxt(rawText, fileName, _uiState.value.config); if (cfg != null) applyConfigInternal(cfg, true); showMessage(msg) }
    fun importProfileJson(rawJson: String) {
        val o = ioDelegate.importProfileJson(rawJson)
        if (!o.ok) { showMessage(o.message); return }
        if (o.restoredFullV2) {
            val r = buildInitialState()
            _uiState.update { r.copy(installedApps = it.installedApps, runtime = it.runtime.copy(activeConfig = r.config), snackbarMessage = o.message) }; dispatchReload(true)
        } else { _uiState.update { it.copy(deviceProfiles = prefs.getDeviceProfiles(), customPresets = prefs.getCustomPresets()) }; showMessage(o.message) }
    }
    fun exportCurrentProfilesJson(): String = ioDelegate.exportJson()

    private fun dispatchReload(immediate: Boolean) {
        if (!PulsoRuntimeBus.snapshot.value.isServiceRunning) return
        if (persistJob?.isActive == true) { persistJob?.cancel(); val c = _uiState.value.config; viewModelScope.launch(Dispatchers.IO) { prefs.saveActiveConfig(c) } }
        reloadJob?.cancel(); reloadJob = viewModelScope.launch {
            if (!immediate) delay(45L); val app = getApplication<Application>()
            runCatching { app.startService(Intent(app, PulsoDspService::class.java).apply { action = PulsoDspService.ACTION_RELOAD_CONFIG }) }
        }
    }

    companion object { private const val PREVIEW_THROTTLE_MS = 32L }
}
