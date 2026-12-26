package com.kurixutian.pulso.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.data.AudioDeviceKeyHelper
import com.kurixutian.pulso.data.AutoEqCatalogEntry
import com.kurixutian.pulso.data.AutoEqOnlineEntry
import com.kurixutian.pulso.data.EqDeviceProfile
import com.kurixutian.pulso.engine.math.EqPresetCategory
import com.kurixutian.pulso.engine.math.GeqPresets
import com.kurixutian.pulso.ui.PulsoUiState
import com.kurixutian.pulso.ui.components.AutoEqPickerCard
import com.kurixutian.pulso.ui.components.PulsoIcons
import com.kurixutian.pulso.ui.components.PulsoPillButton
import com.kurixutian.pulso.ui.components.pulsoContentCard
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.TabularTelemetry

@Composable
fun ProfilesScreen(
    state: PulsoUiState,
    onSaveToDevice: () -> Unit,
    onApplyProfile: (EqDeviceProfile) -> Unit,
    onPresetSelect: (String) -> Unit,
    onApplyAutoEqEntry: (AutoEqCatalogEntry) -> Unit,
    onApplyOnlineAutoEqEntry: (AutoEqOnlineEntry) -> Unit,
    onDeleteDeviceProfile: (String) -> Unit,
    onDeleteAppProfile: (String) -> Unit,
    onImportAutoEq: () -> Unit,
    onImportJson: () -> Unit,
    onExportJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    var selectedCategory by remember { mutableStateOf(EqPresetCategory.REFERENCE) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("ACTIVE OUTPUT DEVICE", style = EditorialMicroLabel, color = primary)
            Text(state.runtime.activeOutput.displayName, fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp, color = Color.White)
            Text("${state.runtime.activeOutput.routeType.label} · ${state.runtime.activeOutput.deviceKey}", style = TabularTelemetry.copy(fontSize = 11.sp), color = subtle)
            PulsoPillButton("Save Current to Device", onSaveToDevice, Modifier.fillMaxWidth(), icon = PulsoIcons.Save, filled = true)
            state.deviceProfiles.entries.forEachIndexed { idx, (key, profile) ->
                if (idx > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                ProfileRow(profile.label.ifBlank { key }, "$key · ${profile.preset}", key != AudioDeviceKeyHelper.KEY_SPEAKER, { onApplyProfile(profile) }, { onDeleteDeviceProfile(key) })
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("CALIBRATED EQ PRESETS", style = EditorialMicroLabel, color = primary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(EqPresetCategory.entries, key = { it.name }) { cat ->
                    MiniChip(cat.label, selectedCategory == cat, primary) { selectedCategory = cat }
                }
            }
            val presets = remember(selectedCategory) { GeqPresets.byCategory(selectedCategory) }
            presets.forEachIndexed { idx, preset ->
                if (idx > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                val isSelected = state.config.preset == preset.name
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onPresetSelect(preset.name) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(preset.name, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, fontSize = 13.5.sp, color = if (isSelected) primary else Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = subtle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (isSelected) Icon(PulsoIcons.CheckCircle, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (state.appProfiles.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("PER-APP PROFILES", style = EditorialMicroLabel, color = primary)
                state.appProfiles.entries.forEachIndexed { idx, (key, profile) ->
                    if (idx > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                    ProfileRow(profile.label.ifBlank { key.removePrefix("app:") }, "$key · ${profile.preset}", true, { onApplyProfile(profile) }, { onDeleteAppProfile(key) })
                }
            }
        }

        AutoEqPickerCard(onApplyOfflineEntry = onApplyAutoEqEntry, onApplyOnlineEntry = onApplyOnlineAutoEqEntry)

        Column(
            modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("BACKUP & IMPORT / EXPORT", style = EditorialMicroLabel, color = primary)
            Text("Auto-detects Pulso v2 full backups, v1 profiles & Himig backups.", style = MaterialTheme.typography.bodySmall, color = subtle)
            PulsoPillButton("Import AutoEQ / APO (.txt)", onImportAutoEq, Modifier.fillMaxWidth(), icon = PulsoIcons.Upload)
            PulsoPillButton("Import Himig / Pulso (.json)", onImportJson, Modifier.fillMaxWidth(), icon = PulsoIcons.Upload)
            PulsoPillButton("Export Full Backup v2 (.json)", onExportJson, Modifier.fillMaxWidth(), icon = PulsoIcons.Download, filled = true)
        }
    }
}

@Composable
private fun ProfileRow(title: String, subtitle: String, canDelete: Boolean, onApply: () -> Unit, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onApply).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = TabularTelemetry.copy(fontSize = 11.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (canDelete) {
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(PulsoIcons.Delete, contentDescription = "Delete", tint = Color.White.copy(alpha = 0.62f), modifier = Modifier.size(18.dp))
            }
        }
    }
}
