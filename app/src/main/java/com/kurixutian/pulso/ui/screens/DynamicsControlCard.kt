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
import com.kurixutian.pulso.engine.math.AudioPipelineMode
import com.kurixutian.pulso.engine.math.MbcBandConfig
import com.kurixutian.pulso.engine.math.MbcConfig
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.ui.components.DspSliderRow
import com.kurixutian.pulso.ui.components.PulsoIcons
import com.kurixutian.pulso.ui.components.PulsoSwitch
import com.kurixutian.pulso.ui.components.liquidGlassSurface
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.TabularTelemetry
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val MBC_BAND_LABELS = listOf("Sub · ≤120 Hz", "Low-Mid · 700 Hz", "Presence · 4 kHz", "Air · 20 kHz")

@Composable
internal fun DynamicsControlCard(
    cfg: PulsoDspConfig,
    isBypassed: Boolean,
    isProPcm: Boolean,
    onPreampChange: (Float) -> Unit,
    onBalanceChange: (Float) -> Unit,
    onLimiterChange: (Boolean) -> Unit,
    onLimiterThresholdChange: (Float) -> Unit,
    onLimiterRatioChange: (Float) -> Unit,
    onPipelineModeChange: (AudioPipelineMode) -> Unit,
    onMbcUpdate: ((MbcConfig) -> MbcConfig) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    var showLimiterDetails by remember { mutableStateOf(false) }
    var showMbcDetails by remember { mutableStateOf(false) }
    var selectedMbcBand by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier.fillMaxWidth().liquidGlassSurface(shape = RoundedCornerShape(24.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("PREAMP & DYNAMICS", style = EditorialMicroLabel, color = primary)

        DspSliderRow("Preamp", String.format(Locale.US, "%+.1f dB", cfg.preampDb), cfg.preampDb, -12f..12f, enabled = !isBypassed, onValueChange = { onPreampChange((it * 2f).roundToInt() / 2f) })

        val balLabel = when {
            abs(cfg.balance) < 0.01f -> "Center (tap to reset)"
            cfg.balance < 0f -> String.format(Locale.US, "L %.0f%%", -cfg.balance * 100f)
            else -> String.format(Locale.US, "R %.0f%%", cfg.balance * 100f)
        }
        DspSliderRow("Channel Balance", balLabel, cfg.balance, -1f..1f, enabled = !isBypassed, modifier = Modifier.clickable(enabled = !isBypassed) { onBalanceChange(0f) }, onValueChange = { onBalanceChange((it * 20f).roundToInt() / 20f) })

        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = !isProPcm) { showLimiterDetails = !showLimiterDetails },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(if (isProPcm) "tanh Soft-Knee Limiter" else String.format(Locale.US, "Output Limiter (%.1f dBFS)", cfg.limiterThresholdDb), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text(if (isProPcm) "Unity below 0.85, ceiling 0.985" else "Tap to tune threshold & ratio", style = MaterialTheme.typography.bodySmall, color = subtle)
            }
            PulsoSwitch(checked = cfg.limiterEnabled && !isBypassed, onCheckedChange = onLimiterChange, enabled = !isBypassed)
        }

        if (showLimiterDetails && !isProPcm && cfg.limiterEnabled) {
            DspSliderRow("Threshold", String.format(Locale.US, "%.1f dBFS", cfg.limiterThresholdDb), cfg.limiterThresholdDb, -12f..0f, enabled = !isBypassed, onValueChange = { onLimiterThresholdChange((it * 10f).roundToInt() / 10f) })
            DspSliderRow("Ratio", String.format(Locale.US, "%.1f:1", cfg.limiterRatio), cfg.limiterRatio, 1f..20f, enabled = !isBypassed, onValueChange = { onLimiterRatioChange((it * 2f).roundToInt() / 2f) })
        }

        if (!isProPcm) {
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.05f)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                SegmentedPill("Controlled", cfg.pipelineMode == AudioPipelineMode.CONTROLLED, primary, Modifier.weight(1f)) { onPipelineModeChange(AudioPipelineMode.CONTROLLED) }
                SegmentedPill("Transparent", cfg.pipelineMode == AudioPipelineMode.TRANSPARENT, primary, Modifier.weight(1f)) { onPipelineModeChange(AudioPipelineMode.TRANSPARENT) }
                SegmentedPill("Maximum", cfg.pipelineMode == AudioPipelineMode.MAXIMUM, primary, Modifier.weight(1f)) { onPipelineModeChange(AudioPipelineMode.MAXIMUM) }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { showMbcDetails = !showMbcDetails },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("4-Band Compressor (MBC)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        Text("Sub · Low-Mid · Presence · Air", style = MaterialTheme.typography.bodySmall, color = subtle)
                    }
                    Icon(if (showMbcDetails) PulsoIcons.ExpandLess else PulsoIcons.ExpandMore, contentDescription = null, tint = subtle, modifier = Modifier.size(18.dp))
                }
                PulsoSwitch(checked = cfg.mbc.enabled && !isBypassed, onCheckedChange = { on -> onMbcUpdate { it.copy(enabled = on) } }, enabled = !isBypassed)
            }

            if (showMbcDetails) {
                val mbcBands = cfg.mbc.normalized().bands
                val idx = selectedMbcBand.coerceIn(0, mbcBands.lastIndex)
                val band = mbcBands[idx]
                Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.05f)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    listOf("Sub", "Mid", "Pres", "Air").forEachIndexed { i, title ->
                        SegmentedPill(title, idx == i, primary, Modifier.weight(1f)) { selectedMbcBand = i }
                    }
                }
                Text(MBC_BAND_LABELS[idx], style = TabularTelemetry.copy(fontSize = 10.5.sp), color = primary)

                fun updateSelected(transform: (MbcBandConfig) -> MbcBandConfig) {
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
}
