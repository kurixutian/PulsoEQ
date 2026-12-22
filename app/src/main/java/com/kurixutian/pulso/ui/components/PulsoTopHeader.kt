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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.kurixutian.pulso.ui.theme.PulsoAccentGreen
import com.kurixutian.pulso.ui.theme.PulsoWarningDark
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.shapes.Capsule

/**
 * Top header with REAL Kyant0 Liquid Glass refraction on BOTH the header surface
 * and its circular action buttons (`Signal Path` & `Power`), across all 3 styles.
 */
@Composable
fun PulsoTopHeader(
    title: String,
    headerStyle: HeaderStyle,
    runtime: PulsoRuntimeSnapshot,
    masterEnabled: Boolean,
    navigationBackdrop: Backdrop,
    onOpenSignalPath: () -> Unit,
    onToggleMaster: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val glassEnabled = LocalLiquidGlassEnabled.current
    val glassTuning = LocalLiquidGlassTuning.current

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
        else -> Color.White.copy(alpha = 0.60f)
    }

    val containerMod = when (headerStyle) {
        HeaderStyle.PROGRESSIVE_BLUR -> {
            val curvedBottom = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
            Modifier
                .fillMaxWidth()
                .then(
                    if (glassEnabled) {
                        Modifier.drawBackdrop(
                            backdrop = navigationBackdrop,
                            shape = { curvedBottom },
                            highlight = { null },
                            effects = {
                                liquidGlassEffects(
                                    tuning = glassTuning,
                                    scale = 0.90f,
                                    frostPercentFloor = 22,
                                    edgeOptics = true
                                )
                            },
                            onDrawSurface = {
                                drawRect(
                                    Brush.verticalGradient(
                                        0.0f to Color(0xFF04060B).copy(alpha = 0.72f),
                                        0.62f to Color(0xFF080B14).copy(alpha = 0.36f),
                                        1.0f to Color(0xFF0B0F1A).copy(alpha = 0.12f)
                                    )
                                )
                            }
                        )
                    } else Modifier.background(Color(0xFF07090F))
                )
                .statusBarsPadding()
                .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 14.dp)
        }

        HeaderStyle.FULL_WIDTH -> Modifier
            .fillMaxWidth()
            .then(
                if (glassEnabled) {
                    Modifier.drawBackdrop(
                        backdrop = navigationBackdrop,
                        shape = { RoundedCornerShape(0.dp) },
                        highlight = { null },
                        effects = {
                            liquidGlassEffects(
                                tuning = glassTuning,
                                scale = 0.95f,
                                frostPercentFloor = 28,
                                edgeOptics = true
                            )
                        },
                        onDrawSurface = { drawRect(Color(0xFF060911).copy(alpha = 0.44f)) }
                    )
                } else Modifier.background(Color(0xFF0A0C12))
            )
            .drawBehind {
                val h = 0.5.dp.toPx()
                drawRect(Color.White.copy(alpha = 0.10f), Offset(0f, size.height - h), Size(size.width, h))
            }
            .statusBarsPadding()
            .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 10.dp)

        HeaderStyle.FLOATING_GLASS -> Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .liquidGlassChrome(
                backdrop = navigationBackdrop,
                shape = Capsule(),
                frostPercentFloor = 24,
                edgeOptics = true
            )
            .padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
    }

    Row(
        modifier = modifier.then(containerMod),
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
            HeaderIconPill(
                icon = PulsoIcons.GraphicEq,
                tint = primary,
                contentDesc = "Open Pulso Signal Path",
                backdrop = navigationBackdrop,
                activeBg = primary.copy(alpha = 0.06f),
                onClick = onOpenSignalPath
            )
            HeaderIconPill(
                icon = PulsoIcons.Power,
                tint = powerTint,
                contentDesc = if (masterEnabled) "Disable EQ" else "Enable EQ",
                backdrop = navigationBackdrop,
                activeBg = powerTint.copy(alpha = 0.10f),
                onClick = onToggleMaster
            )
        }
    }
}

@Composable
private fun HeaderIconPill(
    icon: ImageVector,
    tint: Color,
    contentDesc: String,
    backdrop: Backdrop,
    activeBg: Color,
    onClick: () -> Unit
) {
    // Real Kyant0 Liquid Glass refraction on circular 40dp buttons inside 48dp touch area
    Box(
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = contentDesc }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .liquidGlassButton(backdrop = backdrop, shape = CircleShape)
                .clip(CircleShape)
                .background(activeBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        }
    }
}
