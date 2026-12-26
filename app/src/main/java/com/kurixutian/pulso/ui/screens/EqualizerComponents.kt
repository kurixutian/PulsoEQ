package com.kurixutian.pulso.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.engine.math.AbCompareSlot
import com.kurixutian.pulso.engine.math.GeqPresets
import com.kurixutian.pulso.ui.components.GlassDropdownOption
import com.kurixutian.pulso.ui.components.GlassDropdownRequest
import com.kurixutian.pulso.ui.components.LiquidGlassModal
import com.kurixutian.pulso.ui.components.LocalGlassDropdownController
import com.kurixutian.pulso.ui.components.PulsoIcons
import com.kurixutian.pulso.ui.components.PulsoPillButton
import com.kurixutian.pulso.ui.components.PulsoSearchBar
import com.kurixutian.pulso.ui.components.liquidGlassBorder
import com.kurixutian.pulso.ui.components.liquidGlassOverlaySurface
import com.kurixutian.pulso.ui.components.pulsoTonalControl
import com.kurixutian.pulso.ui.theme.PulsoAccentGreen
import com.kurixutian.pulso.ui.theme.TabularTelemetry

/** Compact EQ mode (5/10/15/31B + PEQ), L/R split, 1-tap A/B (long-press copies) & Undo/Redo. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EqQuickControlsBar(
    peqMode: Boolean,
    bandCount: Int,
    channelSplitEnabled: Boolean,
    editingRightChannel: Boolean,
    activeAbSlot: AbCompareSlot,
    canUndo: Boolean,
    canRedo: Boolean,
    primary: Color,
    onSelectGeqBands: (Int) -> Unit,
    onSelectPeq: () -> Unit,
    onSelectChannel: (split: Boolean, right: Boolean) -> Unit,
    onToggleAbSlot: () -> Unit,
    onCopyAbSlot: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val showDropdown = LocalGlassDropdownController.current
    var modeAnchor by remember { mutableStateOf(Rect.Zero) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val modeLabel = if (peqMode) "PEQ" else "${bandCount}B"
        val modeOptions = buildList {
            GeqPresets.SUPPORTED_BAND_COUNTS.forEach { count ->
                add(GlassDropdownOption("Graphic ${count}-Band", !peqMode && bandCount == count, if (count >= 15) "Horizontal pan" else null) { onSelectGeqBands(count) })
            }
            add(GlassDropdownOption("Parametric (1–16 Bands)", peqMode, "Custom filter types & Q") { onSelectPeq() })
        }
        Row(
            modifier = Modifier
                .onGloballyPositioned { modeAnchor = it.boundsInRoot() }
                .heightIn(min = 34.dp)
                .pulsoTonalControl(RoundedCornerShape(12.dp), fillAlpha = 0.065f, borderAlpha = 0.10f)
                .clickable(enabled = showDropdown != null) {
                    showDropdown?.invoke(GlassDropdownRequest(modeAnchor, "EQ Mode", primary, modeOptions))
                }
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(modeLabel, style = TabularTelemetry.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = primary, maxLines = 1)
            Icon(PulsoIcons.ExpandMore, "Select EQ mode", tint = primary.copy(alpha = 0.85f), modifier = Modifier.size(13.dp))
        }

        val chAccent = if (channelSplitEnabled && editingRightChannel) PulsoAccentGreen else primary
        Row(
            modifier = Modifier.weight(1f).pulsoTonalControl(RoundedCornerShape(12.dp), fillAlpha = 0.055f, borderAlpha = 0.08f).padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            CompactBarSegment("L+R", !channelSplitEnabled, primary, Modifier.weight(1.2f)) { onSelectChannel(false, false) }
            CompactBarSegment("L", channelSplitEnabled && !editingRightChannel, primary, Modifier.weight(0.9f)) { onSelectChannel(true, false) }
            CompactBarSegment("R", channelSplitEnabled && editingRightChannel, chAccent, Modifier.weight(0.9f)) { onSelectChannel(true, true) }
        }

        val activeA = activeAbSlot == AbCompareSlot.A
        Box(
            modifier = Modifier
                .heightIn(min = 34.dp)
                .pulsoTonalControl(RoundedCornerShape(12.dp), isPrimary = true, primaryColor = primary, fillAlpha = 0.14f, borderAlpha = 0.24f)
                .combinedClickable(
                    onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onToggleAbSlot() },
                    onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onCopyAbSlot() }
                )
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(if (activeA) "A" else "B", style = TabularTelemetry.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold), color = primary, maxLines = 1)
        }

        HistoryIconButton(PulsoIcons.Undo, "Undo", canUndo, primary, onUndo)
        HistoryIconButton(PulsoIcons.Redo, "Redo", canRedo, primary, onRedo)
    }
}

@Composable
private fun HistoryIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    enabled: Boolean,
    primary: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .alpha(if (enabled) 1f else 0.34f)
            .pulsoTonalControl(RoundedCornerShape(11.dp), fillAlpha = 0.06f, borderAlpha = 0.08f)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, desc, tint = if (enabled) primary else Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun CompactBarSegment(label: String, selected: Boolean, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .heightIn(min = 30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) accent.copy(alpha = 0.20f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TabularTelemetry.copy(fontSize = 10.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) accent else Color.White.copy(alpha = 0.62f),
            maxLines = 1
        )
    }
}

@Composable
internal fun SavePresetModal(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    LiquidGlassModal(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().liquidGlassOverlaySurface(shape = RoundedCornerShape(24.dp), modalTintAlpha = 0.65f).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Save Custom Preset", fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = Color.White)
            PulsoSearchBar(name, { name = it }, "Preset name")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                PulsoPillButton("Cancel", onDismiss)
                PulsoPillButton("Save", { if (name.isNotBlank()) { onSave(name); onDismiss() } }, filled = true)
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
        Text(label, style = TabularTelemetry.copy(fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium), color = if (selected) accent else Color.White.copy(alpha = 0.80f), maxLines = 1)
    }
}

@Composable
internal fun SegmentedPill(label: String, selected: Boolean, primary: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier.heightIn(min = 38.dp).clip(RoundedCornerShape(10.dp)).background(if (selected) primary.copy(alpha = 0.18f) else Color.Transparent).clickable(onClick = onClick).padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = if (selected) primary else Color.White.copy(alpha = 0.60f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
