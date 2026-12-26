package com.kurixutian.pulso.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.data.HeaderStyle
import com.kurixutian.pulso.session.PulsoRuntimeSnapshot
import com.kurixutian.pulso.ui.theme.EditorialHeadline
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.LocalAmoledPureBlack
import com.kurixutian.pulso.ui.theme.LocalBatterySaverEnabled
import com.kurixutian.pulso.ui.theme.PulsoAccentGreen
import com.kurixutian.pulso.ui.theme.PulsoWarningDark
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.shapes.Capsule

/**
 * Himig Wave 9C-matched top header: completely transparent at `scrollProgress == 0`,
 * smoothly fading glass in as content scrolls underneath with feathered `DstIn` mask
 * on `PROGRESSIVE_BLUR`, sharp hairline on `FULL_WIDTH`, and capsule on `FLOATING_GLASS`.
 */
@Composable
fun PulsoTopHeader(
    title: String,
    headerStyle: HeaderStyle,
    runtime: PulsoRuntimeSnapshot,
    masterEnabled: Boolean,
    navigationBackdrop: Backdrop,
    scrollProgress: Float = 0f,
    onOpenSignalPath: () -> Unit,
    onToggleMaster: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val glassEnabled = LocalLiquidGlassEnabled.current
    val glassTuning = LocalLiquidGlassTuning.current
    val amoledPureBlack = LocalAmoledPureBlack.current
    val batterySaver = LocalBatterySaverEnabled.current
    val effectiveBlur = PulsoGlassPolicy.allowBlur(glassEnabled, amoledPureBlack, batterySaver)
    val pureBlack = amoledPureBlack || batterySaver
    val progress = scrollProgress.coerceIn(0f, 1f)
    val showGlass = progress > 0.02f
    val scrimBase = if (pureBlack) Color.Black else Color(0xFF060911)

    val subtitleText = when {
        runtime.himigBypassActive -> "Bypassed · Himig Active"
        !runtime.isServiceRunning -> "Engine Stopped"
        !masterEnabled -> "Paused · Unity Bypass"
        else -> "${runtime.activeOutput.routeType.label} · ${runtime.activeOutput.displayName}"
    }
    val subtitleColor = when {
        runtime.himigBypassActive -> PulsoWarningDark
        runtime.isServiceRunning && masterEnabled -> PulsoAccentGreen
        else -> subtle
    }
    val powerTint = when {
        runtime.himigBypassActive -> PulsoWarningDark
        runtime.isServiceRunning && masterEnabled -> PulsoAccentGreen
        else -> Color.White.copy(alpha = 0.62f)
    }

    val floatingPad = if (headerStyle == HeaderStyle.FLOATING_GLASS) {
        Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)
    } else Modifier

    Box(modifier = modifier.fillMaxWidth().then(floatingPad)) {
        if (showGlass || headerStyle == HeaderStyle.FLOATING_GLASS) {
            val chromeAlpha = if (headerStyle == HeaderStyle.FLOATING_GLASS) progress.coerceAtLeast(0.85f) else progress
            when (headerStyle) {
                HeaderStyle.PROGRESSIVE_BLUR -> {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer {
                                alpha = chromeAlpha
                                compositingStrategy = CompositingStrategy.Offscreen
                            }
                            .then(
                                if (effectiveBlur) {
                                    Modifier.drawBackdrop(
                                        backdrop = navigationBackdrop,
                                        shape = { RoundedCornerShape(0.dp) },
                                        highlight = { null },
                                        effects = {
                                            liquidGlassEffects(glassTuning, scale = 0.90f, frostPercentFloor = 90, edgeOptics = false)
                                        },
                                        onDrawSurface = { drawRect(Color.Transparent) }
                                    )
                                } else Modifier
                            )
                            .background(
                                Brush.verticalGradient(
                                    0.0f to scrimBase.copy(alpha = (if (pureBlack) 0.94f else 0.72f) * chromeAlpha),
                                    0.55f to scrimBase.copy(alpha = (if (pureBlack) 0.72f else 0.42f) * chromeAlpha),
                                    1.0f to Color.Transparent
                                )
                            )
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0.0f to Color.Black,
                                        0.48f to Color.Black.copy(alpha = 0.88f),
                                        0.80f to Color.Black.copy(alpha = 0.40f),
                                        1.0f to Color.Transparent
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                    )
                }
                HeaderStyle.FULL_WIDTH -> {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = chromeAlpha }
                            .then(
                                if (effectiveBlur) {
                                    Modifier.drawBackdrop(
                                        backdrop = navigationBackdrop,
                                        shape = { RoundedCornerShape(0.dp) },
                                        highlight = { null },
                                        effects = {
                                            liquidGlassEffects(glassTuning, scale = 0.95f, frostPercentFloor = 28, edgeOptics = false)
                                        },
                                        onDrawSurface = { drawRect(scrimBase.copy(alpha = 0.48f)) }
                                    )
                                } else Modifier.background(scrimBase.copy(alpha = if (pureBlack) 0.94f else 0.88f))
                            )
                            .drawBehind {
                                val h = 0.75.dp.toPx()
                                drawRect(Color.White.copy(alpha = 0.12f), Offset(0f, size.height - h), Size(size.width, h))
                            }
                    )
                }
                HeaderStyle.FLOATING_GLASS -> {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .liquidGlassChrome(
                                backdrop = navigationBackdrop,
                                shape = Capsule(),
                                frostPercentFloor = 24,
                                edgeOptics = true
                            )
                    )
                }
            }
        }

        val contentPad = when (headerStyle) {
            HeaderStyle.FLOATING_GLASS -> Modifier.padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
            HeaderStyle.FULL_WIDTH -> Modifier.statusBarsPadding().padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 10.dp)
            HeaderStyle.PROGRESSIVE_BLUR -> Modifier.statusBarsPadding().padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 14.dp)
        }

        Row(
            modifier = Modifier.fillMaxWidth().then(contentPad),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(subtitleColor))
                    Text(
                        text = subtitleText.uppercase(),
                        style = EditorialMicroLabel.copy(fontSize = 10.sp),
                        color = subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = title,
                    style = EditorialHeadline,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeaderIconPill(PulsoIcons.GraphicEq, primary, "Open Pulso Signal Path", primary.copy(alpha = 0.08f), onOpenSignalPath)
                HeaderIconPill(PulsoIcons.Power, powerTint, if (masterEnabled) "Disable EQ" else "Enable EQ", powerTint.copy(alpha = 0.10f), onToggleMaster)
            }
        }
    }
}

@Composable
private fun HeaderIconPill(
    icon: ImageVector,
    tint: Color,
    contentDesc: String,
    activeBg: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier.size(48.dp).semantics { contentDescription = contentDesc }.clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.size(40.dp).pulsoTonalControl(shape = CircleShape, fillAlpha = 0.07f, borderAlpha = 0.10f).background(activeBg, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        }
    }
}
