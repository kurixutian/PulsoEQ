package com.kurixutian.pulso.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.ui.theme.LocalAppUiFontFamily
import kotlin.math.abs
import kotlin.math.roundToInt

/** Sleek Himig-style compact capsule switch (`44dp × 24dp`, 48dp touch area). */
@Composable
fun PulsoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val density = LocalDensity.current
    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "pulsoSwitchThumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.14f),
        animationSpec = tween(200),
        label = "pulsoSwitchTrack"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) Color.White else Color.White.copy(alpha = 0.78f),
        animationSpec = tween(200),
        label = "pulsoSwitchThumbColor"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.40f)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onValueChange = onCheckedChange
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.width(44.dp).height(24.dp).clip(CircleShape).background(trackColor).liquidGlassBorder(0.5.dp, Color.White.copy(alpha = if (checked) 0.30f else 0.14f), CircleShape), contentAlignment = Alignment.CenterStart) {
            Box(modifier = Modifier.offset { IntOffset(with(density) { (3.dp + 20.dp * thumbProgress.coerceIn(0f, 1f)).roundToPx() }, 0) }.size(18.dp).shadow(if (checked) 3.dp else 1.dp, CircleShape).clip(CircleShape).background(thumbColor))
        }
    }
}

/**
 * Sleek Himig-style horizontal slider: slim `3.5dp` track (expands to `6dp` on drag),
 * small crisp `14dp` white thumb (expands to `18dp` on drag), zero M3 stop dots.
 */
@Composable
fun PulsoSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    var barWidthPx by remember { mutableFloatStateOf(0f) }
    var draftValue by remember { mutableFloatStateOf(value.coerceIn(valueRange.start, valueRange.endInclusive)) }

    LaunchedEffect(value, valueRange) {
        if (!isDragging) draftValue = value.coerceIn(valueRange.start, valueRange.endInclusive)
    }

    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val latestRange by rememberUpdatedState(valueRange)

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val rawFraction = ((draftValue - valueRange.start) / span).coerceIn(0f, 1f)
    val fraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = if (isDragging) snap() else spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
        label = "pulsoSliderFraction"
    )
    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 6.dp else 3.5.dp,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
        label = "pulsoSliderTrackH"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (isDragging) 18.dp else 14.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "pulsoSliderThumbSize"
    )

    fun dispatch(x: Float) {
        if (!enabled || barWidthPx <= 0f) return
        val r = latestRange
        val s = (r.endInclusive - r.start).coerceAtLeast(0.0001f)
        val f = (x / barWidthPx).coerceIn(0f, 1f)
        val next = (r.start + f * s).coerceIn(r.start, r.endInclusive)
        if (abs(next - draftValue) > 0.0001f) {
            draftValue = next
            latestOnValueChange(next)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .alpha(if (enabled) 1f else 0.42f)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(draftValue, valueRange)
                if (enabled) setProgress { target ->
                    val clamped = target.coerceIn(valueRange.start, valueRange.endInclusive)
                    draftValue = clamped
                    latestOnValueChange(clamped)
                    latestOnFinished?.invoke()
                    true
                }
            }
            .onGloballyPositioned { barWidthPx = it.size.width.toFloat() }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downTimeMs = System.currentTimeMillis()
                    val slop = viewConfiguration.touchSlop
                    var dragging = false
                    var dx = 0f; var dy = 0f; var last = down
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            val totalMoved = (change.position - down.position).getDistance()
                            val elapsed = System.currentTimeMillis() - downTimeMs
                            if (!dragging && !change.isConsumed && totalMoved < slop && elapsed < 220L) {
                                dispatch(change.position.x)
                                latestOnFinished?.invoke()
                            }
                            break
                        }
                        if (change.isConsumed) break
                        val d = change.position - last.position
                        last = change
                        if (!dragging) {
                            dx += d.x; dy += d.y
                            // Yield immediately to vertical scroll so accidental swipes never change slider values.
                            if (abs(dy) > slop && abs(dy) >= abs(dx)) break
                            if (abs(dx) > slop && abs(dx) > abs(dy) * 1.5f) {
                                dragging = true; isDragging = true; change.consume(); dispatch(change.position.x)
                            }
                        } else {
                            change.consume(); dispatch(change.position.x)
                        }
                    }
                    if (dragging) {
                        isDragging = false
                        latestOnFinished?.invoke()
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(trackHeight).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)))
        Box(modifier = Modifier.fillMaxWidth(fraction = fraction.coerceIn(0.004f, 1f)).height(trackHeight).clip(CircleShape).background(accentColor.copy(alpha = 0.90f)))
        val thumbPx = with(density) { thumbSize.toPx() }
        val offsetX = ((barWidthPx - thumbPx).coerceAtLeast(0f) * fraction).roundToInt()
        Box(modifier = Modifier.offset { IntOffset(offsetX, 0) }.size(thumbSize).shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White))
    }
}

/** Cohesive AMOLED teal/slate pill button replacing clunky violet M3 buttons. */
@Composable
fun PulsoPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = false,
    enabled: Boolean = true,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val bg = if (filled) accentColor.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f)
    val fg = if (filled) accentColor else Color.White.copy(alpha = 0.88f)
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .alpha(if (enabled) 1f else 0.42f)
            .clip(CircleShape)
            .background(bg)
            .liquidGlassBorder(0.5.dp, if (filled) accentColor.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.10f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Text(
                text = text,
                fontFamily = LocalAppUiFontFamily.current,
                fontSize = 12.5.sp,
                fontWeight = if (filled) FontWeight.Bold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Sleek borderless/hairline dark pill search input matching Himig. */
@Composable
fun PulsoSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val subtle = Color.White.copy(alpha = 0.48f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .liquidGlassBorder(0.5.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(PulsoIcons.Search, contentDescription = null, tint = subtle, modifier = Modifier.size(17.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(placeholder, fontFamily = LocalAppUiFontFamily.current, fontSize = 13.sp, color = subtle)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = LocalAppUiFontFamily.current,
                    fontSize = 13.sp,
                    color = Color.White
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                imageVector = PulsoIcons.Close,
                contentDescription = "Clear",
                tint = subtle,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onValueChange("") }
            )
        }
    }
}
