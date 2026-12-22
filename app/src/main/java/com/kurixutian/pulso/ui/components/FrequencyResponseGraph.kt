package com.kurixutian.pulso.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.engine.math.GeqPresets
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.PulsoAccentGreen
import com.kurixutian.pulso.ui.theme.PulsoWarningDark
import com.kurixutian.pulso.ui.theme.TabularTelemetry
import kotlin.math.ln

private val GRAPH_FREQ_TICKS = listOf(20f, 50f, 100f, 200f, 500f, 1000f, 2000f, 5000f, 10_000f, 20_000f)
private val GRAPH_DB_TICKS = listOf(18f, 12f, 6f, 0f, -6f, -12f, -18f)

@Composable
fun FrequencyResponseGraph(
    config: PulsoDspConfig,
    curvePoints: List<Pair<Float, Float>>,
    isBypassed: Boolean,
    modifier: Modifier = Modifier,
    rightCurvePoints: List<Pair<Float, Float>> = emptyList(),
    spectrumBins: FloatArray = FloatArray(0)
) {
    val leftAccent = if (isBypassed) PulsoWarningDark else MaterialTheme.colorScheme.primary
    val rightAccent = PulsoAccentGreen
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val splitActive = config.channelSplitEnabled && rightCurvePoints.size >= 2
    val modeTag = when {
        isBypassed -> "BYPASSED"
        !config.eqEnabled && !config.tone.enabled -> "FLAT UNITY"
        config.peqMode -> "PEQ · ${config.peqBands.count { it.enabled }}B · ${config.safeResolutionBands}-PT"
        else -> "GEQ · ${config.safeBandCount}-BAND"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(shape = RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("FREQUENCY RESPONSE", style = EditorialMicroLabel, color = leftAccent)
                if (splitActive) {
                    ChannelLegendDot("L", leftAccent)
                    ChannelLegendDot("R", rightAccent)
                }
            }
            Text(
                text = modeTag,
                style = TabularTelemetry.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = subtle
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
        ) {
            val w = size.width
            val h = size.height
            val minLog = ln(20.0)
            val maxLog = ln(20_000.0)
            val dbSpan = 36f

            fun xFor(freqHz: Float): Float {
                val t = ((ln(freqHz.coerceIn(20f, 20_000f).toDouble()) - minLog) / (maxLog - minLog)).toFloat()
                return t * w
            }

            fun yFor(db: Float): Float = ((18f - db.coerceIn(-18f, 18f)) / dbSpan) * h

            // Optional translucent live FFT spectrum underlay on matching log X-axis
            if (spectrumBins.isNotEmpty() && !isBypassed) {
                val n = spectrumBins.size
                val slotW = w / n.toFloat()
                val barW = (slotW * 0.68f).coerceAtLeast(2f)
                val gap = (slotW - barW) * 0.5f
                for (i in 0 until n) {
                    val mag = spectrumBins[i].coerceIn(0f, 1f)
                    if (mag <= 0.02f) continue
                    val bh = mag * h * 0.80f
                    drawRoundRect(
                        color = leftAccent.copy(alpha = 0.08f + mag * 0.09f),
                        topLeft = Offset(i * slotW + gap, h - bh),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(barW * 0.4f, barW * 0.4f)
                    )
                }
            }

            for (db in GRAPH_DB_TICKS) {
                val y = yFor(db)
                drawLine(
                    color = if (db == 0f) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = if (db == 0f) 1.5f else 1f
                )
            }
            for (freq in GRAPH_FREQ_TICKS) {
                val x = xFor(freq)
                drawLine(
                    color = Color.White.copy(alpha = 0.07f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1f
                )
            }

            fun drawCurve(points: List<Pair<Float, Float>>, color: Color, drawFill: Boolean) {
                if (points.size < 2) return
                val linePath = Path()
                val fillPath = Path()
                val zeroY = yFor(0f)
                points.forEachIndexed { idx, (freq, db) ->
                    val x = xFor(freq)
                    val y = yFor(db)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        if (drawFill) {
                            fillPath.moveTo(x, zeroY)
                            fillPath.lineTo(x, y)
                        }
                    } else {
                        linePath.lineTo(x, y)
                        if (drawFill) fillPath.lineTo(x, y)
                    }
                }
                if (drawFill) {
                    fillPath.lineTo(xFor(points.last().first), zeroY)
                    fillPath.close()
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(color.copy(alpha = 0.26f), color.copy(alpha = 0.02f))
                        )
                    )
                }
                drawPath(
                    path = linePath,
                    color = color,
                    style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            drawCurve(curvePoints, leftAccent, drawFill = true)
            if (splitActive) {
                drawCurve(rightCurvePoints, rightAccent, drawFill = false)
            }

            if (!isBypassed && config.eqEnabled) {
                if (config.peqMode) {
                    config.peqBands.forEach { band ->
                        val cx = xFor(band.frequencyHz)
                        val cy = yFor(band.gainDb)
                        drawCircle(
                            color = if (band.enabled) leftAccent else Color.White.copy(alpha = 0.30f),
                            radius = 4.2f,
                            center = Offset(cx, cy)
                        )
                        if (band.enabled) drawCircle(Color.Black, radius = 1.8f, center = Offset(cx, cy))
                    }
                } else {
                    val freqs = GeqPresets.frequenciesFor(config.safeBandCount)
                    freqs.forEachIndexed { idx, freq ->
                        val gain = config.bandLevels.getOrElse(idx) { 0f }
                        drawCircle(color = leftAccent.copy(alpha = 0.90f), radius = 3.5f, center = Offset(xFor(freq), yFor(gain)))
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("20", "100", "500", "1k", "5k", "20k").forEach { label ->
                Text(
                    text = label,
                    style = TabularTelemetry.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Normal),
                    color = subtle.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun ChannelLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(label, style = TabularTelemetry.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), color = color)
    }
}
