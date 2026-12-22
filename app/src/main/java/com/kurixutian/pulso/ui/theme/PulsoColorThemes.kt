package com.kurixutian.pulso.ui.theme

import androidx.compose.ui.graphics.Color

enum class ColorThemeMode(val label: String, val shortLabel: String) {
    DYNAMIC("Dynamic (Wallpaper)", "Dynamic"),
    CYBER_CYAN("Cyber Cyan", "Cyan"),
    ELECTRIC_VIOLET("Electric Violet", "Violet"),
    ACID_EMERALD("Acid Emerald", "Emerald"),
    SOLAR_AMBER("Solar Amber", "Amber"),
    HYPER_MAGENTA("Hyper Magenta", "Magenta"),
    STEALTH_MONO("Stealth Silver", "Mono")
}

data class PulsoGlowColors(
    val primary: Color = Color(0xFF3CE2FF),
    val secondary: Color = Color(0xFF34D399),
    val tertiary: Color = Color(0xFF6366F1)
)

fun ColorThemeMode.fixedPalette(): PulsoGlowColors = when (this) {
    ColorThemeMode.DYNAMIC,
    ColorThemeMode.CYBER_CYAN -> PulsoGlowColors(
        primary = Color(0xFF3CE2FF),
        secondary = Color(0xFF34D399),
        tertiary = Color(0xFF2563EB)
    )
    ColorThemeMode.ELECTRIC_VIOLET -> PulsoGlowColors(
        primary = Color(0xFFB469FF),
        secondary = Color(0xFF22D3EE),
        tertiary = Color(0xFFEC4899)
    )
    ColorThemeMode.ACID_EMERALD -> PulsoGlowColors(
        primary = Color(0xFF10E89A),
        secondary = Color(0xFFA3E635),
        tertiary = Color(0xFF06B6D4)
    )
    ColorThemeMode.SOLAR_AMBER -> PulsoGlowColors(
        primary = Color(0xFFFFB020),
        secondary = Color(0xFFFF5C8A),
        tertiary = Color(0xFFFF6B00)
    )
    ColorThemeMode.HYPER_MAGENTA -> PulsoGlowColors(
        primary = Color(0xFFFF3B9A),
        secondary = Color(0xFF3B82F6),
        tertiary = Color(0xFFA855F7)
    )
    ColorThemeMode.STEALTH_MONO -> PulsoGlowColors(
        primary = Color(0xFFE5E7EB),
        secondary = Color(0xFF94A3B8),
        tertiary = Color(0xFF64748B)
    )
}
