package com.kurixutian.pulso.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.session.OutputRouteType
import com.kurixutian.pulso.session.PulsoRuntimeSnapshot
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.LocalAppUiFontFamily
import com.kurixutian.pulso.ui.theme.PulsoAccentGreen
import com.kurixutian.pulso.ui.theme.PulsoWarningDark

private const val FLOW_DURATION_MS = 9_000

@Composable
fun GlobalSignalPathSheet(
    runtime: PulsoRuntimeSnapshot,
    config: PulsoDspConfig,
    onDismissRequest: () -> Unit
) {
    val model = remember(runtime, config) { GlobalSignalPathModels.build(runtime, config) }
    val accent = when {
        model.isWarning -> PulsoWarningDark
        model.isActive -> MaterialTheme.colorScheme.primary
        else -> Color.White.copy(alpha = 0.72f)
    }
    val subtleColor = Color.White.copy(alpha = 0.72f)
    val stageFill = Color.White.copy(alpha = 0.07f)
    val stageBorder = Color.White.copy(alpha = 0.14f)

    val phaseState = if (model.isActive) {
        rememberInfiniteTransition(label = "globalSignalFlow").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(FLOW_DURATION_MS, easing = LinearEasing), RepeatMode.Restart),
            label = "globalSignalPhase"
        )
    } else {
        remember { mutableStateOf(-1f) }
    }

    val outIcon = when (runtime.activeOutput.routeType) {
        OutputRouteType.USB_DAC -> PulsoIcons.Usb
        OutputRouteType.BLUETOOTH -> PulsoIcons.BluetoothAudio
        OutputRouteType.WIRED -> PulsoIcons.Headphones
        OutputRouteType.SPEAKER -> PulsoIcons.Speaker
    }

    val cardCoords = remember { arrayOfNulls<LayoutCoordinates>(4) }
    val containerCoord = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var cardBounds by remember { mutableStateOf<List<Rect>>(emptyList()) }
    fun refreshBounds() {
        val parent = containerCoord[0] ?: return
        if (cardCoords.any { it == null }) return
        val rects = cardCoords.map { parent.localBoundingBoxOf(it!!, false) }
        if (rects != cardBounds) cardBounds = rects
    }
    val chain = rememberSignalPathChain(cardBounds)

    LiquidGlassModal(onDismissRequest = onDismissRequest) {
        val sheetShape = RoundedCornerShape(26.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .liquidGlassOverlaySurface(shape = sheetShape, modalTintAlpha = 0.55f)
                .liquidGlassBorder(0.5.dp, stageBorder, sheetShape)
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("PULSO SIGNAL PATH", style = EditorialMicroLabel, color = accent)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = model.headerTitle,
                        fontFamily = LocalAppUiFontFamily.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                model.isWarning -> PulsoWarningDark
                                model.isActive -> PulsoAccentGreen
                                else -> Color.White.copy(alpha = 0.35f)
                            }
                        )
                )
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(onClick = onDismissRequest, modifier = Modifier.size(48.dp)) {
                    Icon(PulsoIcons.Close, contentDescription = "Close", tint = subtleColor)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { containerCoord[0] = it; refreshBounds() }
                    .drawSignalFlowOverlay(
                        chain = chain,
                        animateFlow = model.isActive,
                        phaseProvider = { phaseState.value },
                        accent = accent
                    )
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SignalPathStageRow(model.stage1.title, model.stage1.primary, model.stage1.secondary, PulsoIcons.Apps, accent, Color.White, subtleColor, stageFill, stageBorder, true) {
                        cardCoords[0] = it; refreshBounds()
                    }
                    SignalPathStageRow(model.stage2.title, model.stage2.primary, model.stage2.secondary, PulsoIcons.Hub, accent, Color.White, subtleColor, stageFill, stageBorder, true) {
                        cardCoords[1] = it; refreshBounds()
                    }
                    SignalPathStageRow(model.stage3.title, model.stage3.primary, model.stage3.secondary, PulsoIcons.Memory, accent, Color.White, subtleColor, stageFill, stageBorder, true) {
                        cardCoords[2] = it; refreshBounds()
                    }
                    SignalPathStageRow(model.stage4.title, model.stage4.primary, model.stage4.secondary, outIcon, accent, Color.White, subtleColor, stageFill, stageBorder, false) {
                        cardCoords[3] = it; refreshBounds()
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismissRequest) {
                    Text("Close", fontFamily = LocalAppUiFontFamily.current, fontWeight = FontWeight.Bold, color = accent)
                }
            }
        }
    }
}
