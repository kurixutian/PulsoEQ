package com.kurixutian.pulso.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.data.EqDeviceProfile
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.math.AbCompareSlot
import com.kurixutian.pulso.engine.math.AudioPipelineMode
import com.kurixutian.pulso.engine.math.GeqPresets
import com.kurixutian.pulso.engine.math.MbcConfig
import com.kurixutian.pulso.engine.math.PeqBand
import com.kurixutian.pulso.engine.math.ToneConfig
import com.kurixutian.pulso.engine.pcm.SpatialDspConfig
import com.kurixutian.pulso.ui.PulsoUiState
import com.kurixutian.pulso.ui.components.EqVerticalFader
import com.kurixutian.pulso.ui.components.FrequencyResponseGraph
import com.kurixutian.pulso.ui.components.GlassDropdownOption
import com.kurixutian.pulso.ui.components.LabeledGlassDropdown
import com.kurixutian.pulso.ui.components.LiquidGlassModal
import com.kurixutian.pulso.ui.components.PulsoIcons
import com.kurixutian.pulso.ui.components.PulsoPillButton
import com.kurixutian.pulso.ui.components.PulsoSearchBar
import com.kurixutian.pulso.ui.components.PulsoSwitch
import com.kurixutian.pulso.ui.components.liquidGlassBorder
import com.kurixutian.pulso.ui.components.liquidGlassSurface
import com.kurixutian.pulso.ui.theme.PulsoAccentGreen
import com.kurixutian.pulso.ui.theme.PulsoWarningDark
import com.kurixutian.pulso.ui.theme.TabularTelemetry

@Composable
fun EqualizerScreen(
    state: PulsoUiState,
    spectrumBins: FloatArray,
    onOpenSignalPath: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestProPcm: () -> Unit,
    onToggleAbSlot: () -> Unit,
    onCopyAbSlot: () -> Unit,
    onEqEnabledChange: (Boolean) -> Unit,
    onPeqModeChange: (Boolean) -> Unit,
    onBandCountChange: (Int) -> Unit,
    onChannelSplitChange: (Boolean) -> Unit,
    onEditingChannelChange: (Boolean) -> Unit,
    onBandLevelChange: (Int, Float) -> Unit,
    onPresetSelect: (String) -> Unit,
    onApplyProfile: (EqDeviceProfile) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onUpdatePeqBand: (Int, PeqBand) -> Unit,
    onAddPeqBand: () -> Unit,
    onRemovePeqBand: (Int) -> Unit,
    onPreampChange: (Float) -> Unit,
    onLimiterChange: (Boolean) -> Unit,
    onLimiterThresholdChange: (Float) -> Unit,
    onLimiterRatioChange: (Float) -> Unit,
    onBalanceChange: (Float) -> Unit,
    onPipelineModeChange: (AudioPipelineMode) -> Unit,
    onMbcUpdate: ((MbcConfig) -> MbcConfig) -> Unit,
    onToneUpdate: ((ToneConfig) -> ToneConfig) -> Unit,
    onSpatialUpdate: ((SpatialDspConfig) -> SpatialDspConfig) -> Unit,
    onReverbPresetSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val cfg = state.config
    val runtime = state.runtime
    val isBypassed = runtime.himigBypassActive || !cfg.masterEnabled
    val isProPcm = runtime.activeEngineKind == AudioEngineKind.PRO_PCM
    var subtab by remember { mutableIntStateOf(0) }

    val attentionText = when {
        runtime.himigBypassActive -> "Bypassed — Himig is playing"
        !runtime.isServiceRunning -> "Engine stopped — tap Settings to start"
        !runtime.notificationAccessGranted -> "Grant Notification Access for Himig Guard"
        runtime.engineStatus.lastError != null -> "Error: ${runtime.engineStatus.lastError}"
        runtime.captureWarning != null -> runtime.captureWarning
        else -> null
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (attentionText != null) {
            val isWarn = runtime.himigBypassActive || !runtime.notificationAccessGranted ||
                runtime.engineStatus.lastError != null || runtime.captureWarning != null
            val tint = if (isWarn) PulsoWarningDark else Color.White.copy(alpha = 0.72f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(tint.copy(alpha = 0.12f))
                    .clickable {
                        if (!runtime.notificationAccessGranted && runtime.isServiceRunning && !runtime.himigBypassActive) {
                            onOpenNotificationAccess()
                        } else onOpenSignalPath()
                    }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(PulsoIcons.AlertTriangle, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                Text(attentionText, style = TabularTelemetry.copy(fontSize = 11.5.sp), color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }

        FrequencyResponseGraph(
            config = cfg,
            curvePoints = state.displayCurve,
            rightCurvePoints = state.rightDisplayCurve,
            spectrumBins = spectrumBins,
            isBypassed = isBypassed
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.055f))
                .liquidGlassBorder(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            SegmentedPill("EQ & Dynamics", subtab == 0, primary, Modifier.weight(1f)) { subtab = 0 }
            SegmentedPill("Stereo", subtab == 1, primary, Modifier.weight(1f)) { subtab = 1 }
            SegmentedPill("Reverb", subtab == 2, primary, Modifier.weight(1f)) { subtab = 2 }
        }

        when (subtab) {
            0 -> {
                EqEditorCard(
                    state, isBypassed, isProPcm, primary, subtle,
                    onToggleAbSlot, onCopyAbSlot, onEqEnabledChange, onPeqModeChange,
                    onBandCountChange, onChannelSplitChange, onEditingChannelChange,
                    onBandLevelChange, onPresetSelect, onApplyProfile, onSaveCustomPreset, onDeleteCustomPreset,
                    onUpdatePeqBand, onAddPeqBand, onRemovePeqBand
                )
                DynamicsControlCard(cfg, isBypassed, isProPcm, onPreampChange, onBalanceChange, onLimiterChange, onLimiterThresholdChange, onLimiterRatioChange, onPipelineModeChange, onMbcUpdate)
                ToneShapingCard(tone = cfg.tone, isBypassed = isBypassed, onToneUpdate = onToneUpdate)
            }
            1 -> StereoStageTab(cfg, runtime, isBypassed, onBalanceChange, onSpatialUpdate, onRequestProPcm, onOpenAccessibilitySettings)
            2 -> ReverbTab(cfg.spatial.reverb, runtime, isBypassed, onReverbPresetSelect, onSpatialUpdate, onRequestProPcm)
        }
    }
}

@Composable
private fun EqEditorCard(
    state: PulsoUiState,
    isBypassed: Boolean,
    isProPcm: Boolean,
    primary: Color,
    subtle: Color,
    onToggleAbSlot: () -> Unit,
    onCopyAbSlot: () -> Unit,
    onEqEnabledChange: (Boolean) -> Unit,
    onPeqModeChange: (Boolean) -> Unit,
    onBandCountChange: (Int) -> Unit,
    onChannelSplitChange: (Boolean) -> Unit,
    onEditingChannelChange: (Boolean) -> Unit,
    onBandLevelChange: (Int, Float) -> Unit,
    onPresetSelect: (String) -> Unit,
    onApplyProfile: (EqDeviceProfile) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onUpdatePeqBand: (Int, PeqBand) -> Unit,
    onAddPeqBand: () -> Unit,
    onRemovePeqBand: (Int) -> Unit
) {
    val cfg = state.config
    val editRight = cfg.channelSplitEnabled && state.editingRightChannel
    val shownLevels = if (editRight) cfg.effectiveRightBandLevels else cfg.bandLevels
    val shownPeq = if (editRight) cfg.effectiveRightPeqBands else cfg.peqBands
    var showSaveDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth().liquidGlassSurface(shape = RoundedCornerShape(24.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Equalizer · ${if (isProPcm) "Pro PCM" else "Native DP"}", fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = Color.White)
                Text("Preset: ${cfg.preset}", style = MaterialTheme.typography.bodySmall, color = subtle)
            }
            PulsoSwitch(checked = cfg.eqEnabled && !isBypassed, onCheckedChange = onEqEnabledChange, enabled = !isBypassed)
        }

        // Real Kyant0 Liquid Glass dropdown selectors
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val modeText = if (cfg.peqMode) "Parametric EQ" else "Graphic ${cfg.safeBandCount}-Band"
            LabeledGlassDropdown(
                label = "EQ Mode",
                value = modeText,
                accent = primary,
                options = listOf(
                    GlassDropdownOption("Graphic EQ (10-Band)", !cfg.peqMode && cfg.safeBandCount == 10) { onPeqModeChange(false); onBandCountChange(10) },
                    GlassDropdownOption("Graphic EQ (5-Band)", !cfg.peqMode && cfg.safeBandCount == 5) { onPeqModeChange(false); onBandCountChange(5) },
                    GlassDropdownOption("Parametric EQ (1–16 Bands)", cfg.peqMode) { onPeqModeChange(true) }
                ),
                modifier = Modifier.weight(1.15f)
            )
            val chText = when {
                !cfg.channelSplitEnabled -> "Stereo (L+R)"
                state.editingRightChannel -> "Right Only"
                else -> "Left Only"
            }
            LabeledGlassDropdown(
                label = "Channels",
                value = chText,
                accent = if (editRight) PulsoAccentGreen else primary,
                options = listOf(
                    GlassDropdownOption("Stereo (Linked L+R)", !cfg.channelSplitEnabled) { onChannelSplitChange(false) },
                    GlassDropdownOption("Left Channel", cfg.channelSplitEnabled && !state.editingRightChannel) { onChannelSplitChange(true); onEditingChannelChange(false) },
                    GlassDropdownOption("Right Channel", cfg.channelSplitEnabled && state.editingRightChannel) { onChannelSplitChange(true); onEditingChannelChange(true) }
                ),
                modifier = Modifier.weight(1f)
            )
            val activeA = state.abCompare.activeSlot == AbCompareSlot.A
            LabeledGlassDropdown(
                label = "Compare",
                value = if (activeA) "Slot A" else "Slot B",
                accent = Color.White,
                options = listOf(
                    GlassDropdownOption(if (activeA) "Switch to Slot B" else "Switch to Slot A", false, onClick = onToggleAbSlot),
                    GlassDropdownOption(if (activeA) "Copy A → B" else "Copy B → A", false, onClick = onCopyAbSlot)
                ),
                modifier = Modifier.weight(0.85f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val presetOptions = buildList {
                state.customPresets.forEach { (name, profile) ->
                    add(
                        GlassDropdownOption(
                            label = "$name (Saved)",
                            selected = cfg.preset == name,
                            onDelete = { onDeleteCustomPreset(name) },
                            onClick = { onApplyProfile(profile) }
                        )
                    )
                }
                GeqPresets.NAMES.forEach { name ->
                    add(
                        GlassDropdownOption(
                            label = name,
                            selected = cfg.preset == name,
                            onClick = { onPresetSelect(name) }
                        )
                    )
                }
            }
            LabeledGlassDropdown(
                label = "Preset",
                value = cfg.preset,
                accent = primary,
                options = presetOptions,
                modifier = Modifier.weight(1f)
            )
            val saveShape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlassSurface(shape = saveShape, subtle = true)
                    .liquidGlassBorder(0.5.dp, Color.White.copy(alpha = 0.12f), saveShape)
                    .clip(saveShape)
                    .clickable(enabled = !isBypassed) { showSaveDialog = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = PulsoIcons.Save,
                    contentDescription = "Save custom preset",
                    tint = if (isBypassed) Color.White.copy(alpha = 0.35f) else primary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        if (!cfg.peqMode) {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(if (cfg.safeBandCount == 10) 4.dp else 10.dp)) {
                GeqPresets.labelsFor(cfg.safeBandCount).forEachIndexed { idx, freq ->
                    EqVerticalFader(freqLabel = freq, db = shownLevels.getOrElse(idx) { 0f }, compact = cfg.safeBandCount == 10, enabled = !isBypassed && cfg.eqEnabled, onDbChange = { onBandLevelChange(idx, it) }, modifier = Modifier.weight(1f))
                }
            }
        } else {
            PeqBandEditorSection(bands = shownPeq, enabled = !isBypassed && cfg.eqEnabled, onUpdateBand = onUpdatePeqBand, onAddBand = onAddPeqBand, onRemoveBand = onRemovePeqBand)
        }
    }

    if (showSaveDialog) {
        var name by remember { mutableStateOf("") }
        LiquidGlassModal(onDismissRequest = { showSaveDialog = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().liquidGlassSurface(shape = RoundedCornerShape(24.dp), modalTintAlpha = 0.65f).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Save Custom Preset", fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = Color.White)
                PulsoSearchBar(name, { name = it }, "Preset name")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    PulsoPillButton("Cancel", { showSaveDialog = false })
                    PulsoPillButton("Save", { if (name.isNotBlank()) { onSaveCustomPreset(name); showSaveDialog = false } }, filled = true)
                }
            }
        }
    }
}

@Composable
internal fun MiniChip(label: String, selected: Boolean, accent: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .background(if (selected) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.055f))
            .liquidGlassBorder(0.5.dp, if (selected) accent.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.08f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TabularTelemetry.copy(fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) accent else Color.White.copy(alpha = 0.80f),
            maxLines = 1
        )
    }
}

@Composable
internal fun SegmentedPill(label: String, selected: Boolean, primary: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) primary.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) primary else Color.White.copy(alpha = 0.60f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
