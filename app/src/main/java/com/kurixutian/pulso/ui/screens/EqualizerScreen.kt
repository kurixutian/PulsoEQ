package com.kurixutian.pulso.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.kurixutian.pulso.engine.math.AudioPipelineMode
import com.kurixutian.pulso.engine.math.BuiltInMbcPreset
import com.kurixutian.pulso.engine.math.EqPresetCategory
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
import com.kurixutian.pulso.ui.components.PulsoIcons
import com.kurixutian.pulso.ui.components.PulsoSwitch
import com.kurixutian.pulso.ui.components.pulsoContentCard
import com.kurixutian.pulso.ui.components.pulsoTonalControl
import com.kurixutian.pulso.ui.theme.PulsoWarningDark
import com.kurixutian.pulso.ui.theme.TabularTelemetry
import kotlinx.coroutines.flow.StateFlow

@Composable
fun EqualizerScreen(
    state: PulsoUiState,
    spectrumBinsFlow: StateFlow<FloatArray>,
    onOpenSignalPath: () -> Unit, onStartService: () -> Unit,
    onOpenNotificationAccess: () -> Unit, onOpenAccessibilitySettings: () -> Unit,
    onRequestProPcm: () -> Unit, onToggleAbSlot: () -> Unit, onCopyAbSlot: () -> Unit,
    onUndo: () -> Unit, onRedo: () -> Unit,
    onEqEnabledChange: (Boolean) -> Unit, onPeqModeChange: (Boolean) -> Unit,
    onBandCountChange: (Int) -> Unit, onChannelSplitChange: (Boolean) -> Unit,
    onEditingChannelChange: (Boolean) -> Unit,
    onBandLevelPreview: (Int, Float) -> Unit, onBandLevelCommit: (Int, Float) -> Unit,
    onPresetSelect: (String) -> Unit, onApplyProfile: (EqDeviceProfile) -> Unit,
    onSaveCustomPreset: (String) -> Unit, onDeleteCustomPreset: (String) -> Unit,
    onUpdatePeqBand: (Int, PeqBand) -> Unit, onPreviewPeqBand: (Int, PeqBand) -> Unit,
    onCommitPeqBand: (Int, PeqBand) -> Unit, onAddPeqBand: () -> Unit, onRemovePeqBand: (Int) -> Unit,
    onPreampChange: (Float) -> Unit, onToggleAutoHeadroom: () -> Unit, onBakeAutoHeadroom: () -> Unit,
    onLimiterChange: (Boolean) -> Unit, onLimiterThresholdChange: (Float) -> Unit,
    onLimiterRatioChange: (Float) -> Unit, onBalanceChange: (Float) -> Unit,
    onPipelineModeChange: (AudioPipelineMode) -> Unit,
    onMbcUpdate: ((MbcConfig) -> MbcConfig) -> Unit, onApplyMbcPreset: (BuiltInMbcPreset) -> Unit,
    onIsoLoudnessEnabledChange: (Boolean) -> Unit, onIsoLoudnessRefChange: (Int) -> Unit,
    onIsoLoudnessStrengthChange: (Int) -> Unit, onToneUpdate: ((ToneConfig) -> ToneConfig) -> Unit,
    onSpatialUpdate: ((SpatialDspConfig) -> SpatialDspConfig) -> Unit, onReverbPresetSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val cfg = state.config
    val runtime = state.runtime
    val isBypassed = runtime.himigBypassActive || !cfg.masterEnabled
    val isProPcm = runtime.activeEngineKind == AudioEngineKind.PRO_PCM
    var subtab by remember { mutableIntStateOf(0) }
    var activeBandDrags by remember { mutableIntStateOf(0) }
    var selectedPeqBandIdx by remember { mutableIntStateOf(0) }
    var isDraggingPeqNode by remember { mutableStateOf(false) }
    val slotCount = if (cfg.safeBandCount == 15 || cfg.safeBandCount == 31) cfg.safeBandCount else 10
    val draftBands = remember(slotCount) { mutableStateListOf<Float>().apply { repeat(slotCount) { add(0f) } } }
    val editRight = cfg.channelSplitEnabled && state.editingRightChannel
    val committedBands = if (editRight) cfg.effectiveRightBandLevels else cfg.bandLevels
    val committedPeqBands = if (editRight) cfg.effectiveRightPeqBands else cfg.peqBands
    var draftPeqBands by remember { mutableStateOf(committedPeqBands) }

    LaunchedEffect(committedBands, editRight, slotCount, activeBandDrags) {
        if (activeBandDrags == 0) {
            for (i in 0 until slotCount) draftBands[i] = committedBands.getOrElse(i) { 0f }
        }
    }
    LaunchedEffect(committedPeqBands, editRight, isDraggingPeqNode) {
        if (!isDraggingPeqNode) {
            draftPeqBands = committedPeqBands
            if (selectedPeqBandIdx >= committedPeqBands.size) selectedPeqBandIdx = (committedPeqBands.size - 1).coerceAtLeast(0)
        }
    }

    val liveDraftConfig = when {
        activeBandDrags > 0 && !cfg.peqMode -> {
            val snap = draftBands.toList()
            if (editRight) cfg.copy(rightBandLevels = snap, eqEnabled = true)
            else cfg.copy(bandLevels = snap, eqEnabled = true)
        }
        isDraggingPeqNode && cfg.peqMode -> {
            if (editRight) cfg.copy(rightPeqBands = draftPeqBands, eqEnabled = true)
            else cfg.copy(peqBands = draftPeqBands, eqEnabled = true)
        }
        else -> null
    }

    // Header already displays Himig Bypass status — avoid duplicating a second banner card.
    val attentionText = when {
        runtime.himigBypassActive -> null
        !runtime.isServiceRunning -> "Engine stopped — tap to start"
        !runtime.notificationAccessGranted -> "Grant Notification Access for Himig Guard"
        runtime.engineStatus.lastError != null -> "Error: ${runtime.engineStatus.lastError}"
        runtime.captureWarning != null -> runtime.captureWarning
        else -> null
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (attentionText != null) {
            val isWarn = !runtime.notificationAccessGranted || runtime.engineStatus.lastError != null || runtime.captureWarning != null
            val tint = if (isWarn) PulsoWarningDark else primary
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.12f))
                    .clickable {
                        when {
                            !runtime.isServiceRunning -> onStartService()
                            !runtime.notificationAccessGranted -> onOpenNotificationAccess()
                            else -> onOpenSignalPath()
                        }
                    }.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(PulsoIcons.AlertTriangle, null, tint = tint, modifier = Modifier.size(16.dp))
                Text(attentionText, style = TabularTelemetry.copy(fontSize = 11.5.sp), color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }

        FrequencyResponseGraph(
            cfg, state.displayCurve, isBypassed, rightCurvePoints = state.rightDisplayCurve,
            spectrumBinsFlow = spectrumBinsFlow, liveDraftConfig = liveDraftConfig,
            currentVolumeFraction = state.currentVolumeFraction,
            editingRightChannel = editRight,
            selectedPeqBandIndex = selectedPeqBandIdx,
            onSelectPeqBand = { selectedPeqBandIdx = it },
            onPeqBandPreview = { idx, band ->
                if (idx in draftPeqBands.indices) {
                    draftPeqBands = draftPeqBands.toMutableList().apply { this[idx] = band }
                }
                onPreviewPeqBand(idx, band)
            },
            onPeqBandCommit = { idx, band ->
                if (idx in draftPeqBands.indices) {
                    draftPeqBands = draftPeqBands.toMutableList().apply { this[idx] = band }
                }
                onCommitPeqBand(idx, band)
            },
            onPeqDragStateChange = { isDraggingPeqNode = it }
        )

        Row(
            modifier = Modifier.fillMaxWidth().pulsoTonalControl(RoundedCornerShape(14.dp), fillAlpha = 0.055f, borderAlpha = 0.08f).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            SegmentedPill("EQ & Dynamics", subtab == 0, primary, Modifier.weight(1f)) { subtab = 0 }
            SegmentedPill("Stereo", subtab == 1, primary, Modifier.weight(1f)) { subtab = 1 }
            SegmentedPill("Reverb", subtab == 2, primary, Modifier.weight(1f)) { subtab = 2 }
        }

        when (subtab) {
            0 -> {
                EqEditorCard(
                    state, draftBands, isBypassed, isProPcm, primary, subtle,
                    onToggleAbSlot, onCopyAbSlot, onUndo, onRedo, onEqEnabledChange, onPeqModeChange,
                    onBandCountChange, onChannelSplitChange, onEditingChannelChange,
                    onBandPreview = { idx, db -> if (idx in 0 until draftBands.size) draftBands[idx] = db; onBandLevelPreview(idx, db) },
                    onBandCommit = { idx, db -> if (idx in 0 until draftBands.size) draftBands[idx] = db; onBandLevelCommit(idx, db) },
                    onBandDragState = { dragging -> activeBandDrags = (activeBandDrags + if (dragging) 1 else -1).coerceAtLeast(0) },
                    onPresetSelect, onApplyProfile, onSaveCustomPreset, onDeleteCustomPreset,
                    selectedPeqBandIdx, { selectedPeqBandIdx = it }, onUpdatePeqBand, onAddPeqBand, onRemovePeqBand
                )
                DynamicsControlCard(cfg, state.activeAutoHeadroomDb, isBypassed, isProPcm, onPreampChange, onToggleAutoHeadroom, onBakeAutoHeadroom, onBalanceChange, onLimiterChange, onLimiterThresholdChange, onLimiterRatioChange, onPipelineModeChange, onMbcUpdate, onApplyMbcPreset)
                IsoLoudnessCard(cfg, state.currentVolumeFraction, isBypassed, onIsoLoudnessEnabledChange, onIsoLoudnessRefChange, onIsoLoudnessStrengthChange)
                ToneShapingCard(tone = cfg.tone, isBypassed = isBypassed, onToneUpdate = onToneUpdate)
            }
            1 -> StereoStageTab(cfg, runtime, isBypassed, onBalanceChange, onSpatialUpdate, onRequestProPcm, onOpenAccessibilitySettings)
            2 -> ReverbTab(cfg.spatial.reverb, runtime, isBypassed, onReverbPresetSelect, onSpatialUpdate, onRequestProPcm)
        }
    }
}

@Composable
private fun EqEditorCard(
    state: PulsoUiState, draftBands: List<Float>, isBypassed: Boolean, isProPcm: Boolean, primary: Color, subtle: Color,
    onToggleAbSlot: () -> Unit, onCopyAbSlot: () -> Unit, onUndo: () -> Unit, onRedo: () -> Unit,
    onEqEnabledChange: (Boolean) -> Unit, onPeqModeChange: (Boolean) -> Unit,
    onBandCountChange: (Int) -> Unit, onChannelSplitChange: (Boolean) -> Unit, onEditingChannelChange: (Boolean) -> Unit,
    onBandPreview: (Int, Float) -> Unit, onBandCommit: (Int, Float) -> Unit, onBandDragState: (Boolean) -> Unit,
    onPresetSelect: (String) -> Unit, onApplyProfile: (EqDeviceProfile) -> Unit,
    onSaveCustomPreset: (String) -> Unit, onDeleteCustomPreset: (String) -> Unit,
    selectedPeqBandIdx: Int, onSelectPeqBand: (Int) -> Unit,
    onUpdatePeqBand: (Int, PeqBand) -> Unit, onAddPeqBand: () -> Unit, onRemovePeqBand: (Int) -> Unit
) {
    val cfg = state.config
    val editRight = cfg.channelSplitEnabled && state.editingRightChannel
    val shownPeq = if (editRight) cfg.effectiveRightPeqBands else cfg.peqBands
    var showSaveDialog by remember { mutableStateOf(false) }
    var lockBandDrag by remember { mutableStateOf(false) }
    val bandCount = cfg.safeBandCount
    val labels = GeqPresets.labelsFor(bandCount)

    Column(modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val activeMeta = GeqPresets.find(cfg.preset)?.subtitle
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Equalizer · ${if (isProPcm) "Pro PCM" else "Native DP"}", fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = Color.White)
                Text(activeMeta ?: "Preset: ${cfg.preset}", style = MaterialTheme.typography.bodySmall, color = subtle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PulsoSwitch(checked = cfg.eqEnabled && !isBypassed, onCheckedChange = onEqEnabledChange, enabled = !isBypassed)
        }

        EqQuickControlsBar(
            cfg.peqMode, bandCount, cfg.channelSplitEnabled, state.editingRightChannel, state.abCompare.activeSlot,
            state.canUndo, state.canRedo, primary,
            onSelectGeqBands = { count -> onBandCountChange(count) },
            onSelectPeq = { onPeqModeChange(true) },
            onSelectChannel = { split, right -> onChannelSplitChange(split); if (split) onEditingChannelChange(right) },
            onToggleAbSlot = onToggleAbSlot, onCopyAbSlot = onCopyAbSlot, onUndo = onUndo, onRedo = onRedo
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val presetOptions = buildList {
                state.customPresets.entries.forEachIndexed { i, (name, profile) ->
                    add(GlassDropdownOption(name, cfg.preset == name, "Saved custom preset", if (i == 0) "Custom" else null, { onDeleteCustomPreset(name) }) { onApplyProfile(profile) })
                }
                EqPresetCategory.entries.forEach { cat ->
                    GeqPresets.byCategory(cat).forEachIndexed { i, preset ->
                        add(GlassDropdownOption(preset.name, cfg.preset == preset.name, preset.subtitle, if (i == 0) cat.label else null) { onPresetSelect(preset.name) })
                    }
                }
            }
            LabeledGlassDropdown("Preset", cfg.preset, primary, presetOptions, Modifier.weight(1f))
            val saveShape = RoundedCornerShape(12.dp)
            Box(modifier = Modifier.size(48.dp).pulsoTonalControl(saveShape, fillAlpha = 0.07f, borderAlpha = 0.10f).clickable(enabled = !isBypassed) { showSaveDialog = true }, contentAlignment = Alignment.Center) {
                Icon(PulsoIcons.Save, "Save custom preset", tint = if (isBypassed) Color.White.copy(alpha = 0.35f) else primary, modifier = Modifier.size(19.dp))
            }
        }

        if (!cfg.peqMode) {
            val hint = if (bandCount >= 15) "Swipe ↔ for $bandCount bands · Hold 150ms to drag" else "Hold 150ms to drag · Double-tap resets"
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(hint, style = TabularTelemetry.copy(fontSize = 9.5.sp), color = subtle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                MiniChip(if (lockBandDrag) "Instant" else "Scroll-Safe", lockBandDrag, primary, enabled = !isBypassed && cfg.eqEnabled) { lockBandDrag = !lockBandDrag }
            }
            if (bandCount >= 15) {
                LazyRow(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(labels.size, key = { it }) { idx ->
                        EqVerticalFader(
                            labels[idx], draftBands.getOrElse(idx) { 0f }, compact = true, enabled = !isBypassed && cfg.eqEnabled,
                            lockVerticalDrag = lockBandDrag, onDbChange = { onBandPreview(idx, it) }, onDbChangeFinished = { onBandCommit(idx, it) },
                            onDragStateChange = onBandDragState, modifier = Modifier.width(36.dp)
                        )
                    }
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(if (bandCount == 10) 4.dp else 10.dp)) {
                    labels.forEachIndexed { idx, freq ->
                        EqVerticalFader(
                            freq, draftBands.getOrElse(idx) { 0f }, compact = bandCount == 10, enabled = !isBypassed && cfg.eqEnabled,
                            lockVerticalDrag = lockBandDrag, onDbChange = { onBandPreview(idx, it) }, onDbChangeFinished = { onBandCommit(idx, it) },
                            onDragStateChange = onBandDragState, modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            PeqBandEditorSection(bands = shownPeq, enabled = !isBypassed && cfg.eqEnabled, selectedBandIndex = selectedPeqBandIdx, onSelectBand = onSelectPeqBand, onUpdateBand = onUpdatePeqBand, onAddBand = onAddPeqBand, onRemoveBand = onRemovePeqBand)
        }
    }

    if (showSaveDialog) SavePresetModal(onDismiss = { showSaveDialog = false }, onSave = onSaveCustomPreset)
}
