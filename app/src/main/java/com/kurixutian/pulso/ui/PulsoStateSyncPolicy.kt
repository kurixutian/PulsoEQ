package com.kurixutian.pulso.ui

import com.kurixutian.pulso.data.EngineMode
import com.kurixutian.pulso.data.EqDeviceProfile
import com.kurixutian.pulso.data.HeaderStyle
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.math.AbCompareState
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.session.PulsoRuntimeSnapshot
import com.kurixutian.pulso.ui.components.BackdropVisualizerTuning
import com.kurixutian.pulso.ui.components.LiquidGlassTuning
import com.kurixutian.pulso.ui.theme.AppUiFont
import com.kurixutian.pulso.ui.theme.ColorThemeMode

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
    val pcmBufferSizeMs: Int = 0,
    val batteryUnrestricted: Boolean = false,
    val notificationsAllowed: Boolean = true,
    val liquidGlassEnabled: Boolean = true,
    val glassTuning: LiquidGlassTuning = LiquidGlassTuning(),
    val headerStyle: HeaderStyle = HeaderStyle.PROGRESSIVE_BLUR,
    val seamlessBorders: Boolean = false,
    val amoledPureBlack: Boolean = false,
    val appUiFont: AppUiFont = AppUiFont.MANROPE,
    val colorThemeMode: ColorThemeMode = ColorThemeMode.CYBER_CYAN,
    val backdropViz: BackdropVisualizerTuning = BackdropVisualizerTuning(),
    val abCompare: AbCompareState = AbCompareState(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val currentVolumeFraction: Float = 1f,
    val activeAutoHeadroomDb: Float = 0f,
    val snackbarMessage: String? = null
)

/**
 * Pure-Kotlin snapshot filter preventing self-echoed `activeConfig` updates
 * from re-emitting [PulsoUiState] during slider drags.
 */
object PulsoStateSyncPolicy {
    fun shouldAdoptConfig(prevRuntime: PulsoRuntimeSnapshot, incoming: PulsoRuntimeSnapshot): Boolean =
        incoming.isServiceRunning && incoming.activeOutput.deviceKey != prevRuntime.activeOutput.deviceKey

    /**
     * Returns true only when an external field relevant to the UI changed
     * (ignoring `activeConfig` echoes on the same output device).
     */
    fun shouldUpdateUiState(prevRuntime: PulsoRuntimeSnapshot, incoming: PulsoRuntimeSnapshot): Boolean {
        if (shouldAdoptConfig(prevRuntime, incoming)) return true
        return prevRuntime.isServiceRunning != incoming.isServiceRunning ||
            prevRuntime.engineStatus != incoming.engineStatus ||
            prevRuntime.activeOutput != incoming.activeOutput ||
            prevRuntime.himigBypassActive != incoming.himigBypassActive ||
            prevRuntime.activeMediaPackage != incoming.activeMediaPackage ||
            prevRuntime.notificationAccessGranted != incoming.notificationAccessGranted ||
            prevRuntime.activeEngineKind != incoming.activeEngineKind ||
            prevRuntime.halCapabilities != incoming.halCapabilities ||
            prevRuntime.halBufferInfo != incoming.halBufferInfo ||
            prevRuntime.pcmBufferSizeMs != incoming.pcmBufferSizeMs ||
            prevRuntime.currentVolumeFraction != incoming.currentVolumeFraction ||
            prevRuntime.activeAutoHeadroomDb != incoming.activeAutoHeadroomDb ||
            prevRuntime.proPcmReady != incoming.proPcmReady ||
            prevRuntime.captureWarning != incoming.captureWarning ||
            prevRuntime.dumpPermissionGranted != incoming.dumpPermissionGranted ||
            prevRuntime.dumpTrackingEnabled != incoming.dumpTrackingEnabled
    }
}
