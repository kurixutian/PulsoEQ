package com.kurixutian.pulso.ui.components

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.engine.math.PeqBand
import com.kurixutian.pulso.engine.math.PeqGraphMath
import com.kurixutian.pulso.ui.theme.TabularTelemetry
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val DOUBLE_TAP_WINDOW_MS = 280L

/**
 * Scroll-safe direct-touch node overlay for PEQ mode inside [FrequencyResponseGraph].
 * Yields immediately when `ACTION_DOWN` misses all band nodes (`28.dp` radius) so vertical
 * page scrolling is never hijacked.
 */
@Composable
internal fun PeqGraphInteractionOverlay(
    bands: List<PeqBand>,
    accentColor: Color,
    onSelectBand: (Int) -> Unit,
    onPreviewBand: (Int, PeqBand) -> Unit,
    onCommitBand: (Int, PeqBand) -> Unit,
    onDragStateChange: (Boolean) -> Unit,
    onActiveDragIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val hitRadiusPx = remember(density) { with(density) { 28.dp.toPx() } }

    val latestBands by rememberUpdatedState(bands)
    val latestSelect by rememberUpdatedState(onSelectBand)
    val latestPreview by rememberUpdatedState(onPreviewBand)
    val latestCommit by rememberUpdatedState(onCommitBand)
    val latestDragState by rememberUpdatedState(onDragStateChange)
    val latestActiveIdx by rememberUpdatedState(onActiveDragIndexChange)

    var draggingIndex by remember { mutableIntStateOf(-1) }
    var draggingBand by remember { mutableStateOf<PeqBand?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(hitRadiusPx, touchSlop) {
                var lastTapTimeMs = 0L
                var lastTapIdx = -1
                var lastTapPos = Offset.Zero

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    if (w <= 0f || h <= 0f) return@awaitEachGesture

                    val curBands = latestBands
                    val coords = curBands.map { band ->
                        PeqGraphMath.freqToNormX(band.frequencyHz) * w to
                            PeqGraphMath.dbToNormY(band.gainDb) * h
                    }
                    val hitIdx = PeqGraphMath.findNearestPeqNode(
                        down.position.x,
                        down.position.y,
                        coords,
                        hitRadiusPx
                    )
                    // Miss all nodes: yield immediately without consuming so verticalScroll works cleanly.
                    if (hitIdx < 0 || hitIdx !in curBands.indices) return@awaitEachGesture

                    val startBand = curBands[hitIdx]
                    down.consume()
                    val now = SystemClock.uptimeMillis()
                    val isDoubleTap = hitIdx == lastTapIdx &&
                        (now - lastTapTimeMs) <= DOUBLE_TAP_WINDOW_MS &&
                        hypot(down.position.x - lastTapPos.x, down.position.y - lastTapPos.y) <= touchSlop

                    if (isDoubleTap) {
                        lastTapTimeMs = 0L
                        lastTapIdx = -1
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestSelect(hitIdx)
                        if (startBand.type.usesGainDb) {
                            latestCommit(hitIdx, startBand.copy(gainDb = 0f))
                        }
                        // Drain remaining events until finger lifts.
                        while (true) {
                            val ev = awaitPointerEvent()
                            if (ev.changes.none { it.pressed }) break
                        }
                        return@awaitEachGesture
                    }

                    latestSelect(hitIdx)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                    var movedBeyondSlop = false
                    var latestUpdated = startBand
                    var notifiedDragging = false

                    fun updateFromPosition(pos: Offset) {
                        val nextFreq = PeqGraphMath.normXToFreq(pos.x / w).roundToInt().toFloat()
                        val nextGain = if (startBand.type.usesGainDb) {
                            PeqGraphMath.normYToDb(pos.y / h)
                        } else startBand.gainDb
                        val updated = startBand.copy(
                            frequencyHz = nextFreq,
                            gainDb = nextGain,
                            enabled = true
                        )
                        latestUpdated = updated
                        draggingIndex = hitIdx
                        draggingBand = updated
                        latestPreview(hitIdx, updated)
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!change.pressed) break
                            val dist = hypot(
                                change.position.x - down.position.x,
                                change.position.y - down.position.y
                            )
                            if (!movedBeyondSlop && dist > touchSlop) {
                                movedBeyondSlop = true
                                notifiedDragging = true
                                latestDragState(true)
                                latestActiveIdx(hitIdx)
                            }
                            if (movedBeyondSlop) {
                                change.consume()
                                updateFromPosition(change.position)
                            }
                        }
                    } finally {
                        draggingIndex = -1
                        draggingBand = null
                        if (notifiedDragging) {
                            latestActiveIdx(-1)
                            latestDragState(false)
                        }
                    }

                    if (movedBeyondSlop) {
                        lastTapTimeMs = 0L
                        lastTapIdx = -1
                        latestCommit(hitIdx, latestUpdated)
                    } else {
                        lastTapTimeMs = now
                        lastTapIdx = hitIdx
                        lastTapPos = down.position
                    }
                }
            }
    ) {
        val active = draggingBand
        if (draggingIndex >= 0 && active != null) {
            val gainPart = if (active.type.usesGainDb) {
                String.format(Locale.US, " · %+.1f dB", active.gainDb)
            } else ""
            val hudText = "B${draggingIndex + 1} · ${PeqGraphMath.formatFreqLabel(active.frequencyHz)}$gainPart · Q ${
                String.format(Locale.US, "%.2f", active.q)
            }"
            val pillShape = RoundedCornerShape(999.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 4.dp, top = 4.dp)
                    .clip(pillShape)
                    .background(Color(0xFF0A0C12).copy(alpha = 0.88f))
                    .border(0.75.dp, accentColor.copy(alpha = 0.65f), pillShape)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = hudText,
                    style = TabularTelemetry.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    }
}
