package com.kurixutian.pulso.ui.theme

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

val LocalIsLightTheme = staticCompositionLocalOf { false }
val LocalPulsoGlowColors = staticCompositionLocalOf { PulsoGlowColors() }
val LocalBatterySaverEnabled = staticCompositionLocalOf { false }
val LocalAmoledPureBlack = staticCompositionLocalOf { false }

private fun Color.ensureReadableOnDark(surfaceArgb: Int = 0xFF141720.toInt()): Color =
    Color(ensureReadableAccentArgb(toArgb(), isLight = false, minRatio = 4.5, surfaceArgb = surfaceArgb))

@Composable
private fun rememberBatterySaverActive(context: Context): Boolean {
    val powerManager = remember(context) { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    var active by remember(powerManager) { mutableStateOf(powerManager?.isPowerSaveMode == true) }
    DisposableEffect(context, powerManager) {
        if (powerManager == null) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                active = powerManager.isPowerSaveMode
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        active = powerManager.isPowerSaveMode
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return active
}

@Composable
fun PulsoTheme(
    appUiFont: AppUiFont = AppUiFont.MANROPE,
    colorThemeMode: ColorThemeMode = ColorThemeMode.CYBER_CYAN,
    amoledPureBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val family = appUiFont.toFontFamily()
    val batterySaver = rememberBatterySaverActive(context)
    val pureBlack = amoledPureBlack || batterySaver
    val contrastSurface = if (pureBlack) 0xFF000000.toInt() else 0xFF141720.toInt()

    val glowColors = if (colorThemeMode == ColorThemeMode.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dyn = dynamicDarkColorScheme(context)
        PulsoGlowColors(
            primary = dyn.primary.ensureReadableOnDark(contrastSurface),
            secondary = dyn.tertiary.ensureReadableOnDark(contrastSurface),
            tertiary = dyn.secondary.ensureReadableOnDark(contrastSurface)
        )
    } else {
        val base = colorThemeMode.fixedPalette()
        PulsoGlowColors(
            primary = base.primary.ensureReadableOnDark(contrastSurface),
            secondary = base.secondary.ensureReadableOnDark(contrastSurface),
            tertiary = base.tertiary.ensureReadableOnDark(contrastSurface)
        )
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
        surfaceVariant = if (pureBlack) PulsoBlack else Color.White.copy(alpha = 0.055f),
        onSurfaceVariant = PulsoInk.copy(alpha = 0.72f),
        surfaceContainer = if (pureBlack) PulsoBlack else PulsoDarkSurface,
        surfaceContainerHigh = if (pureBlack) PulsoBlack else PulsoGlassSurface,
        outline = Color.White.copy(alpha = 0.16f),
        outlineVariant = Color.White.copy(alpha = 0.09f),
        error = PulsoErrorDark,
        onError = PulsoLightInk
    )

    CompositionLocalProvider(
        LocalIsLightTheme provides false,
        LocalAppUiFont provides appUiFont,
        LocalAppUiFontFamily provides family,
        LocalPulsoGlowColors provides glowColors,
        LocalBatterySaverEnabled provides batterySaver,
        LocalAmoledPureBlack provides pureBlack
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildPulsoTypography(family),
            content = content
        )
    }
}
