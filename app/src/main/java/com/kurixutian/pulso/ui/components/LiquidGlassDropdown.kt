package com.kurixutian.pulso.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.kurixutian.pulso.ui.theme.PulsoMotion
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class GlassDropdownOption(
    val label: String,
    val selected: Boolean = false,
    val subtitle: String? = null,
    val sectionHeader: String? = null,
    val onDelete: (() -> Unit)? = null,
    val onClick: () -> Unit
)

data class GlassDropdownRequest(
    val anchorInRoot: Rect,
    val title: String,
    val accent: Color,
    val options: List<GlassDropdownOption>
)

val LocalGlassDropdownController = staticCompositionLocalOf<((GlassDropdownRequest?) -> Unit)?> { null }

/**
 * Trigger pill styled with real Kyant0 Liquid Glass that opens an in-window
 * refracting dropdown card via [LocalGlassDropdownController] (never an opaque M3 Popup).
 */
@Composable
fun LabeledGlassDropdown(
    label: String,
    value: String,
    accent: Color,
    options: List<GlassDropdownOption>,
    modifier: Modifier = Modifier
) {
    val showDropdown = LocalGlassDropdownController.current
    var anchorRect by remember { mutableStateOf(Rect.Zero) }
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .onGloballyPositioned { anchorRect = it.boundsInRoot() }
            .pulsoTonalControl(shape = shape, fillAlpha = 0.065f, borderAlpha = 0.10f)
            .clickable(enabled = showDropdown != null) {
                showDropdown?.invoke(GlassDropdownRequest(anchorRect, label, accent, options))
            }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            color = Color.White.copy(alpha = 0.56f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = value,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = PulsoIcons.ExpandMore,
                contentDescription = "Open $label options",
                tint = accent.copy(alpha = 0.85f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/**
 * In-window Kyant0 Liquid Glass dropdown menu overlay placed as a sibling over
 * [backdrop] (`navigationBackdrop`) so it refracts live cards & aurora behind it.
 */
@Composable
fun LiquidGlassDropdownOverlay(
    request: GlassDropdownRequest,
    backdrop: Backdrop,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val progress = remember { Animatable(0f) }
    var dismissing by remember { mutableStateOf(false) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    var menuSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(request) {
        progress.snapTo(0f)
        progress.animateTo(1f, PulsoMotion.SnappySpring)
    }

    fun dismissAnimated(after: (() -> Unit)? = null) {
        if (dismissing) return
        dismissing = true
        scope.launch {
            progress.animateTo(0f, tween(120))
            onDismiss()
            after?.invoke()
        }
    }

    BackHandler { dismissAnimated() }

    val edgePx = with(density) { 12.dp.roundToPx() }
    val gapPx = with(density) { 6.dp.roundToPx() }
    val targetOffset = if (containerSize.width > 0 && menuSize.width > 0) {
        val anchor = request.anchorInRoot
        val rawX = (anchor.left - overlayOrigin.x).roundToInt()
        val maxX = (containerSize.width - menuSize.width - edgePx).coerceAtLeast(edgePx)
        val x = rawX.coerceIn(edgePx, maxX)
        val belowY = (anchor.bottom - overlayOrigin.y + gapPx).roundToInt()
        val y = if (belowY + menuSize.height + edgePx > containerSize.height) {
            (anchor.top - overlayOrigin.y - menuSize.height - gapPx).roundToInt().coerceAtLeast(edgePx)
        } else {
            belowY
        }
        IntOffset(x, y)
    } else {
        IntOffset(edgePx, edgePx)
    }

    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(45f)
            .onSizeChanged { containerSize = it }
            .onGloballyPositioned { overlayOrigin = it.positionInRoot() }
            .background(Color.Black.copy(alpha = 0.28f * progress.value.coerceIn(0f, 1f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { dismissAnimated() }
            )
    ) {
        CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdrop) {
            Column(
                modifier = Modifier
                    .offset { targetOffset }
                    .onSizeChanged { menuSize = it }
                    .graphicsLayer {
                        val p = progress.value.coerceIn(0f, 1f)
                        val s = lerp(0.92f, 1f, p)
                        scaleX = s
                        scaleY = s
                        alpha = p
                    }
                    .widthIn(min = 196.dp, max = 264.dp)
                    .liquidGlassChrome(
                        backdrop = backdrop,
                        shape = shape,
                        fallbackShape = shape,
                        frostPercentFloor = 24,
                        edgeOptics = true
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = request.title.uppercase(),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.48f),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    request.options.forEach { option ->
                        option.sectionHeader?.let { header ->
                            Text(
                                text = header.uppercase(),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = request.accent.copy(alpha = 0.78f),
                                modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (option.selected) request.accent.copy(alpha = 0.16f) else Color.Transparent)
                                .clickable { dismissAnimated(option.onClick) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.label,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (option.selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (option.selected) request.accent else Color.White.copy(alpha = 0.90f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                option.subtitle?.let { sub ->
                                    Text(
                                        text = sub,
                                        fontSize = 10.sp,
                                        color = Color.White.copy(alpha = 0.56f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (option.selected) {
                                Icon(
                                    imageVector = PulsoIcons.CheckCircle,
                                    contentDescription = null,
                                    tint = request.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            option.onDelete?.let { deleteAction ->
                                IconButton(
                                    onClick = { dismissAnimated(deleteAction) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = PulsoIcons.Delete,
                                        contentDescription = "Delete ${option.label}",
                                        tint = Color.White.copy(alpha = 0.60f),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
