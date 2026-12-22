package com.kurixutian.pulso.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.pcm.SpatialDspConfig
import com.kurixutian.pulso.session.PulsoRuntimeSnapshot
import com.kurixutian.pulso.ui.components.DspSliderRow
import com.kurixutian.pulso.ui.components.PulsoPillButton
import com.kurixutian.pulso.ui.components.PulsoSwitch
import com.kurixutian.pulso.ui.components.liquidGlassSurface
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.PulsoAccentGreen
import com.kurixutian.pulso.ui.theme.PulsoWarningDark
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun StereoStageTab(
    cfg: PulsoDspConfig,
    runtime: PulsoRuntimeSnapshot,
    isBypassed: Boolean,
    onBalanceChange: (Float) -> Unit,
    onSpatialUpdate: ((SpatialDspConfig) -> SpatialDspConfig) -> Unit,
    onRequestProPcm: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val isProPcm = runtime.activeEngineKind == AudioEngineKind.PRO_PCM
    val halVirt = runtime.halCapabilities.hasVirtualizer
    val canExpand = isProPcm || halVirt
    val spatial = cfg.spatial

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val bannerColor = when { isProPcm -> PulsoAccentGreen; halVirt -> primary; else -> PulsoWarningDark }
        val bannerText = when {
            isProPcm -> "Powered by Pulso Pro PCM (1:1 Himig DSP)"
            halVirt -> "Virtualizer via Android HAL · Crossfeed & Mono require Pro PCM"
            else -> "Stereo Expand, Crossfeed & inline Mono require Pro PCM Engine"
        }
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(bannerColor.copy(alpha = 0.10f)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(bannerText, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = bannerColor)
            if (!isProPcm) {
                Text("Note: non-root Pro PCM copies audio alongside original playback (causes echo/doubling on same output).", fontSize = 10.5.sp, color = Color.White.copy(alpha = 0.62f))
                PulsoPillButton("Switch to Pro PCM (Experimental)", onRequestProPcm, Modifier.fillMaxWidth(), filled = true, accentColor = bannerColor)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().liquidGlassSurface(shape = RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("STEREO & SOUNDSTAGE", style = EditorialMicroLabel, color = primary)

            val balLabel = when {
                abs(cfg.balance) < 0.01f -> "Center (tap to reset)"
                cfg.balance < 0f -> String.format(Locale.US, "L %.0f%%", -cfg.balance * 100f)
                else -> String.format(Locale.US, "R %.0f%%", cfg.balance * 100f)
            }
            DspSliderRow("Channel Balance", balLabel, cfg.balance, -1f..1f, enabled = !isBypassed, modifier = Modifier.clickable(enabled = !isBypassed) { onBalanceChange(0f) }, onValueChange = { onBalanceChange((it * 20f).roundToInt() / 20f) })
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

            DspSliderRow(
                label = if (isProPcm) "Mid/Side Stereo Expand" else if (halVirt) "HAL Virtualizer Strength" else "Stereo Expand (Pro PCM)",
                valueText = if (canExpand) "${spatial.stereoExpandPercent}%" else "Locked",
                value = spatial.stereoExpandPercent.toFloat(),
                valueRange = 0f..100f,
                enabled = !isBypassed && canExpand,
                onValueChange = { v -> onSpatialUpdate { it.copy(stereoExpandPercent = v.roundToInt()) } }
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (isProPcm) "BS2B Headphone Crossfeed" else "BS2B Crossfeed (Pro PCM)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (isProPcm) Color.White else subtle)
                    Text("0.26 ms delay + 700 Hz LPF reduces fatigue", style = MaterialTheme.typography.bodySmall, color = subtle)
                }
                PulsoSwitch(checked = isProPcm && spatial.crossfeedEnabled && !isBypassed, onCheckedChange = { on -> onSpatialUpdate { it.copy(crossfeedEnabled = on) } }, enabled = !isBypassed && isProPcm)
            }
            if (isProPcm && spatial.crossfeedEnabled) {
                DspSliderRow("Crossfeed Strength", "${spatial.crossfeedStrengthPercent}%", spatial.crossfeedStrengthPercent.toFloat(), 10f..100f, enabled = !isBypassed, onValueChange = { v -> onSpatialUpdate { it.copy(crossfeedStrengthPercent = v.roundToInt()) } })
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (isProPcm) "True Inline Mono Downmix" else "Inline Mono (Pro PCM)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (isProPcm) Color.White else subtle)
                    Text("(L + R) × 0.5 inline summing", style = MaterialTheme.typography.bodySmall, color = subtle)
                }
                PulsoSwitch(checked = isProPcm && spatial.monoDownmix && !isBypassed, onCheckedChange = { on -> onSpatialUpdate { it.copy(monoDownmix = on) } }, enabled = !isBypassed && isProPcm)
            }
            if (!isProPcm) {
                PulsoPillButton("Open Android Accessibility Mono", onOpenAccessibilitySettings, Modifier.fillMaxWidth())
            }
        }
    }
}
