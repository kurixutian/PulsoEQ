package com.kurixutian.pulso.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.kurixutian.pulso.ui.theme.LocalAmoledPureBlack
import com.kurixutian.pulso.ui.theme.LocalBatterySaverEnabled
import com.kurixutian.pulso.ui.theme.LocalPulsoGlowColors
import com.kurixutian.pulso.ui.theme.PulsoBlack
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

private const val AMBIENT_FRAME_INTERVAL_NS = 33_333_333L // ~30 fps cap to prevent 120 Hz blur burn.

data class BackdropVisualizerTuning(
    val enabled: Boolean = false,
    val blurPercent: Int = 60,
    val dimPercent: Int = 68,
    val glowPercent: Int = 35,
    val speedPercent: Int = 35,
    val sensitivityPercent: Int = 80
)

/**
 * Futuristic blurred audio-reactive aurora & live FFT energy-ribbon visualizer.
 * Smoothly interpolates all 32 FFT bins and detects kick transients at display refresh rate
 * so waves visibly dance to the song and beat even when Android Visualizer fires at ~20 fps.
 */
@Composable
fun PulsoAmbientVisualizer(
    spectrumBinsFlow: StateFlow<FloatArray>,
    tuning: BackdropVisualizerTuning,
    isActiveAudio: Boolean,
    modifier: Modifier = Modifier
) {
    val glow = LocalPulsoGlowColors.current
    val amoledPureBlack = LocalAmoledPureBlack.current
    val batterySaver = LocalBatterySaverEnabled.current
    val enabled = tuning.enabled && !amoledPureBlack && !batterySaver
    if (!enabled) {
        // Skip frame loop, blur node, and orbs for a true #000000 AMOLED background (0 Hz idle GPU).
        Box(modifier = modifier.fillMaxSize().background(PulsoBlack))
        return
    }
    val sensScale = (tuning.sensitivityPercent.coerceIn(0, 150) / 100f) * 1.65f
    val glowScale = (tuning.glowPercent.coerceIn(0, 150) / 100f)
    val speedRadPerSec = (0.12f + (tuning.speedPercent.coerceIn(0, 150) / 100f) * 0.90f)
    val blurDp = (tuning.blurPercent.coerceIn(0, 100) / 100f * 42f).dp
    val dimAlpha = (tuning.dimPercent.coerceIn(0, 100) / 100f) * 0.88f

    val latestSens by rememberUpdatedState(sensScale)
    val latestSpeed by rememberUpdatedState(speedRadPerSec)

    val displayBins = remember { FloatArray(32) }
    // Continuous Double phase never wraps modulo 2*PI so non-harmonic multipliers never jump/reset.
    var phase by remember { mutableDoubleStateOf(0.0) }
    var bass by remember { mutableFloatStateOf(0f) }
    var mid by remember { mutableFloatStateOf(0f) }
    var high by remember { mutableFloatStateOf(0f) }
    var beatPulse by remember { mutableFloatStateOf(0f) }
    var frameTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(enabled, isActiveAudio) {
        if (!enabled) {
            displayBins.fill(0f)
            bass = 0f; mid = 0f; high = 0f; beatPulse = 0f
            return@LaunchedEffect
        }
        if (!isActiveAudio) {
            // Keep static subtle orb glow when silent/idle — 0 Hz frame loop burn!
            displayBins.fill(0f)
            bass = 0f; mid = 0f; high = 0f; beatPulse = 0f
            frameTick++
            return@LaunchedEffect
        }
        var lastNanos = 0L
        var bassBaseline = 0f
        while (true) {
            withFrameNanos { now ->
                if (lastNanos == 0L) {
                    lastNanos = now
                    return@withFrameNanos
                }
                if (now - lastNanos < AMBIENT_FRAME_INTERVAL_NS) return@withFrameNanos
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.06f)
                lastNanos = now
                val sens = latestSens
                val src = spectrumBinsFlow.value
                val binAttack = 1f - exp(-22f * dt)
                val binDecay = 1f - exp(-8f * dt)
                for (i in displayBins.indices) {
                    val target = (sampleBin(src, i) * sens).coerceIn(0f, 1.5f)
                    val k = if (target > displayBins[i]) binAttack else binDecay
                    displayBins[i] += (target - displayBins[i]) * k
                }

                val rawBass = bandAvg(displayBins, 0, 5).coerceIn(0f, 1.5f)
                val rawMid = bandAvg(displayBins, 5, 16).coerceIn(0f, 1.5f)
                val rawHigh = bandAvg(displayBins, 16, 32).coerceIn(0f, 1.5f)

                val envAlpha = 1f - exp(-14f * dt)
                bass += (rawBass - bass) * envAlpha
                mid += (rawMid - mid) * envAlpha
                high += (rawHigh - high) * envAlpha

                // Kick/beat transient detector against adaptive rolling bass floor.
                val baseAlpha = 1f - exp(-2.2f * dt)
                bassBaseline += (rawBass - bassBaseline) * baseAlpha
                val excess = (rawBass - bassBaseline * 1.18f - 0.04f).coerceAtLeast(0f)
                val kick = (excess * 3.2f).coerceIn(0f, 1.35f)
                if (kick > beatPulse) {
                    beatPulse = kick
                } else {
                    beatPulse *= exp(-7.5f * dt)
                }

                val beatBoost = 1.0 + bass * 1.25 + beatPulse * 1.4
                phase += dt.toDouble() * latestSpeed.toDouble() * beatBoost
                frameTick++
            }
        }
    }

    val wavePathTop = remember { Path() }
    val wavePathMid = remember { Path() }
    val wavePathBot = remember { Path() }

    Box(modifier = modifier.fillMaxSize().background(PulsoBlack)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurDp > 0.dp) Modifier.blur(blurDp) else Modifier)
        ) {
            // Read frameTick so Canvas redraws smoothly every frame without reallocating Lambdas/Paths.
            @Suppress("UNUSED_EXPRESSION")
            frameTick
            drawRect(PulsoBlack)
            val w = size.width
            val h = size.height
            val minDim = size.minDimension
            val musicEnergy = (bass * 0.55f + mid * 0.30f + high * 0.15f).coerceIn(0f, 1.5f)
            val hasMusic = musicEnergy > 0.025f
            val life = (if (isActiveAudio || hasMusic) 1.0f else 0.70f) * glowScale
            val punch = beatPulse * 0.32f

            val p = phase
            // 1. Primary bass + beat plasma orb
            val orb1Center = Offset(w * (0.76f + 0.16f * cos(p).toFloat()), h * (0.17f + 0.10f * sin(p * 1.3).toFloat()))
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glow.primary.copy(alpha = ((0.26f + bass * 0.34f + punch) * life).coerceIn(0f, 0.95f)),
                        glow.primary.copy(alpha = ((0.09f + bass * 0.12f + punch * 0.35f) * life).coerceIn(0f, 0.52f)),
                        Color.Transparent
                    ),
                    center = orb1Center,
                    radius = minDim * (0.60f + bass * 0.36f + beatPulse * 0.18f)
                )
            )

            // 2. Secondary mid-reactive plasma orb
            val orb2Center = Offset(w * (0.20f + 0.18f * sin(p * 0.9).toFloat()), h * (0.78f + 0.11f * cos(p * 1.1).toFloat()))
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glow.secondary.copy(alpha = ((0.24f + mid * 0.30f + punch * 0.4f) * life).coerceIn(0f, 0.92f)),
                        glow.secondary.copy(alpha = ((0.08f + mid * 0.11f) * life).coerceIn(0f, 0.45f)),
                        Color.Transparent
                    ),
                    center = orb2Center,
                    radius = minDim * (0.58f + mid * 0.34f + beatPulse * 0.10f)
                )
            )

            // 3. Tertiary high-reactive drifting aura
            val orb3Center = Offset(w * (0.50f + 0.28f * sin(p * 1.5 + 1.2).toFloat()), h * (0.48f + 0.18f * cos(p * 0.8).toFloat()))
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glow.tertiary.copy(alpha = ((0.16f + high * 0.28f) * life).coerceIn(0f, 0.80f)),
                        Color.Transparent
                    ),
                    center = orb3Center,
                    radius = minDim * (0.52f + high * 0.30f)
                )
            )

            if (enabled) {
                // 4. Three live FFT-driven ribbons dancing across the full width behind glass.
                buildSpectrumRibbon(
                    path = wavePathTop,
                    bins = displayBins,
                    width = w,
                    baseY = h * 0.29f,
                    maxAmp = h * 0.135f,
                    phase = (p * 1.35) % (2.0 * PI),
                    mirror = false,
                    direction = -1f,
                    idleAmp = h * 0.018f
                )
                buildSpectrumRibbon(
                    path = wavePathMid,
                    bins = displayBins,
                    width = w,
                    baseY = h * 0.50f,
                    maxAmp = h * 0.155f,
                    phase = (-p * 1.15) % (2.0 * PI),
                    mirror = true,
                    direction = -1f,
                    idleAmp = h * 0.014f
                )
                buildSpectrumRibbon(
                    path = wavePathBot,
                    bins = displayBins,
                    width = w,
                    baseY = h * 0.72f,
                    maxAmp = h * 0.135f,
                    phase = (p * 1.0 + 1.4) % (2.0 * PI),
                    mirror = true,
                    direction = 1f,
                    idleAmp = h * 0.018f
                )

                val topGlow = ((0.20f + bass * 0.30f + beatPulse * 0.18f) * life).coerceIn(0f, 0.90f)
                val midGlow = ((0.18f + mid * 0.32f + beatPulse * 0.22f) * life).coerceIn(0f, 0.92f)
                val botGlow = ((0.18f + high * 0.26f + bass * 0.20f) * life).coerceIn(0f, 0.88f)

                drawPath(wavePathTop, glow.primary.copy(alpha = topGlow), style = Stroke(36f + beatPulse * 14f, cap = StrokeCap.Round))
                drawPath(wavePathTop, glow.primary.copy(alpha = (topGlow * 1.45f).coerceAtMost(0.98f)), style = Stroke(5.5f + bass * 2.5f, cap = StrokeCap.Round))

                drawPath(wavePathMid, glow.tertiary.copy(alpha = midGlow), style = Stroke(30f + beatPulse * 12f, cap = StrokeCap.Round))
                drawPath(wavePathMid, glow.tertiary.copy(alpha = (midGlow * 1.50f).coerceAtMost(0.98f)), style = Stroke(4.5f + mid * 2.5f, cap = StrokeCap.Round))

                drawPath(wavePathBot, glow.secondary.copy(alpha = botGlow), style = Stroke(34f + beatPulse * 12f, cap = StrokeCap.Round))
                drawPath(wavePathBot, glow.secondary.copy(alpha = (botGlow * 1.45f).coerceAtMost(0.96f)), style = Stroke(5.0f + high * 2.0f, cap = StrokeCap.Round))

                // 5. Kick-synced expanding shockwave ring
                drawCircle(
                    color = glow.primary.copy(alpha = ((0.10f + bass * 0.22f + beatPulse * 0.38f) * life).coerceIn(0f, 0.88f)),
                    radius = minDim * (0.20f + bass * 0.22f + beatPulse * 0.16f),
                    center = Offset(w * 0.5f, h * 0.31f),
                    style = Stroke(width = 3f + bass * 3.5f + beatPulse * 5f)
                )
            }
        }

        if (dimAlpha > 0.005f) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = dimAlpha)))
        }
    }
}

private fun buildSpectrumRibbon(
    path: Path,
    bins: FloatArray,
    width: Float,
    baseY: Float,
    maxAmp: Float,
    phase: Double,
    mirror: Boolean,
    direction: Float,
    idleAmp: Float
) {
    path.reset()
    val steps = 48
    var prevX = 0f
    var prevY = baseY
    val ph = phase.toFloat()
    for (i in 0..steps) {
        val t = i.toFloat() / steps.toFloat()
        val x = t * width
        val binPos = if (mirror) {
            // Bass peaks sit strongly at center, mids/highs ripple outward to both edges.
            kotlin.math.abs(t * 2f - 1f) * 26f
        } else {
            t * 28f
        }
        val energy = sampleInterpolated(bins, binPos)
        val carrier = sin(t * 2.6f * PI.toFloat() + ph) * 0.65f +
            sin(t * 5.2f * PI.toFloat() - ph * 1.2f) * 0.35f
        val y = baseY + direction * (energy * maxAmp) + carrier * (idleAmp + energy * idleAmp * 1.4f)
        if (i == 0) {
            path.moveTo(x, y)
        } else {
            val midX = (prevX + x) * 0.5f
            val midY = (prevY + y) * 0.5f
            path.quadraticTo(prevX, prevY, midX, midY)
        }
        prevX = x
        prevY = y
    }
    path.lineTo(prevX, prevY)
}

private fun sampleBin(bins: FloatArray, index: Int): Float {
    if (bins.isEmpty()) return 0f
    return bins[index.coerceIn(0, bins.lastIndex)].coerceIn(0f, 1.5f)
}

private fun sampleInterpolated(bins: FloatArray, pos: Float): Float {
    if (bins.isEmpty()) return 0f
    val clamped = pos.coerceIn(0f, (bins.size - 1).toFloat())
    val lo = clamped.toInt()
    val hi = (lo + 1).coerceAtMost(bins.lastIndex)
    val frac = clamped - lo
    return bins[lo] + (bins[hi] - bins[lo]) * frac
}

private fun bandAvg(bins: FloatArray, start: Int, endExclusive: Int): Float {
    if (bins.isEmpty()) return 0f
    val s = start.coerceIn(0, bins.lastIndex)
    val e = endExclusive.coerceIn(s + 1, bins.size)
    var sum = 0f
    for (i in s until e) sum += bins[i].coerceIn(0f, 1.5f)
    return (sum / (e - s)).coerceIn(0f, 1.5f)
}
