package com.kurixutian.pulso.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext

val LocalIsLightTheme = staticCompositionLocalOf { false }
val LocalPulsoGlowColors = staticCompositionLocalOf { PulsoGlowColors() }

private fun Color.ensureAmoledContrast(): Color =
    if (luminance() < 0.36f) lerp(this, Color.White, 0.38f) else this

@Composable
fun PulsoTheme(
    appUiFont: AppUiFont = AppUiFont.MANROPE,
    colorThemeMode: ColorThemeMode = ColorThemeMode.CYBER_CYAN,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val family = appUiFont.toFontFamily()

    val glowColors = if (colorThemeMode == ColorThemeMode.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dyn = dynamicDarkColorScheme(context)
        PulsoGlowColors(
            primary = dyn.primary.ensureAmoledContrast(),
            secondary = dyn.tertiary.ensureAmoledContrast(),
            tertiary = dyn.secondary.ensureAmoledContrast()
        )
    } else {
        colorThemeMode.fixedPalette()
    }

    val colorScheme = darkColorScheme(
        primary = glowColors.primary,
        onPrimary = PulsoLightInk,
        secondary = glowColors.secondary,
        onSecondary = PulsoLightInk,
        tertiary = glowColors.tertiary,
        background = PulsoBlack,
        onBackground = PulsoInk,
        surface = PulsoBlack,
        onSurface = PulsoInk,
        surfaceVariant = Color.White.copy(alpha = 0.07f),
        onSurfaceVariant = PulsoInk.copy(alpha = 0.68f),
        surfaceContainer = PulsoDarkSurface,
        surfaceContainerHigh = PulsoGlassSurface,
        outline = Color.White.copy(alpha = 0.14f),
        outlineVariant = Color.White.copy(alpha = 0.08f),
        error = PulsoErrorDark,
        onError = PulsoLightInk
    )

    CompositionLocalProvider(
        LocalIsLightTheme provides false,
        LocalAppUiFont provides appUiFont,
        LocalAppUiFontFamily provides family,
        LocalPulsoGlowColors provides glowColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildPulsoTypography(family),
            content = content
        )
    }
}
