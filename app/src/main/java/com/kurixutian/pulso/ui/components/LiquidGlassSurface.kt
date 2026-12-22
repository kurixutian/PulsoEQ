package com.kurixutian.pulso.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.kurixutian.pulso.ui.theme.PulsoMotion
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur as backdropBlur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.shapes.Capsule
import kotlinx.coroutines.launch

data class LiquidGlassTuning(
    val refractionPercent: Int = 65,
    val frostPercent: Int = 35,
    val chromaticAberrationEnabled: Boolean = false
)

val LocalLiquidGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }
val LocalLiquidGlassEnabled = staticCompositionLocalOf { true }
val LocalLiquidGlassTuning = staticCompositionLocalOf { LiquidGlassTuning() }
val LocalSeamlessBorders = staticCompositionLocalOf { true }

/** In-window modal overlay so Kyant0 `drawBackdrop` refracts the sharp app layer behind it. */
@Composable
fun LiquidGlassModal(
    onDismissRequest: () -> Unit,
    scrimAlpha: Float = 0.58f,
    content: @Composable BoxScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var dismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { progress.animateTo(1f, PulsoMotion.SnappySpring) }

    fun dismissAnimated() {
        if (dismissing) return
        dismissing = true
        scope.launch { progress.animateTo(0f, tween(140)); onDismissRequest() }
    }

    BackHandler(onBack = ::dismissAnimated)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(50f)
            .background(Color.Black.copy(alpha = scrimAlpha * progress.value.coerceIn(0f, 1f)))
            .clickable(remember { MutableInteractionSource() }, null, onClick = ::dismissAnimated)
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val p = progress.value
                val s = lerp(0.90f, 1f, p)
                scaleX = s; scaleY = s; alpha = p.coerceIn(0f, 1f)
            },
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

fun BackdropEffectScope.liquidGlassEffects(
    blurRadius: Dp = 8.dp,
    refractionHeight: Dp = 18.dp,
    refractionAmount: Dp = 38.dp,
    depthEffect: Boolean = true,
    chromaticAberration: Boolean = false
) {
    vibrancy()
    if (blurRadius > 0.dp) backdropBlur(blurRadius.toPx())
    if (refractionAmount > 0.dp && refractionHeight > 0.dp) {
        lens(
            refractionHeight = refractionHeight.toPx(),
            refractionAmount = refractionAmount.toPx(),
            depthEffect = depthEffect,
            chromaticAberration = chromaticAberration
        )
    }
}

fun BackdropEffectScope.liquidGlassEffects(
    tuning: LiquidGlassTuning,
    scale: Float = 1f,
    frostPercentFloor: Int? = null,
    edgeOptics: Boolean = true
) {
    val safeScale = scale.coerceIn(0.1f, 1.2f)
    val refrScale = (tuning.refractionPercent.coerceIn(0, 100) / 100f) * safeScale
    val frostFrac = (
        frostPercentFloor?.let { floor -> maxOf(tuning.frostPercent.coerceIn(0, 100), floor) }
            ?: tuning.frostPercent
        ).coerceIn(0, 100) / 100f
    val maxHeight = if (edgeOptics) 22.dp else 0.dp
    val maxAmount = if (edgeOptics) 48.dp else 0.dp
    liquidGlassEffects(
        blurRadius = (frostFrac * 16f * safeScale).dp,
        refractionHeight = maxHeight * refrScale,
        refractionAmount = maxAmount * refrScale,
        depthEffect = edgeOptics && refrScale > 0.1f,
        chromaticAberration = tuning.chromaticAberrationEnabled && edgeOptics && refrScale > 0.1f
    )
}

/**
 * Real Kyant0 Liquid Glass refraction sized cleanly for `40dp` circular header buttons
 * so the buttons visibly refract live moving plasma waves behind them without rim distortion.
 */
@Composable
fun Modifier.liquidGlassButton(
    backdrop: Backdrop,
    shape: Shape = CircleShape,
    glassEnabled: Boolean = LocalLiquidGlassEnabled.current
): Modifier {
    val tuning = LocalLiquidGlassTuning.current
    val seamless = LocalSeamlessBorders.current
    val frostFrac = tuning.frostPercent.coerceIn(0, 100) / 100f
    val buttonTint = Color(0xFF0A0D14).copy(alpha = 0.06f + frostFrac * 0.08f)
    val buttonScale = if (seamless) 0.68f else 0.55f

    return if (glassEnabled) {
        if (seamless) {
            this.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                highlight = { null },
                effects = { liquidGlassEffects(tuning, scale = buttonScale, edgeOptics = true) },
                onDrawSurface = { drawRect(buttonTint) }
            )
        } else {
            this.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = { liquidGlassEffects(tuning, scale = buttonScale, edgeOptics = true) },
                onDrawSurface = { drawRect(buttonTint) }
            )
        }
    } else {
        this
            .clip(shape)
            .background(Color(0xFF161A24))
            .border(0.6.dp, Color.White.copy(alpha = 0.14f), shape)
    }
}

@Composable
fun Modifier.liquidGlassChrome(
    backdrop: Backdrop,
    shape: Shape = Capsule(),
    fallbackShape: Shape = CircleShape,
    glassEnabled: Boolean = LocalLiquidGlassEnabled.current,
    frostPercentFloor: Int? = null,
    edgeOptics: Boolean = true
): Modifier {
    val tuning = LocalLiquidGlassTuning.current
    val seamless = LocalSeamlessBorders.current
    val frostFrac = tuning.frostPercent.coerceIn(0, 100) / 100f
    val surfaceAlpha = if (seamless) 0.10f + frostFrac * 0.10f else 0.06f + frostFrac * 0.08f

    return if (glassEnabled) {
        if (seamless) {
            this.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                highlight = { null },
                effects = { liquidGlassEffects(tuning, 1f, frostPercentFloor, edgeOptics) },
                onDrawSurface = { drawRect(Color(0xFF080B12).copy(alpha = surfaceAlpha)) }
            )
        } else {
            this.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = { liquidGlassEffects(tuning, 1f, frostPercentFloor, edgeOptics) },
                onDrawSurface = { drawRect(Color(0xFF0C101A).copy(alpha = surfaceAlpha)) }
            )
        }
    } else {
        val base = this.clip(fallbackShape).background(Color(0xFF12151E))
        if (seamless) base else base.border(0.5.dp, Color.White.copy(alpha = 0.12f), fallbackShape)
    }
}

@Composable
fun Modifier.liquidGlassSurface(
    shape: Shape = RoundedCornerShape(24.dp),
    subtle: Boolean = false,
    modalTintAlpha: Float = 0f
): Modifier {
    val backdrop = LocalLiquidGlassBackdrop.current
    val glassEnabled = LocalLiquidGlassEnabled.current
    val tuning = LocalLiquidGlassTuning.current
    val seamless = LocalSeamlessBorders.current
    val effectScale = when { !subtle -> 1f; seamless -> 0.68f; else -> 0.45f }
    val surfaceTint = if (seamless) {
        Color(0xFF0A0C12).copy(alpha = if (subtle) 0.24f else 0.20f)
    } else {
        Color.White.copy(alpha = if (subtle) 0.06f else 0.08f)
    }
    val cardEdgeOptics = true

    return if (glassEnabled && backdrop != null) {
        if (seamless) {
            this.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                highlight = { null },
                effects = { liquidGlassEffects(tuning, effectScale, edgeOptics = cardEdgeOptics) },
                onDrawSurface = {
                    if (modalTintAlpha > 0f) drawRect(Color.Black.copy(alpha = modalTintAlpha.coerceIn(0f, 0.9f)))
                    drawRect(surfaceTint)
                }
            )
        } else {
            this.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = { liquidGlassEffects(tuning, effectScale, edgeOptics = cardEdgeOptics) },
                onDrawSurface = {
                    if (modalTintAlpha > 0f) drawRect(Color.Black.copy(alpha = modalTintAlpha.coerceIn(0f, 0.9f)))
                    drawRect(surfaceTint)
                }
            )
        }
    } else {
        // Matte flat AMOLED surface when Liquid Glass is disabled.
        val flatColor = if (subtle) Color(0xFF0C0F16) else Color(0xFF12151E)
        val base = this.clip(shape).background(flatColor)
        if (seamless || subtle) base else base.border(0.5.dp, Color.White.copy(alpha = 0.10f), shape)
    }
}

@Composable
fun Modifier.liquidGlassBorder(
    width: Dp = 0.5.dp,
    color: Color = Color.White.copy(alpha = 0.10f),
    shape: Shape = RoundedCornerShape(16.dp)
): Modifier = if (LocalSeamlessBorders.current) this else this.border(width, color, shape)
