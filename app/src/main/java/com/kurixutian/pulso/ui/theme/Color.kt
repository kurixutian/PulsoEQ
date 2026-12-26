package com.kurixutian.pulso.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

val PulsoBlack = Color(0xFF000000)
val PulsoObsidian = Color(0xFF121318)
val PulsoDarkSurface = Color(0xFF101014)
val PulsoGlassSurface = Color(0xFF141720)
val PulsoInk = Color(0xFFF4F4F8)
val PulsoTitanium = Color(0xFFD6DBE6)
val PulsoAccent = Color(0xFF64D2FF)
val PulsoAccentGreen = Color(0xFF4ADE80)
val PulsoGold = Color(0xFFE2AE5B)

val PulsoLightCanvas = Color(0xFFF7F8FC)
val PulsoLightInk = Color(0xFF121520)

val PulsoErrorDark = Color(0xFFFF6584)
val PulsoSuccessDark = Color(0xFF34C759)
val PulsoWarningDark = Color(0xFFFF9F0A)

private fun srgbChannelToLinear(c: Int): Double {
    val s = c / 255.0
    return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
}

/** Pure-Kotlin WCAG 2.1 relative luminance (JVM-testable without Android ColorUtils). */
fun wcagLuminance(argb: Int): Double {
    val r = (argb ushr 16) and 0xFF
    val g = (argb ushr 8) and 0xFF
    val b = argb and 0xFF
    return 0.2126 * srgbChannelToLinear(r) +
        0.7152 * srgbChannelToLinear(g) +
        0.0722 * srgbChannelToLinear(b)
}

fun wcagContrastRatio(fgArgb: Int, bgArgb: Int): Double {
    val l1 = wcagLuminance(fgArgb)
    val l2 = wcagLuminance(bgArgb)
    return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
}

private fun hslToArgb(h: Double, s: Double, l: Double, alpha: Int = 0xFF): Int {
    val c = (1.0 - abs(2.0 * l - 1.0)) * s
    val x = c * (1.0 - abs(((h / 60.0) % 2.0) - 1.0))
    val m = l - c / 2.0
    val (r1, g1, b1) = when {
        h < 60.0 -> Triple(c, x, 0.0)
        h < 120.0 -> Triple(x, c, 0.0)
        h < 180.0 -> Triple(0.0, c, x)
        h < 240.0 -> Triple(0.0, x, c)
        h < 300.0 -> Triple(x, 0.0, c)
        else -> Triple(c, 0.0, x)
    }
    val r = ((r1 + m) * 255.0).toInt().coerceIn(0, 255)
    val g = ((g1 + m) * 255.0).toInt().coerceIn(0, 255)
    val b = ((b1 + m) * 255.0).toInt().coerceIn(0, 255)
    return ((alpha and 0xFF) shl 24) or (r shl 16) or (g shl 8) or b
}

private fun argbToHsl(argb: Int): DoubleArray {
    val r = ((argb ushr 16) and 0xFF) / 255.0
    val g = ((argb ushr 8) and 0xFF) / 255.0
    val b = (argb and 0xFF) / 255.0
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val d = maxC - minC
    val l = (maxC + minC) / 2.0
    val s = if (d == 0.0) 0.0 else d / (1.0 - abs(2.0 * l - 1.0))
    val h = when {
        d == 0.0 -> 0.0
        maxC == r -> 60.0 * (((g - b) / d + 6.0) % 6.0)
        maxC == g -> 60.0 * ((b - r) / d + 2.0)
        else -> 60.0 * ((r - g) / d + 4.0)
    }
    return doubleArrayOf(h, s.coerceIn(0.0, 1.0), l.coerceIn(0.0, 1.0))
}

/**
 * Guarantees WCAG 2.1 contrast >= [minRatio] against [surfaceArgb] by adjusting HSL lightness
 * (ported from Himig Wave 9C `Color.kt`). Preserves accents already meeting [minRatio].
 */
fun ensureReadableAccentArgb(
    accentArgb: Int,
    isLight: Boolean = false,
    minRatio: Double = 4.5,
    surfaceArgb: Int = if (isLight) 0xFFF7F8FC.toInt() else 0xFF000000.toInt()
): Int {
    val opaque = accentArgb or (0xFF shl 24)
    if (wcagContrastRatio(opaque, surfaceArgb) >= minRatio) return opaque
    val hsl = argbToHsl(opaque)
    val h = hsl[0]
    val s = hsl[1]
    return if (isLight) {
        var lo = 0.0
        var hi = hsl[2]
        repeat(18) {
            val mid = (lo + hi) * 0.5
            if (wcagContrastRatio(hslToArgb(h, s, mid), surfaceArgb) >= minRatio) lo = mid else hi = mid
        }
        hslToArgb(h, s, lo)
    } else {
        var lo = hsl[2]
        var hi = 1.0
        repeat(18) {
            val mid = (lo + hi) * 0.5
            if (wcagContrastRatio(hslToArgb(h, s, mid), surfaceArgb) >= minRatio) hi = mid else lo = mid
        }
        hslToArgb(h, s, hi)
    }
}
