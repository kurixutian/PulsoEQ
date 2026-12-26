package com.kurixutian.pulso.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.engine.math.BuiltInMbcPreset
import com.kurixutian.pulso.engine.math.Iso226Loudness
import com.kurixutian.pulso.engine.math.MbcBandConfig
import com.kurixutian.pulso.engine.math.MbcConfig
import com.kurixutian.pulso.engine.math.MbcPresets
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.ui.components.DspSliderRow
import com.kurixutian.pulso.ui.components.PulsoIcons
import com.kurixutian.pulso.ui.components.PulsoSwitch
import com.kurixutian.pulso.ui.components.pulsoContentCard
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.TabularTelemetry
import java.util.Locale
import kotlin.math.roundToInt

private val MBC_BAND_LABELS = listOf("Sub · ≤120 Hz", "Low-Mid · 700 Hz", "Presence · 4 kHz", "Air · 20 kHz")

@Composable
internal fun MbcCompressorSection(
    mbc: MbcConfig,
    isBypassed: Boolean,
    primary: Color,
    subtle: Color,
    onMbcUpdate: ((MbcConfig) -> MbcConfig) -> Unit,
    onApplyMbcPreset: (BuiltInMbcPreset) -> Unit
) {
    var showMbcDetails by remember { mutableStateOf(false) }
    var selectedMbcBand by remember { mutableIntStateOf(0) }
    var selectedPresetName by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { showMbcDetails = !showMbcDetails },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("4-Band Compressor (MBC)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    Text("Presets or manual Sub · Mid · Pres · Air", style = MaterialTheme.typography.bodySmall, color = subtle)
                }
                Icon(if (showMbcDetails) PulsoIcons.ExpandLess else PulsoIcons.ExpandMore, null, tint = subtle, modifier = Modifier.size(18.dp))
            }
            PulsoSwitch(checked = mbc.enabled && !isBypassed, onCheckedChange = { on -> onMbcUpdate { it.copy(enabled = on) } }, enabled = !isBypassed)
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(MbcPresets.ALL, key = { it.name }) { preset ->
                MiniChip(preset.name, mbc.enabled && selectedPresetName == preset.name, primary, enabled = !isBypassed) {
                    selectedPresetName = preset.name
                    onApplyMbcPreset(preset)
                }
            }
        }

        if (showMbcDetails) {
            val mbcBands = mbc.normalized().bands
            val idx = selectedMbcBand.coerceIn(0, mbcBands.lastIndex)
            val band = mbcBands[idx]
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.05f)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                listOf("Sub", "Mid", "Pres", "Air").forEachIndexed { i, title ->
                    SegmentedPill(title, idx == i, primary, Modifier.weight(1f)) { selectedMbcBand = i }
                }
            }
            Text(MBC_BAND_LABELS[idx], style = TabularTelemetry.copy(fontSize = 10.5.sp), color = primary)

            fun updateSelected(transform: (MbcBandConfig) -> MbcBandConfig) {
                selectedPresetName = null
                onMbcUpdate { cur -> cur.normalized().let { n -> n.copy(bands = n.bands.mapIndexed { i, b -> if (i == idx) transform(b) else b }) } }
            }
            DspSliderRow("Threshold", String.format(Locale.US, "%.1f dB", band.thresholdDb), band.thresholdDb, -40f..0f, enabled = !isBypassed, onValueChange = { v -> updateSelected { it.copy(thresholdDb = v.roundToInt().toFloat()) } })
            DspSliderRow("Ratio", String.format(Locale.US, "%.1f:1", band.ratio), band.ratio, 1f..10f, enabled = !isBypassed, onValueChange = { v -> updateSelected { it.copy(ratio = (v * 2f).roundToInt() / 2f) } })
            DspSliderRow("Attack", "${band.attackTimeMs.roundToInt()} ms", band.attackTimeMs, 1f..100f, enabled = !isBypassed, onValueChange = { v -> updateSelected { it.copy(attackTimeMs = v.roundToInt().toFloat()) } })
            DspSliderRow("Release", "${band.releaseTimeMs.roundToInt()} ms", band.releaseTimeMs, 20f..500f, enabled = !isBypassed, onValueChange = { v -> updateSelected { it.copy(releaseTimeMs = v.roundToInt().toFloat()) } })
            DspSliderRow("Make-up Gain", String.format(Locale.US, "%+.1f dB", band.postGainDb), band.postGainDb, -12f..12f, enabled = !isBypassed, onValueChange = { v -> updateSelected { it.copy(postGainDb = (v * 2f).roundToInt() / 2f) } })
        }
    }
}

@Composable
internal fun IsoLoudnessCard(
    cfg: PulsoDspConfig,
    currentVolumeFraction: Float,
    isBypassed: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onRefPercentChange: (Int) -> Unit,
    onStrengthPercentChange: (Int) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val volPct = (currentVolumeFraction.coerceIn(0f, 1f) * 100f).roundToInt()
    val lowBoost = Iso226Loudness.previewLowBoostDb(currentVolumeFraction, cfg.safeIsoRefPercent, cfg.safeIsoStrengthPercent)

    Column(
        modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("ISO-226 LOUDNESS", style = EditorialMicroLabel, color = primary)
                Text(
                    text = if (cfg.isoLoudnessEnabled) String.format(Locale.US, "Vol %d%% · %+.1f dB low", volPct, lowBoost)
                    else "Volume-aware Fletcher-Munson contour",
                    style = TabularTelemetry.copy(fontSize = 11.sp),
                    color = if (cfg.isoLoudnessEnabled && lowBoost > 0.05f) primary else subtle
                )
            }
            PulsoSwitch(checked = cfg.isoLoudnessEnabled && !isBypassed, onCheckedChange = onEnabledChange, enabled = !isBypassed)
        }
        if (cfg.isoLoudnessEnabled) {
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            DspSliderRow("Reference Volume", "${cfg.safeIsoRefPercent}%", cfg.safeIsoRefPercent.toFloat(), 50f..100f, enabled = !isBypassed, onValueChange = { onRefPercentChange(it.roundToInt()) })
            DspSliderRow("Strength", "${cfg.safeIsoStrengthPercent}%", cfg.safeIsoStrengthPercent.toFloat(), 0f..100f, enabled = !isBypassed, onValueChange = { onStrengthPercentChange(it.roundToInt()) })
        }
    }
}
