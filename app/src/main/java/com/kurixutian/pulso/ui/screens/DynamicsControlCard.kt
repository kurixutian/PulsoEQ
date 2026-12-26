package com.kurixutian.pulso.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.kurixutian.pulso.engine.math.BuiltInMbcPreset
import com.kurixutian.pulso.engine.math.MbcConfig
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.ui.components.DspSliderRow
import com.kurixutian.pulso.ui.components.PulsoSwitch
import com.kurixutian.pulso.ui.components.pulsoContentCard
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.TabularTelemetry
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun DynamicsControlCard(
    cfg: PulsoDspConfig,
    autoHeadroomDb: Float,
    isBypassed: Boolean,
    isProPcm: Boolean,
    onPreampChange: (Float) -> Unit,
    onToggleAutoHeadroom: () -> Unit,
    onBakeAutoHeadroom: () -> Unit,
    onBalanceChange: (Float) -> Unit,
    onLimiterChange: (Boolean) -> Unit,
    onLimiterThresholdChange: (Float) -> Unit,
    onLimiterRatioChange: (Float) -> Unit,
    onPipelineModeChange: (AudioPipelineMode) -> Unit,
    onMbcUpdate: ((MbcConfig) -> MbcConfig) -> Unit,
    onApplyMbcPreset: (BuiltInMbcPreset) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    var showLimiterDetails by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("PREAMP & DYNAMICS", style = EditorialMicroLabel, color = primary)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Auto-Headroom Guard", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text(
                    text = if (cfg.autoHeadroomEnabled) String.format(Locale.US, "Auto: %+.1f dB anti-clip offset", autoHeadroomDb)
                    else "Off · manual preamp only",
                    style = TabularTelemetry.copy(fontSize = 11.sp),
                    color = if (cfg.autoHeadroomEnabled && autoHeadroomDb < -0.05f) primary else subtle
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (cfg.autoHeadroomEnabled && autoHeadroomDb < -0.05f && !isBypassed) {
                    Text(
                        text = "Bake",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = primary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(primary.copy(alpha = 0.16f))
                            .clickable(onClick = onBakeAutoHeadroom)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                PulsoSwitch(checked = cfg.autoHeadroomEnabled && !isBypassed, onCheckedChange = { onToggleAutoHeadroom() }, enabled = !isBypassed)
            }
        }

        DspSliderRow("Manual Preamp", String.format(Locale.US, "%+.1f dB", cfg.preampDb), cfg.preampDb, -12f..12f, enabled = !isBypassed, onValueChange = { onPreampChange((it * 2f).roundToInt() / 2f) })

        val isCentered = abs(cfg.balance) < 0.01f
        val balLabel = when {
            isCentered -> "Center"
            cfg.balance < 0f -> String.format(Locale.US, "L %.0f%%", -cfg.balance * 100f)
            else -> String.format(Locale.US, "R %.0f%%", cfg.balance * 100f)
        }
        DspSliderRow(
            label = "Channel Balance",
            valueText = balLabel,
            value = cfg.balance,
            valueRange = -1f..1f,
            enabled = !isBypassed,
            valueActionLabel = if (!isCentered) "Center" else null,
            onValueAction = if (!isCentered) ({ onBalanceChange(0f) }) else null,
            onValueChange = { onBalanceChange((it * 20f).roundToInt() / 20f) }
        )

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
            MbcCompressorSection(cfg.mbc, isBypassed, primary, subtle, onMbcUpdate, onApplyMbcPreset)
        }
    }
}
