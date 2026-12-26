package com.kurixutian.pulso.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.kurixutian.pulso.engine.math.PeqBand
import com.kurixutian.pulso.engine.math.PeqGraphMath
import com.kurixutian.pulso.engine.math.PulsoCurveSampler
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.PulsoAccentGreen
import com.kurixutian.pulso.ui.theme.PulsoWarningDark
import com.kurixutian.pulso.ui.theme.TabularTelemetry
import kotlinx.coroutines.flow.StateFlow

private const val CURVE_SAMPLE_COUNT = 128
private val GRAPH_FREQ_TICKS = listOf(20f, 50f, 100f, 200f, 500f, 1000f, 2000f, 5000f, 10_000f, 20_000f)
private val GRAPH_DB_TICKS = listOf(18f, 12f, 6f, 0f, -6f, -12f, -18f)

@Composable
fun FrequencyResponseGraph(
    config: PulsoDspConfig,
    curvePoints: List<Pair<Float, Float>>,
    isBypassed: Boolean,
    modifier: Modifier = Modifier,
    rightCurvePoints: List<Pair<Float, Float>> = emptyList(),
    spectrumBinsFlow: StateFlow<FloatArray>? = null,
    liveDraftConfig: PulsoDspConfig? = null,
    currentVolumeFraction: Float = 1f,
    editingRightChannel: Boolean = false,
    selectedPeqBandIndex: Int = -1,
    onSelectPeqBand: ((Int) -> Unit)? = null,
    onPeqBandPreview: ((Int, PeqBand) -> Unit)? = null,
    onPeqBandCommit: ((Int, PeqBand) -> Unit)? = null,
    onPeqDragStateChange: ((Boolean) -> Unit)? = null
) {
    val activeCfg = liveDraftConfig ?: config
    val leftAccent = if (isBypassed) PulsoWarningDark else MaterialTheme.colorScheme.primary
    val rightAccent = PulsoAccentGreen
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val splitActive = activeCfg.channelSplitEnabled && (liveDraftConfig != null || rightCurvePoints.size >= 2)
    val activePeqBands = if (activeCfg.channelSplitEnabled && editingRightChannel) {
        activeCfg.effectiveRightPeqBands
    } else activeCfg.peqBands
    var draggingNodeIdx by remember { mutableIntStateOf(-1) }
    val modeTag = when {
        isBypassed -> "BYPASSED"
        !activeCfg.eqEnabled && !activeCfg.tone.enabled -> "FLAT UNITY"
        activeCfg.peqMode -> "PEQ · ${activePeqBands.count { it.enabled }}B · ${activeCfg.safeResolutionBands}-PT"
        else -> "GEQ · ${activeCfg.safeBandCount}-BAND"
    }

    // Reusable buffers/paths to keep 60–120 fps slider & node dragging allocation-free.
    val leftDbBuf = remember { FloatArray(CURVE_SAMPLE_COUNT) }
    val rightDbBuf = remember { FloatArray(CURVE_SAMPLE_COUNT) }
    val linePath = remember { Path() }
    val fillPath = remember { Path() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pulsoContentCard(shape = RoundedCornerShape(24.dp))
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

        Box(modifier = Modifier.fillMaxWidth().height(136.dp)) {
            if (spectrumBinsFlow != null && !isBypassed) {
                SpectrumUnderlay(
                    spectrumBinsFlow = spectrumBinsFlow,
                    accent = leftAccent,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                fun xFor(freqHz: Float): Float = PeqGraphMath.freqToNormX(freqHz) * w
                fun yFor(db: Float): Float = PeqGraphMath.dbToNormY(db) * h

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

                fun drawDbBuffer(dbValues: FloatArray, color: Color, drawFill: Boolean) {
                    val n = dbValues.size
                    if (n < 2) return
                    linePath.reset()
                    fillPath.reset()
                    val zeroY = yFor(0f)
                    val denom = (n - 1).toFloat()
                    for (i in 0 until n) {
                        val x = (i / denom) * w
                        val y = yFor(dbValues[i])
                        if (i == 0) {
                            linePath.moveTo(x, y)
                            if (drawFill) { fillPath.moveTo(x, zeroY); fillPath.lineTo(x, y) }
                        } else {
                            linePath.lineTo(x, y)
                            if (drawFill) fillPath.lineTo(x, y)
                        }
                    }
                    if (drawFill) {
                        fillPath.lineTo(w, zeroY)
                        fillPath.close()
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(listOf(color.copy(alpha = 0.26f), color.copy(alpha = 0.02f)))
                        )
                    }
                    drawPath(
                        path = linePath,
                        color = color,
                        style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                fun drawPointList(points: List<Pair<Float, Float>>, color: Color, drawFill: Boolean) {
                    if (points.size < 2) return
                    linePath.reset()
                    fillPath.reset()
                    val zeroY = yFor(0f)
                    points.forEachIndexed { idx, (freq, db) ->
                        val x = xFor(freq)
                        val y = yFor(db)
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            if (drawFill) { fillPath.moveTo(x, zeroY); fillPath.lineTo(x, y) }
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
                            brush = Brush.verticalGradient(listOf(color.copy(alpha = 0.26f), color.copy(alpha = 0.02f)))
                        )
                    }
                    drawPath(
                        path = linePath,
                        color = color,
                        style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                if (liveDraftConfig != null) {
                    PulsoCurveSampler.sampleDisplayCurveInto(liveDraftConfig, false, leftDbBuf, currentVolumeFraction = currentVolumeFraction)
                    drawDbBuffer(leftDbBuf, leftAccent, drawFill = true)
                    if (splitActive) {
                        PulsoCurveSampler.sampleDisplayCurveInto(liveDraftConfig, true, rightDbBuf, currentVolumeFraction = currentVolumeFraction)
                        drawDbBuffer(rightDbBuf, rightAccent, drawFill = false)
                    }
                } else {
                    drawPointList(curvePoints, leftAccent, drawFill = true)
                    if (splitActive) drawPointList(rightCurvePoints, rightAccent, drawFill = false)
                }

                if (!isBypassed && activeCfg.eqEnabled) {
                    if (activeCfg.peqMode) {
                        activePeqBands.forEachIndexed { idx, band ->
                            val cx = xFor(band.frequencyHz)
                            val cy = yFor(band.gainDb)
                            val isDragging = idx == draggingNodeIdx
                            val isSelected = idx == selectedPeqBandIndex
                            if (isDragging || isSelected) {
                                drawCircle(
                                    color = leftAccent.copy(alpha = if (isDragging) 0.30f else 0.18f),
                                    radius = if (isDragging) 18f else 12f,
                                    center = Offset(cx, cy)
                                )
                            }
                            drawCircle(
                                color = when {
                                    isDragging -> Color.White
                                    isSelected && band.enabled -> Color.White
                                    band.enabled -> leftAccent
                                    else -> Color.White.copy(alpha = 0.30f)
                                },
                                radius = when {
                                    isDragging -> 7.5f
                                    isSelected -> 6.0f
                                    else -> 4.5f
                                },
                                center = Offset(cx, cy)
                            )
                            if (band.enabled || isSelected || isDragging) {
                                drawCircle(
                                    color = if (isSelected || isDragging) leftAccent else Color.Black,
                                    radius = if (isDragging) 3.4f else 2.2f,
                                    center = Offset(cx, cy)
                                )
                            }
                        }
                    } else {
                        val freqs = GeqPresets.frequenciesFor(activeCfg.safeBandCount)
                        freqs.forEachIndexed { idx, freq ->
                            val gain = activeCfg.bandLevels.getOrElse(idx) { 0f }
                            drawCircle(leftAccent.copy(alpha = 0.90f), radius = 3.5f, center = Offset(xFor(freq), yFor(gain)))
                        }
                    }
                }
            }

            if (activeCfg.peqMode && !isBypassed && activeCfg.eqEnabled && onPeqBandCommit != null) {
                PeqGraphInteractionOverlay(
                    bands = activePeqBands,
                    accentColor = leftAccent,
                    onSelectBand = { onSelectPeqBand?.invoke(it) },
                    onPreviewBand = { idx, b -> onPeqBandPreview?.invoke(idx, b) },
                    onCommitBand = onPeqBandCommit,
                    onDragStateChange = { onPeqDragStateChange?.invoke(it) },
                    onActiveDragIndexChange = { draggingNodeIdx = it }
                )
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

/** Leaf composable collecting FFT bins so 20–50 Hz updates never recompose parent screens. */
@Composable
private fun SpectrumUnderlay(
    spectrumBinsFlow: StateFlow<FloatArray>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val spectrumBins by spectrumBinsFlow.collectAsState()
    Canvas(modifier = modifier) {
        if (spectrumBins.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val n = spectrumBins.size
        val slotW = w / n.toFloat()
        val barW = (slotW * 0.68f).coerceAtLeast(2f)
        val gap = (slotW - barW) * 0.5f
        for (i in 0 until n) {
            val mag = spectrumBins[i].coerceIn(0f, 1f)
            if (mag <= 0.02f) continue
            val bh = mag * h * 0.80f
            drawRoundRect(
                color = accent.copy(alpha = 0.08f + mag * 0.09f),
                topLeft = Offset(i * slotW + gap, h - bh),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW * 0.4f, barW * 0.4f)
            )
        }
    }
}

@Composable
private fun ChannelLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(label, style = TabularTelemetry.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), color = color)
    }
}
