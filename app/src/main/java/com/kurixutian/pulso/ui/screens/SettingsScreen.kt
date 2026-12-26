package com.kurixutian.pulso.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.BuildConfig
import com.kurixutian.pulso.data.HeaderStyle
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.pcm.PcmBufferSizing
import com.kurixutian.pulso.engine.pcm.PcmCaptureConfigPolicy
import com.kurixutian.pulso.ui.PulsoUiState
import com.kurixutian.pulso.ui.components.BackdropVisualizerTuning
import com.kurixutian.pulso.ui.components.LiquidGlassTuning
import com.kurixutian.pulso.ui.components.LiquidGlassTuningCard
import com.kurixutian.pulso.ui.components.PulsoPillButton
import com.kurixutian.pulso.ui.components.PulsoSwitch
import com.kurixutian.pulso.ui.components.ReliabilityStatusCard
import com.kurixutian.pulso.ui.components.pulsoContentCard
import com.kurixutian.pulso.ui.theme.AppUiFont
import com.kurixutian.pulso.ui.theme.ColorThemeMode
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.PulsoWarningDark
import com.kurixutian.pulso.ui.theme.TabularTelemetry

@Composable
fun SettingsScreen(
    state: PulsoUiState,
    onToggleService: (Boolean) -> Unit,
    onSelectNativeEngine: () -> Unit,
    onRequestProPcmEngine: () -> Unit,
    onPeqResolutionChange: (Int) -> Unit,
    onPcmBufferSizeChange: (Int) -> Unit,
    onAutoSwitchDeviceChange: (Boolean) -> Unit,
    onAutoSwitchAppChange: (Boolean) -> Unit,
    onVisualizerEnabledChange: (Boolean) -> Unit,
    onAutoStartOnBootChange: (Boolean) -> Unit,
    onLiquidGlassEnabledChange: (Boolean) -> Unit,
    onGlassTuningChange: (LiquidGlassTuning) -> Unit,
    onHeaderStyleChange: (HeaderStyle) -> Unit,
    onSeamlessBordersChange: (Boolean) -> Unit,
    onAmoledPureBlackChange: (Boolean) -> Unit,
    onAppUiFontChange: (AppUiFont) -> Unit,
    onColorThemeChange: (ColorThemeMode) -> Unit,
    onBackdropVizChange: (BackdropVisualizerTuning) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val isProPcm = state.runtime.activeEngineKind == AudioEngineKind.PRO_PCM

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Core Engine & Processing
        Column(
            modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("AUDIO ENGINE", style = EditorialMicroLabel, color = primary)

            SettingSwitchRow("Run Background DSP Service", "Keeps Pulso EQ active across apps", state.runtime.isServiceRunning, subtle, onToggleService)
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

            Text("Engine Backend", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.White)
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.05f)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                SegmentedPill("Native DP", !isProPcm, primary, Modifier.weight(1f), onSelectNativeEngine)
                SegmentedPill("Pro PCM (Exp)", isProPcm, primary, Modifier.weight(1f), onRequestProPcmEngine)
            }
            Text(
                text = if (isProPcm) state.runtime.captureWarning ?: PcmCaptureConfigPolicy.EXPERIMENTAL_CAPTURE_NOTE
                else "Hardware-backed DynamicsProcessing (zero echo, low battery).",
                style = MaterialTheme.typography.bodySmall,
                color = if (isProPcm) PulsoWarningDark else subtle
            )

            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

            Text("PEQ Curve Resolution", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.White)
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.05f)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                SegmentedPill("31 Bands", state.config.safeResolutionBands == 31, primary, Modifier.weight(1f)) { onPeqResolutionChange(31) }
                SegmentedPill("64 Bands", state.config.safeResolutionBands == 64, primary, Modifier.weight(1f)) { onPeqResolutionChange(64) }
            }
        }

        // 1b. Audio Buffer (Pro PCM + live HAL telemetry)
        Column(
            modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("AUDIO BUFFER", style = EditorialMicroLabel, color = primary)
            Text("Pro PCM Buffer Size", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.White)
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.05f)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                PcmBufferSizing.PRESET_MS.forEach { ms ->
                    SegmentedPill(PcmBufferSizing.labelForMs(ms), state.pcmBufferSizeMs == ms, primary, Modifier.weight(1f)) { onPcmBufferSizeChange(ms) }
                }
            }
            Text("Higher buffers prevent crackling on heavy Reverb/PEQ; Auto uses low latency.", style = MaterialTheme.typography.bodySmall, color = subtle)
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            Text("Device HAL Buffer: ${state.runtime.halBufferInfo.formatLabel()}", style = TabularTelemetry.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = primary)
            Text("Android controls third-party app buffers in Native DP mode.", style = MaterialTheme.typography.bodySmall, color = subtle)
        }

        // 2. Automation & Visualizer
        Column(
            modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("AUTOMATION", style = EditorialMicroLabel, color = primary)

            SettingSwitchRow("Auto-Switch Device Profile", "Saves & loads EQ on BT/USB/Wired change", state.autoSwitchDeviceProfile, subtle, onAutoSwitchDeviceChange)
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            SettingSwitchRow("Auto-Switch Per-App Profile", "Applies assigned app EQ during playback", state.autoSwitchAppProfile, subtle, onAutoSwitchAppChange)
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            SettingSwitchRow("Live Spectrum Visualizer", "Opt-in FFT underlay (requires Microphone)", state.visualizerEnabled, subtle, onVisualizerEnabledChange)
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            SettingSwitchRow("Auto-Start on Boot", "Restarts DSP service after reboot", state.autoStartOnBoot, subtle, onAutoStartOnBootChange)
        }

        // 3. Appearance & Theme (quick toggles visible, sliders tucked in expandable drawer)
        LiquidGlassTuningCard(
            liquidGlassEnabled = state.liquidGlassEnabled,
            tuning = state.glassTuning,
            headerStyle = state.headerStyle,
            seamlessBorders = state.seamlessBorders,
            amoledPureBlack = state.amoledPureBlack,
            appUiFont = state.appUiFont,
            colorThemeMode = state.colorThemeMode,
            backdropViz = state.backdropViz,
            onLiquidGlassEnabledChange = onLiquidGlassEnabledChange,
            onTuningChange = onGlassTuningChange,
            onHeaderStyleChange = onHeaderStyleChange,
            onSeamlessBordersChange = onSeamlessBordersChange,
            onAmoledPureBlackChange = onAmoledPureBlackChange,
            onAppUiFontChange = onAppUiFontChange,
            onColorThemeChange = onColorThemeChange,
            onBackdropVizChange = onBackdropVizChange
        )

        // 4. Reliability & System
        ReliabilityStatusCard(state.runtime.notificationAccessGranted, state.batteryUnrestricted, state.notificationsAllowed, onOpenNotificationAccess, onOpenBatterySettings)

        Column(
            modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("SYSTEM AUDIO", style = EditorialMicroLabel, color = primary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text("Mono Downmix", fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Color.White)
                    Text("System-wide toggle in Android Accessibility", style = MaterialTheme.typography.bodySmall, color = subtle)
                }
                PulsoPillButton("Open", onOpenAccessibilitySettings)
            }
        }

        // 5. About
        Column(
            modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text("ABOUT", style = EditorialMicroLabel, color = primary)
            Text("Pulso EQ · Global DSP Engine by Himig", fontWeight = FontWeight.Medium, fontSize = 13.5.sp, color = Color.White)
            Text("v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${BuildConfig.APPLICATION_ID}", style = TabularTelemetry.copy(fontSize = 11.sp), color = subtle.copy(alpha = 0.78f))
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, subtle: Color, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Color.White)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = subtle)
        }
        PulsoSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
