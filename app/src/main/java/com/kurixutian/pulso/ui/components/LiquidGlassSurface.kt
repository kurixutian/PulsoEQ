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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import com.kurixutian.pulso.ui.theme.LocalAmoledPureBlack
import com.kurixutian.pulso.ui.theme.LocalBatterySaverEnabled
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
val LocalSeamlessBorders = staticCompositionLocalOf { false }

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
    val allowEdge = edgeOptics && safeScale >= 0.7f
    val maxHeight = if (allowEdge) 22.dp else 0.dp
    val maxAmount = if (allowEdge) 48.dp else 0.dp
    liquidGlassEffects(
        blurRadius = (frostFrac * 16f * safeScale).dp,
        refractionHeight = maxHeight * refrScale,
        refractionAmount = maxAmount * refrScale,
        depthEffect = allowEdge && refrScale > 0.1f,
        chromaticAberration = tuning.chromaticAberrationEnabled && allowEdge && refrScale > 0.1f
    )
}

/**
 * Tier 3 calm grounded content container (Himig Wave 9C `himigContentCard`):
 * ZERO `drawBackdrop`, ZERO refraction, ZERO RGB bleed.
 */
@Composable
fun Modifier.pulsoContentCard(
    shape: Shape = RoundedCornerShape(24.dp),
    opaque: Boolean = false,
    fillOverride: Color? = null,
    borderOverride: Color? = null
): Modifier {
    val isBorderless = LocalSeamlessBorders.current
    val amoledPureBlack = LocalAmoledPureBlack.current
    val batterySaver = LocalBatterySaverEnabled.current
    val spec = PulsoGlassPolicy.resolveContentCard(isBorderless, amoledPureBlack, batterySaver, opaque)
    val fill = fillOverride ?: Color(spec.fillArgb).copy(alpha = spec.fillAlpha)
    val base = this.clip(shape).background(fill, shape)
    return if (spec.borderWidthDp > 0f) {
        val rim = borderOverride ?: Color.White.copy(alpha = spec.borderAlpha)
        base.border(spec.borderWidthDp.dp, rim, shape)
    } else base
}

/** Inset hairline divider matching Himig Wave 9C `HimigRowDivider`. */
@Composable
fun PulsoRowDivider(
    modifier: Modifier = Modifier,
    horizontalInset: Dp = 0.dp
) {
    Box(
        modifier = modifier
            .padding(horizontal = horizontalInset)
            .fillMaxWidth()
            .height(PulsoGlassPolicy.DIVIDER_WIDTH_DP.dp)
            .background(Color.White.copy(alpha = PulsoGlassPolicy.DIVIDER_ALPHA))
    )
}

/**
 * Calm matte tonal control for grounded buttons, dropdown triggers, chips, and header circles:
 * ZERO `drawBackdrop`, ZERO lens distortion.
 */
@Composable
fun Modifier.pulsoTonalControl(
    shape: Shape = CircleShape,
    isPrimary: Boolean = false,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    fillAlpha: Float = PulsoGlassPolicy.TONAL_CONTROL_FILL_ALPHA,
    borderAlpha: Float = PulsoGlassPolicy.TONAL_CONTROL_BORDER_ALPHA
): Modifier {
    val isBorderless = LocalSeamlessBorders.current
    val amoledPureBlack = LocalAmoledPureBlack.current
    val batterySaver = LocalBatterySaverEnabled.current
    val spec = PulsoGlassPolicy.resolveTonalControl(
        isBorderless = isBorderless,
        isAmoledPureBlack = amoledPureBlack,
        batterySaverEnabled = batterySaver,
        isPrimary = isPrimary,
        fillAlphaOverride = fillAlpha,
        borderAlphaOverride = borderAlpha
    )
    val fill = if (isPrimary) primaryColor.copy(alpha = spec.fillAlpha) else Color(spec.fillArgb).copy(alpha = spec.fillAlpha)
    val base = this.clip(shape).background(fill, shape)
    return if (spec.borderWidthDp > 0f) {
        val rim = if (isPrimary) primaryColor.copy(alpha = spec.borderAlpha) else Color.White.copy(alpha = spec.borderAlpha)
        base.border(spec.borderWidthDp.dp, rim, shape)
    } else base
}

/** Tier 2 micro-blur control pill for overlays sitting over active graphs/artwork (zero edge optics). */
@Composable
fun Modifier.pulsoOverlayPill(
    shape: Shape = CircleShape
): Modifier {
    val backdrop = LocalLiquidGlassBackdrop.current
    val glassEnabled = LocalLiquidGlassEnabled.current
    val isBorderless = LocalSeamlessBorders.current
    val amoledPureBlack = LocalAmoledPureBlack.current
    val batterySaver = LocalBatterySaverEnabled.current
    val tuning = LocalLiquidGlassTuning.current
    val spec = PulsoGlassPolicy.resolveOverlayPill(isBorderless, amoledPureBlack, batterySaver)
    val fill = Color(spec.fillArgb).copy(alpha = spec.fillAlpha)
    val allowBlur = PulsoGlassPolicy.allowBlur(glassEnabled, amoledPureBlack, batterySaver) && backdrop != null
    val base = if (allowBlur) {
        this.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            highlight = { null },
            effects = { liquidGlassEffects(tuning, scale = spec.blurScale, edgeOptics = false) },
            onDrawSurface = { drawRect(fill) }
        )
    } else this.clip(shape).background(fill, shape)
    return if (spec.borderWidthDp > 0f) base.border(spec.borderWidthDp.dp, Color.White.copy(alpha = spec.borderAlpha), shape) else base
}

/** Floating glass bar chrome reserved EXCLUSIVELY for navbar, header chrome, modals & popup menus. */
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
    val amoledPureBlack = LocalAmoledPureBlack.current
    val batterySaver = LocalBatterySaverEnabled.current
    val effectiveBlur = PulsoGlassPolicy.allowBlur(glassEnabled, amoledPureBlack, batterySaver)
    val pureBlack = amoledPureBlack || batterySaver
    val frostFrac = tuning.frostPercent.coerceIn(0, 100) / 100f
    val surfaceAlpha = if (seamless) PulsoGlassPolicy.FLOATING_CHROME_ALPHA_DARK + frostFrac * 0.10f else 0.06f + frostFrac * 0.08f
    val tint = if (pureBlack) Color.Black else Color(0xFF0A0D16)

    return if (effectiveBlur) {
        if (seamless) {
            this.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                highlight = { null },
                effects = { liquidGlassEffects(tuning, 1f, frostPercentFloor, edgeOptics) },
                onDrawSurface = { drawRect(tint.copy(alpha = surfaceAlpha)) }
            )
        } else {
            this.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = { liquidGlassEffects(tuning, 1f, frostPercentFloor, edgeOptics) },
                onDrawSurface = { drawRect(tint.copy(alpha = surfaceAlpha)) }
            )
        }
    } else {
        val bg = if (pureBlack) Color.Black.copy(alpha = 0.96f) else Color(0xFF12151E).copy(alpha = 0.92f)
        val base = this.clip(fallbackShape).background(bg)
        if (seamless) base else base.border(0.75.dp, Color.White.copy(alpha = if (pureBlack) 0.14f else 0.10f), fallbackShape)
    }
}

/** Modal/sheet glass surface (reserved ONLY for floating overlays such as Signal Path & Save Preset). */
@Composable
fun Modifier.liquidGlassOverlaySurface(
    shape: Shape = RoundedCornerShape(24.dp),
    modalTintAlpha: Float = 0.55f
): Modifier {
    val backdrop = LocalLiquidGlassBackdrop.current
    val glassEnabled = LocalLiquidGlassEnabled.current
    val tuning = LocalLiquidGlassTuning.current
    val seamless = LocalSeamlessBorders.current
    val amoledPureBlack = LocalAmoledPureBlack.current
    val batterySaver = LocalBatterySaverEnabled.current
    val effectiveBlur = PulsoGlassPolicy.allowBlur(glassEnabled, amoledPureBlack, batterySaver) && backdrop != null
    val pureBlack = amoledPureBlack || batterySaver

    return if (effectiveBlur) {
        if (seamless) {
            this.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                highlight = { null },
                effects = { liquidGlassEffects(tuning, 1f, frostPercentFloor = 60, edgeOptics = true) },
                onDrawSurface = {
                    if (modalTintAlpha > 0f) drawRect(Color.Black.copy(alpha = modalTintAlpha.coerceIn(0f, 0.9f)))
                    drawRect(Color(0xFF0E1018).copy(alpha = 0.24f))
                }
            )
        } else {
            this.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = { liquidGlassEffects(tuning, 1f, frostPercentFloor = 60, edgeOptics = true) },
                onDrawSurface = {
                    if (modalTintAlpha > 0f) drawRect(Color.Black.copy(alpha = modalTintAlpha.coerceIn(0f, 0.9f)))
                    drawRect(Color(0xFF0E1018).copy(alpha = 0.24f))
                }
            )
        }
    } else {
        val bg = if (pureBlack) Color.Black.copy(alpha = 0.98f) else Color(0xFF141720).copy(alpha = 0.94f)
        val base = this.clip(shape).background(bg)
        if (seamless) base else base.border(0.75.dp, Color.White.copy(alpha = 0.12f), shape)
    }
}

@Composable
fun Modifier.liquidGlassBorder(
    width: Dp = 0.5.dp,
    color: Color = Color.White.copy(alpha = 0.09f),
    shape: Shape = RoundedCornerShape(16.dp)
): Modifier = if (LocalSeamlessBorders.current) this else this.border(width, color, shape)
