package com.kurixutian.pulso.ui.components

/**
 * Pure-Kotlin Wave 9C three-tier surface, contrast, and blur policy mirroring
 * Himig's `HimigGlassPolicy`. Zero Android/Compose imports (100% JVM-testable).
 */
object PulsoGlassPolicy {
    const val FLOATING_CHROME_ALPHA_DARK = 0.08f
    const val CONTENT_CARD_MIN_ALPHA_DARK = 0.72f

    // Tier 2 — Artwork/Graph overlay control pill (micro-blur only, zero edge lens distortion).
    const val OVERLAY_PILL_FILL_ALPHA = 0.38f
    const val OVERLAY_PILL_BORDER_ALPHA = 0.16f
    const val OVERLAY_PILL_BORDER_WIDTH_DP = 0.75f
    const val OVERLAY_PILL_BLUR_SCALE = 0.45f

    // Tier 3 — Grounded scrolling content cards (zero drawBackdrop, zero refraction).
    const val CONTENT_CARD_FILL_ALPHA = 0.055f
    const val CONTENT_CARD_FILL_ALPHA_BORDERLESS = 0.075f
    const val CONTENT_CARD_OPAQUE_ALPHA = 0.88f
    const val CONTENT_CARD_BORDER_ALPHA = 0.09f
    const val CONTENT_CARD_BORDER_WIDTH_DP = 0.75f

    // Grounded tonal controls (buttons, pills, dropdown triggers, chips).
    const val TONAL_CONTROL_FILL_ALPHA = 0.07f
    const val TONAL_CONTROL_PRIMARY_ALPHA = 0.26f
    const val TONAL_CONTROL_PRIMARY_AMOLED_ALPHA = 0.24f
    const val TONAL_CONTROL_BORDER_ALPHA = 0.08f
    const val TONAL_CONTROL_PRIMARY_BORDER_ALPHA = 0.28f
    const val TONAL_CONTROL_BORDER_WIDTH_DP = 0.5f

    // Inset hairline row divider inside grouped content cards.
    const val DIVIDER_ALPHA = 0.07f
    const val DIVIDER_WIDTH_DP = 0.5f

    data class SurfaceSpec(
        val fillArgb: Long,
        val fillAlpha: Float,
        val borderWidthDp: Float,
        val borderAlpha: Float,
        val allowBackdropBlur: Boolean,
        val blurScale: Float,
        val allowEdgeOptics: Boolean,
        val drawHighlight: Boolean
    )

    fun allowBlur(
        glassEnabled: Boolean,
        isAmoledPureBlack: Boolean,
        batterySaverEnabled: Boolean
    ): Boolean = glassEnabled && !isAmoledPureBlack && !batterySaverEnabled

    fun resolveContentCard(
        isBorderless: Boolean,
        isAmoledPureBlack: Boolean,
        batterySaverEnabled: Boolean,
        opaque: Boolean = false
    ): SurfaceSpec {
        val pureBlack = isAmoledPureBlack || batterySaverEnabled
        val borderWidth = if (isBorderless) 0f else CONTENT_CARD_BORDER_WIDTH_DP
        val borderAlpha = if (isBorderless) 0f else CONTENT_CARD_BORDER_ALPHA
        val fillArgb = when {
            pureBlack -> 0xFF000000L
            opaque -> 0xFF141720L
            else -> 0xFFFFFFFFL
        }
        val fillAlpha = when {
            pureBlack -> 1f
            opaque -> CONTENT_CARD_OPAQUE_ALPHA
            isBorderless -> CONTENT_CARD_FILL_ALPHA_BORDERLESS
            else -> CONTENT_CARD_FILL_ALPHA
        }
        return SurfaceSpec(
            fillArgb = fillArgb,
            fillAlpha = fillAlpha,
            borderWidthDp = borderWidth,
            borderAlpha = borderAlpha,
            allowBackdropBlur = false,
            blurScale = 0f,
            allowEdgeOptics = false,
            drawHighlight = false
        )
    }

    fun resolveTonalControl(
        isBorderless: Boolean,
        isAmoledPureBlack: Boolean,
        batterySaverEnabled: Boolean,
        isPrimary: Boolean = false,
        fillAlphaOverride: Float = TONAL_CONTROL_FILL_ALPHA,
        borderAlphaOverride: Float = TONAL_CONTROL_BORDER_ALPHA
    ): SurfaceSpec {
        val pureBlack = isAmoledPureBlack || batterySaverEnabled
        val fillArgb = if (pureBlack && !isPrimary) 0xFF121214L else 0xFFFFFFFFL
        val fillAlpha = when {
            isPrimary && pureBlack -> TONAL_CONTROL_PRIMARY_AMOLED_ALPHA
            isPrimary -> TONAL_CONTROL_PRIMARY_ALPHA
            pureBlack -> 1f
            else -> fillAlphaOverride
        }
        val borderAlpha = when {
            isBorderless || borderAlphaOverride <= 0f -> 0f
            isPrimary -> TONAL_CONTROL_PRIMARY_BORDER_ALPHA
            else -> borderAlphaOverride
        }
        return SurfaceSpec(
            fillArgb = fillArgb,
            fillAlpha = fillAlpha,
            borderWidthDp = if (borderAlpha > 0f) TONAL_CONTROL_BORDER_WIDTH_DP else 0f,
            borderAlpha = borderAlpha,
            allowBackdropBlur = false,
            blurScale = 0f,
            allowEdgeOptics = false,
            drawHighlight = false
        )
    }

    fun resolveOverlayPill(
        isBorderless: Boolean,
        isAmoledPureBlack: Boolean,
        batterySaverEnabled: Boolean
    ): SurfaceSpec {
        val pureBlack = isAmoledPureBlack || batterySaverEnabled
        return SurfaceSpec(
            fillArgb = if (pureBlack) 0xFF000000L else 0xFF0A0C12L,
            fillAlpha = if (pureBlack) 0.92f else OVERLAY_PILL_FILL_ALPHA,
            borderWidthDp = if (isBorderless) 0f else OVERLAY_PILL_BORDER_WIDTH_DP,
            borderAlpha = if (isBorderless) 0f else OVERLAY_PILL_BORDER_ALPHA,
            allowBackdropBlur = !pureBlack,
            blurScale = OVERLAY_PILL_BLUR_SCALE,
            allowEdgeOptics = false,
            drawHighlight = !isBorderless && !pureBlack
        )
    }
}
