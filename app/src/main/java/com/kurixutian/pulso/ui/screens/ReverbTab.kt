package com.kurixutian.pulso.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.kurixutian.pulso.engine.pcm.ReverbConfig
import com.kurixutian.pulso.engine.pcm.SpatialDspConfig
import com.kurixutian.pulso.session.PulsoRuntimeSnapshot
import com.kurixutian.pulso.ui.components.DspSliderRow
import com.kurixutian.pulso.ui.components.PulsoPillButton
import com.kurixutian.pulso.ui.components.PulsoSwitch
import com.kurixutian.pulso.ui.components.liquidGlassSurface
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.PulsoAccentGreen
import com.kurixutian.pulso.ui.theme.PulsoWarningDark
import kotlin.math.roundToInt

@Composable
internal fun ReverbTab(
    reverb: ReverbConfig,
    runtime: PulsoRuntimeSnapshot,
    isBypassed: Boolean,
    onSelectPreset: (String) -> Unit,
    onSpatialUpdate: ((SpatialDspConfig) -> SpatialDspConfig) -> Unit,
    onRequestProPcm: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val isProPcm = runtime.activeEngineKind == AudioEngineKind.PRO_PCM
    val halRev = runtime.halCapabilities.hasEnvReverb
    val supported = isProPcm || halRev
    val enabled = !isBypassed && supported && reverb.enabled

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val bannerColor = when { isProPcm -> PulsoAccentGreen; halRev -> primary; else -> PulsoWarningDark }
        val bannerText = when {
            isProPcm -> "Pulso Pro PCM · Schroeder Stereo Reverb (1:1 Himig)"
            halRev -> "Android HAL EnvironmentalReverb (approx. mapping)"
            else -> "Reverb unavailable on this HAL — switch to Pro PCM"
        }
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(bannerColor.copy(alpha = 0.10f)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(bannerText, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = bannerColor)
            if (!isProPcm) {
                PulsoPillButton("Switch to Pro PCM (Experimental)", onRequestProPcm, Modifier.fillMaxWidth(), filled = true, accentColor = bannerColor)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().liquidGlassSurface(shape = RoundedCornerShape(24.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("REVERB", style = EditorialMicroLabel, color = primary)
                    Text("Preset: ${reverb.preset}", style = MaterialTheme.typography.bodySmall, color = subtle)
                }
                PulsoSwitch(checked = reverb.enabled && supported && !isBypassed, onCheckedChange = { on -> onSpatialUpdate { it.copy(reverb = it.reverb.copy(enabled = on)) } }, enabled = !isBypassed && supported)
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ReverbConfig.PRESETS, key = { it }) { preset ->
                    MiniChip(preset, reverb.preset == preset, primary, enabled = !isBypassed && supported) { onSelectPreset(preset) }
                }
            }

            fun edit(transform: (ReverbConfig) -> ReverbConfig) {
                onSpatialUpdate { it.copy(reverb = transform(it.reverb).copy(preset = "Custom")) }
            }

            DspSliderRow("Mix", "${(reverb.mix * 100f).roundToInt()}%", reverb.mix, 0f..1f, enabled = enabled, onValueChange = { v -> edit { it.copy(mix = v) } })
            DspSliderRow("Room Size", "${(reverb.size * 100f).roundToInt()}%", reverb.size, 0f..1f, enabled = enabled, onValueChange = { v -> edit { it.copy(size = v) } })
            DspSliderRow("Damping", "${(reverb.damp * 100f).roundToInt()}%", reverb.damp, 0f..1f, enabled = enabled, onValueChange = { v -> edit { it.copy(damp = v) } })
            DspSliderRow("Decay / Fade", "${(reverb.fade * 100f).roundToInt()}%", reverb.fade, 0f..1f, enabled = enabled, onValueChange = { v -> edit { it.copy(fade = v) } })
            DspSliderRow("Pre-Delay", "${(reverb.preDelay * 90f).roundToInt()} ms", reverb.preDelay, 0f..1f, enabled = enabled, onValueChange = { v -> edit { it.copy(preDelay = v) } })
            DspSliderRow("Early Reflections", "${(reverb.preDelayMix * 100f).roundToInt()}%", reverb.preDelayMix, 0f..1f, enabled = enabled, onValueChange = { v -> edit { it.copy(preDelayMix = v) } })
            DspSliderRow("Tone Filter", "${(1200f + reverb.filter * 14000f).roundToInt()} Hz", reverb.filter, 0f..1f, enabled = enabled, onValueChange = { v -> edit { it.copy(filter = v) } })
        }
    }
}
