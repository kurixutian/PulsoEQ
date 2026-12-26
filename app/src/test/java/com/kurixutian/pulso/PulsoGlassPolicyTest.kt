package com.kurixutian.pulso

import com.kurixutian.pulso.ui.components.PulsoGlassPolicy
import com.kurixutian.pulso.ui.theme.ensureReadableAccentArgb
import com.kurixutian.pulso.ui.theme.wcagContrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PulsoGlassPolicyTest {

    @Test
    fun ensureReadableAccent_boostsDarkAccentToPassWcagAaOnDarkSurfaces() {
        val darkBlue = 0xFF102050.toInt()
        val pureBlack = 0xFF000000.toInt()
        val cardSurface = 0xFF141720.toInt()

        assertTrue(wcagContrastRatio(darkBlue, pureBlack) < 4.5)

        val fixedOnBlack = ensureReadableAccentArgb(darkBlue, isLight = false, minRatio = 4.5, surfaceArgb = pureBlack)
        val fixedOnCard = ensureReadableAccentArgb(darkBlue, isLight = false, minRatio = 4.5, surfaceArgb = cardSurface)

        assertTrue("Expected WCAG AA contrast >= 4.5 on #000000", wcagContrastRatio(fixedOnBlack, pureBlack) >= 4.5)
        assertTrue("Expected WCAG AA contrast >= 4.5 on #141720", wcagContrastRatio(fixedOnCard, cardSurface) >= 4.5)
    }

    @Test
    fun ensureReadableAccent_preservesAlreadyReadableBrightAccent() {
        val cyberCyan = 0xFF3CE2FF.toInt()
        val pureBlack = 0xFF000000.toInt()
        assertTrue(wcagContrastRatio(cyberCyan, pureBlack) >= 4.5)
        assertEquals(cyberCyan, ensureReadableAccentArgb(cyberCyan, isLight = false, minRatio = 4.5, surfaceArgb = pureBlack))
    }

    @Test
    fun allowBlur_disablesBlurWhenGlassOffPureBlackOrBatterySaver() {
        assertTrue(PulsoGlassPolicy.allowBlur(glassEnabled = true, isAmoledPureBlack = false, batterySaverEnabled = false))
        assertFalse(PulsoGlassPolicy.allowBlur(glassEnabled = false, isAmoledPureBlack = false, batterySaverEnabled = false))
        assertFalse(PulsoGlassPolicy.allowBlur(glassEnabled = true, isAmoledPureBlack = true, batterySaverEnabled = false))
        assertFalse(PulsoGlassPolicy.allowBlur(glassEnabled = true, isAmoledPureBlack = false, batterySaverEnabled = true))
        assertFalse(PulsoGlassPolicy.allowBlur(glassEnabled = true, isAmoledPureBlack = true, batterySaverEnabled = true))
    }

    @Test
    fun resolveContentCard_returnsExactWave9cBorderedBorderlessAndPureBlackTokens() {
        val bordered = PulsoGlassPolicy.resolveContentCard(isBorderless = false, isAmoledPureBlack = false, batterySaverEnabled = false)
        assertEquals(0xFFFFFFFFL, bordered.fillArgb)
        assertEquals(0.055f, bordered.fillAlpha, 0.0001f)
        assertEquals(0.75f, bordered.borderWidthDp, 0.0001f)
        assertEquals(0.09f, bordered.borderAlpha, 0.0001f)
        assertFalse(bordered.allowBackdropBlur)
        assertFalse(bordered.allowEdgeOptics)

        val borderless = PulsoGlassPolicy.resolveContentCard(isBorderless = true, isAmoledPureBlack = false, batterySaverEnabled = false)
        assertEquals(0.075f, borderless.fillAlpha, 0.0001f)
        assertEquals(0f, borderless.borderWidthDp, 0.0001f)
        assertEquals(0f, borderless.borderAlpha, 0.0001f)

        val pureBlack = PulsoGlassPolicy.resolveContentCard(isBorderless = false, isAmoledPureBlack = true, batterySaverEnabled = false)
        assertEquals(0xFF000000L, pureBlack.fillArgb)
        assertEquals(1f, pureBlack.fillAlpha, 0.0001f)
        assertFalse(pureBlack.allowBackdropBlur)
    }

    @Test
    fun resolveTonalControl_returnsExactGroundedAndPrimaryTokens() {
        val normal = PulsoGlassPolicy.resolveTonalControl(isBorderless = false, isAmoledPureBlack = false, batterySaverEnabled = false)
        assertEquals(0.07f, normal.fillAlpha, 0.0001f)
        assertEquals(0.5f, normal.borderWidthDp, 0.0001f)
        assertEquals(0.08f, normal.borderAlpha, 0.0001f)
        assertFalse(normal.allowBackdropBlur)

        val primary = PulsoGlassPolicy.resolveTonalControl(isBorderless = false, isAmoledPureBlack = false, batterySaverEnabled = false, isPrimary = true)
        assertEquals(0.26f, primary.fillAlpha, 0.0001f)
        assertEquals(0.28f, primary.borderAlpha, 0.0001f)

        val borderless = PulsoGlassPolicy.resolveTonalControl(isBorderless = true, isAmoledPureBlack = false, batterySaverEnabled = false)
        assertEquals(0f, borderless.borderWidthDp, 0.0001f)
        assertEquals(0f, borderless.borderAlpha, 0.0001f)

        val batterySaver = PulsoGlassPolicy.resolveTonalControl(isBorderless = false, isAmoledPureBlack = false, batterySaverEnabled = true)
        assertEquals(0xFF121214L, batterySaver.fillArgb)
        assertEquals(1f, batterySaver.fillAlpha, 0.0001f)
    }

    @Test
    fun resolveOverlayPill_usesMicroBlurWithoutEdgeOptics() {
        val pill = PulsoGlassPolicy.resolveOverlayPill(isBorderless = false, isAmoledPureBlack = false, batterySaverEnabled = false)
        assertTrue(pill.allowBackdropBlur)
        assertEquals(0.45f, pill.blurScale, 0.0001f)
        assertFalse(pill.allowEdgeOptics)
        assertEquals(0xFF0A0C12L, pill.fillArgb)
        assertEquals(0.38f, pill.fillAlpha, 0.0001f)
        assertEquals(0.75f, pill.borderWidthDp, 0.0001f)
        assertEquals(0.16f, pill.borderAlpha, 0.0001f)

        val pureBlackPill = PulsoGlassPolicy.resolveOverlayPill(isBorderless = false, isAmoledPureBlack = true, batterySaverEnabled = false)
        assertFalse(pureBlackPill.allowBackdropBlur)
        assertEquals(0xFF000000L, pureBlackPill.fillArgb)
    }
}
