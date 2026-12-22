package com.kurixutian.pulso.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.engine.math.ToneConfig
import com.kurixutian.pulso.ui.components.DspSliderRow
import com.kurixutian.pulso.ui.components.PulsoSwitch
import com.kurixutian.pulso.ui.components.liquidGlassSurface
import kotlin.math.roundToInt

@Composable
internal fun ToneShapingCard(
    tone: ToneConfig,
    isBypassed: Boolean,
    onToneUpdate: ((ToneConfig) -> ToneConfig) -> Unit
) {
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(shape = RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Tone Shaping", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White)
                Text("Auto headroom pre-cut protects vocals & mids", style = MaterialTheme.typography.bodySmall, color = subtle)
            }
            PulsoSwitch(checked = tone.enabled && !isBypassed, onCheckedChange = { on -> onToneUpdate { it.copy(enabled = on) } }, enabled = !isBypassed)
        }

        if (tone.enabled) {
            DspSliderRow("Bass Boost", "${tone.bassBoostPercent}%", tone.bassBoostPercent.toFloat(), 0f..100f, enabled = !isBypassed, onValueChange = { v -> onToneUpdate { it.copy(bassBoostPercent = v.roundToInt()) } })
            DspSliderRow("Bass Frequency", "${tone.bassBoostFreqHz} Hz", tone.bassBoostFreqHz.toFloat(), 40f..250f, enabled = !isBypassed, onValueChange = { v -> onToneUpdate { it.copy(bassBoostFreqHz = ((v / 5f).roundToInt() * 5).coerceIn(40, 250)) } })
            DspSliderRow("Treble Boost", "${tone.trebleBoostPercent}%", tone.trebleBoostPercent.toFloat(), 0f..100f, enabled = !isBypassed, onValueChange = { v -> onToneUpdate { it.copy(trebleBoostPercent = v.roundToInt()) } })
        }
    }
}
