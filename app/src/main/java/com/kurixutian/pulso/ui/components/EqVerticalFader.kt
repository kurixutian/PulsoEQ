package com.kurixutian.pulso.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.ui.theme.LocalAppUiFontFamily
import com.kurixutian.pulso.ui.theme.TabularTelemetry
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun DspSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    Column(modifier = modifier.alpha(if (enabled) 1f else 0.44f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontFamily = LocalAppUiFontFamily.current,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = TabularTelemetry.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                color = accentColor
            )
        }
        PulsoSlider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            accentColor = accentColor
        )
    }
}

@Composable
fun EqVerticalFader(
    freqLabel: String,
    db: Float,
    compact: Boolean,
    enabled: Boolean,
    onDbChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    var trackHeightPx by remember { mutableFloatStateOf(0f) }

    val rawNormalized = ((db + 12f) / 24f).coerceIn(0f, 1f)
    val animatedNormalized by animateFloatAsState(
        targetValue = rawNormalized,
        animationSpec = if (isDragging) snap() else spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
        label = "eqFaderNorm"
    )
    val trackWidth by animateDpAsState(
        targetValue = if (isDragging) (if (compact) 5.dp else 6.dp) else (if (compact) 3.dp else 4.dp),
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
        label = "eqFaderTrackW"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (isDragging) (if (compact) 16.dp else 19.dp) else (if (compact) 13.dp else 15.dp),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "eqFaderThumb"
    )

    val subtleColor = MaterialTheme.colorScheme.onSurfaceVariant
    val thumbSizePx = with(density) { thumbSize.toPx() }
    fun dispatchY(pointerY: Float) {
        val usable = (trackHeightPx - thumbSizePx).coerceAtLeast(1f)
        val frac = 1f - ((pointerY - thumbSizePx * 0.5f) / usable).coerceIn(0f, 1f)
        val newDb = ((-12f + frac * 24f) * 2f).roundToInt() / 2f
        onDbChange(newDb.coerceIn(-12f, 12f))
    }

    Column(
        modifier = modifier.alpha(if (enabled) 1f else 0.40f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val displayDb = if (abs(db) < 0.05f) 0f else db
        Text(
            text = if (displayDb == 0f) "0" else String.format(Locale.US, "%+.0f", displayDb),
            style = TabularTelemetry.copy(fontSize = if (compact) 9.sp else 10.sp, fontWeight = FontWeight.Bold),
            color = if (displayDb != 0f) accentColor else subtleColor,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
                .onGloballyPositioned { trackHeightPx = it.size.height.toFloat() }
                .pointerInput(compact, enabled) {
                    if (!enabled) return@pointerInput
                    val touchSlop = viewConfiguration.touchSlop
                    val thumbHitRadiusPx = 22.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (trackHeightPx <= 0f) return@awaitEachGesture
                        val currentThumbY = (trackHeightPx - thumbSizePx).coerceAtLeast(0f) *
                            (1f - animatedNormalized) + thumbSizePx * 0.5f
                        val startedOnThumb = abs(down.position.y - currentThumbY) <= thumbHitRadiusPx

                        if (startedOnThumb) {
                            isDragging = true; down.consume()
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                change.consume(); dispatchY(change.position.y)
                            }
                            isDragging = false
                        } else {
                            var captured = false
                            val downTimeMs = System.currentTimeMillis()
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.isConsumed) break
                                if (!change.pressed) {
                                    if (!captured && (change.position - down.position).getDistance() <= touchSlop) dispatchY(change.position.y)
                                    break
                                }
                                val moved = (change.position - down.position).getDistance()
                                if (!captured) {
                                    if (moved > touchSlop) {
                                        if (System.currentTimeMillis() - downTimeMs >= 160L) {
                                            captured = true; isDragging = true; change.consume(); dispatchY(change.position.y)
                                        } else break
                                    }
                                } else {
                                    change.consume(); dispatchY(change.position.y)
                                }
                            }
                            isDragging = false
                        }
                    }
                },
            contentAlignment = Alignment.TopCenter
        ) {
            val usablePx = (trackHeightPx - thumbSizePx).coerceAtLeast(0f)
            val thumbOffsetY = (usablePx * (1f - animatedNormalized)).roundToInt()
            val centerY = trackHeightPx * 0.5f
            val thumbCenterY = thumbOffsetY + thumbSizePx * 0.5f

            Box(
                modifier = Modifier
                    .width(trackWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(if (compact) 8.dp else 10.dp)
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.24f))
            )
            if (trackHeightPx > 0f && abs(animatedNormalized - 0.5f) > 0.005f) {
                val topPx = minOf(centerY, thumbCenterY).roundToInt()
                val fillPx = abs(thumbCenterY - centerY).roundToInt().coerceAtLeast(1)
                Box(
                    modifier = Modifier
                        .offset { IntOffset(0, topPx) }
                        .width(trackWidth)
                        .height(with(density) { fillPx.toDp() })
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.90f))
                )
            }
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, thumbOffsetY) }
                    .size(thumbSize)
                    .shadow(3.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
        Text(
            text = freqLabel,
            style = TabularTelemetry.copy(fontSize = if (compact) 9.sp else 10.sp, fontWeight = FontWeight.Medium),
            color = subtleColor,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}
