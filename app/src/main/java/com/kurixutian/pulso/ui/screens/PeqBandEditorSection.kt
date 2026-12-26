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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.kurixutian.pulso.engine.math.MAX_PEQ_BANDS
import com.kurixutian.pulso.engine.math.MAX_Q
import com.kurixutian.pulso.engine.math.MIN_Q
import com.kurixutian.pulso.engine.math.PeqBand
import com.kurixutian.pulso.engine.math.PeqFilterType
import com.kurixutian.pulso.ui.components.DspSliderRow
import com.kurixutian.pulso.ui.components.PulsoIcons
import com.kurixutian.pulso.ui.components.PulsoSwitch
import com.kurixutian.pulso.ui.theme.TabularTelemetry
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
internal fun PeqBandEditorSection(
    bands: List<PeqBand>,
    enabled: Boolean,
    selectedBandIndex: Int,
    onSelectBand: (Int) -> Unit,
    onUpdateBand: (Int, PeqBand) -> Unit,
    onAddBand: () -> Unit,
    onRemoveBand: (Int) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "${bands.size} / $MAX_PEQ_BANDS bands · Q log 0.1–16",
                    style = TabularTelemetry.copy(fontSize = 11.sp),
                    color = subtle
                )
                Text(
                    text = "Drag nodes to tune · Double-tap node to reset",
                    style = TabularTelemetry.copy(fontSize = 9.5.sp),
                    color = subtle.copy(alpha = 0.85f)
                )
            }
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(primary.copy(alpha = if (bands.size < MAX_PEQ_BANDS) 0.18f else 0.08f))
                    .clickable(enabled = enabled && bands.size < MAX_PEQ_BANDS, onClick = onAddBand)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(PulsoIcons.Add, contentDescription = "Add band", tint = primary, modifier = Modifier.size(15.dp))
                    Text("Band", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = primary)
                }
            }
        }

        bands.forEachIndexed { idx, band ->
            val expanded = selectedBandIndex == idx
            val freqText = if (band.frequencyHz >= 1000f) {
                String.format(Locale.US, "%.1fk", band.frequencyHz / 1000f)
            } else "${band.frequencyHz.roundToInt()}"

            if (idx > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onSelectBand(if (expanded) -1 else idx) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(primary.copy(alpha = 0.16f))
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = band.type.name,
                                style = TabularTelemetry.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                color = primary
                            )
                        }
                        Text("$freqText Hz", style = TabularTelemetry.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = if (band.enabled) Color.White else subtle)
                        if (band.type.usesGainDb) {
                            Text(
                                text = String.format(Locale.US, "%+.1f dB", band.gainDb),
                                style = TabularTelemetry.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                color = if (band.enabled && abs(band.gainDb) > 0.05f) primary else subtle
                            )
                        }
                        Text(String.format(Locale.US, "Q %.2f", band.q), style = TabularTelemetry.copy(fontSize = 11.sp), color = subtle)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PulsoSwitch(
                            checked = band.enabled,
                            enabled = enabled,
                            onCheckedChange = { onUpdateBand(idx, band.copy(enabled = it)) }
                        )
                        Icon(
                            imageVector = if (expanded) PulsoIcons.ExpandLess else PulsoIcons.ExpandMore,
                            contentDescription = null,
                            tint = subtle,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (expanded) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PeqFilterType.entries, key = { it.name }) { fType ->
                            MiniChip(fType.name, band.type == fType, primary, enabled = enabled) {
                                onUpdateBand(idx, band.copy(type = fType))
                            }
                        }
                    }

                    val logFMin = ln(20.0)
                    val logFMax = ln(20_000.0)
                    val normFreq = ((ln(band.frequencyHz.coerceIn(20f, 20_000f).toDouble()) - logFMin) / (logFMax - logFMin))
                        .toFloat().coerceIn(0f, 1f)

                    DspSliderRow(
                        label = "Frequency",
                        valueText = "${band.frequencyHz.roundToInt()} Hz",
                        value = normFreq,
                        valueRange = 0f..1f,
                        enabled = enabled,
                        onValueChange = { t ->
                            val hz = Math.E.pow(logFMin + t.coerceIn(0f, 1f) * (logFMax - logFMin)).toFloat()
                            onUpdateBand(idx, band.copy(frequencyHz = hz.roundToInt().toFloat()))
                        }
                    )

                    if (band.type.usesGainDb) {
                        DspSliderRow(
                            label = "Gain",
                            valueText = String.format(Locale.US, "%+.1f dB", band.gainDb),
                            value = band.gainDb,
                            valueRange = -18f..18f,
                            enabled = enabled,
                            onValueChange = { g -> onUpdateBand(idx, band.copy(gainDb = (g * 2f).roundToInt() / 2f)) }
                        )
                    }

                    val logQMin = ln(MIN_Q.toDouble())
                    val logQMax = ln(MAX_Q.toDouble())
                    val normQ = ((ln(band.q.coerceIn(MIN_Q, MAX_Q).toDouble()) - logQMin) / (logQMax - logQMin))
                        .toFloat().coerceIn(0f, 1f)

                    DspSliderRow(
                        label = "Q-Factor",
                        valueText = String.format(Locale.US, "%.2f", band.q),
                        value = normQ,
                        valueRange = 0f..1f,
                        enabled = enabled,
                        onValueChange = { t ->
                            val q = Math.E.pow(logQMin + t.coerceIn(0f, 1f) * (logQMax - logQMin)).toFloat()
                            onUpdateBand(idx, band.copy(q = (q * 100f).roundToInt() / 100f))
                        }
                    )

                    if (bands.size > 1) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            IconButton(
                                onClick = {
                                    onSelectBand((idx - 1).coerceAtLeast(0))
                                    onRemoveBand(idx)
                                },
                                enabled = enabled,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(PulsoIcons.Delete, contentDescription = "Remove band", tint = subtle, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
