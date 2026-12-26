package com.kurixutian.pulso.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.data.HeaderStyle
import com.kurixutian.pulso.ui.theme.AppUiFont
import com.kurixutian.pulso.ui.theme.ColorThemeMode
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.TabularTelemetry
import com.kurixutian.pulso.ui.theme.fixedPalette
import kotlin.math.roundToInt

@Composable
fun LiquidGlassTuningCard(
    liquidGlassEnabled: Boolean,
    tuning: LiquidGlassTuning,
    headerStyle: HeaderStyle,
    seamlessBorders: Boolean,
    amoledPureBlack: Boolean,
    appUiFont: AppUiFont,
    colorThemeMode: ColorThemeMode,
    backdropViz: BackdropVisualizerTuning,
    onLiquidGlassEnabledChange: (Boolean) -> Unit,
    onTuningChange: (LiquidGlassTuning) -> Unit,
    onHeaderStyleChange: (HeaderStyle) -> Unit,
    onSeamlessBordersChange: (Boolean) -> Unit,
    onAmoledPureBlackChange: (Boolean) -> Unit,
    onAppUiFontChange: (AppUiFont) -> Unit,
    onColorThemeChange: (ColorThemeMode) -> Unit,
    onBackdropVizChange: (BackdropVisualizerTuning) -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    var showAdvanced by rememberSaveable { mutableStateOf(false) }

    val summaryText = buildString {
        append(when (headerStyle) {
            HeaderStyle.PROGRESSIVE_BLUR -> "Default header"
            HeaderStyle.FULL_WIDTH -> "Full-width"
            HeaderStyle.FLOATING_GLASS -> "Floating"
        })
        append(" · ")
        append(appUiFont.label)
        if (liquidGlassEnabled) append(" · Glass ${tuning.refractionPercent}%")
        else append(" · Flat")
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pulsoContentCard(shape = RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("APPEARANCE", style = EditorialMicroLabel, color = primary)

        Text("Color Theme", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = onSurface)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ColorThemeMode.entries, key = { it.name }) { mode ->
                val selected = colorThemeMode == mode
                val palette = mode.fixedPalette()
                Row(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(CircleShape)
                        .background(if (selected) primary.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.055f))
                        .border(
                            width = if (selected) 1.dp else 0.dp,
                            color = if (selected) primary else Color.Transparent,
                            shape = CircleShape
                        )
                        .clickable { onColorThemeChange(mode) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(
                                if (mode == ColorThemeMode.DYNAMIC) {
                                    Brush.sweepGradient(listOf(Color(0xFF3CE2FF), Color(0xFFB469FF), Color(0xFFFF5C8A), Color(0xFF34D399), Color(0xFF3CE2FF)))
                                } else {
                                    Brush.linearGradient(listOf(palette.primary, palette.secondary))
                                }
                            )
                    )
                    Text(
                        text = mode.shortLabel,
                        fontSize = 11.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) primary else Color.White.copy(alpha = 0.80f),
                        maxLines = 1
                    )
                }
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

        ToggleRow(
            title = "Liquid Glass",
            subtitle = "Refraction & blur; off for flat UI",
            checked = liquidGlassEnabled,
            onSurface = onSurface,
            subtle = subtle,
            onCheckedChange = onLiquidGlassEnabledChange
        )
        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

        ToggleRow(
            title = "Ambient Background",
            subtitle = "Audio-reactive glow & waves; off for pure black",
            checked = backdropViz.enabled,
            onSurface = onSurface,
            subtle = subtle,
            onCheckedChange = { onBackdropVizChange(backdropViz.copy(enabled = it)) }
        )
        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

        ToggleRow(
            title = "Borderless Surfaces",
            subtitle = "Clean tonal edges without outlines",
            checked = seamlessBorders,
            onSurface = onSurface,
            subtle = subtle,
            onCheckedChange = onSeamlessBordersChange
        )
        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

        ToggleRow(
            title = "Pure Black AMOLED (No Blur)",
            subtitle = "True #000000 cards with zero chrome blur",
            checked = amoledPureBlack,
            onSurface = onSurface,
            subtle = subtle,
            onCheckedChange = onAmoledPureBlackChange
        )

        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { showAdvanced = !showAdvanced }
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Customize layout & sliders", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
                Text(summaryText, style = MaterialTheme.typography.bodySmall, color = subtle)
            }
            Icon(
                imageVector = if (showAdvanced) PulsoIcons.ExpandLess else PulsoIcons.ExpandMore,
                contentDescription = if (showAdvanced) "Collapse appearance tuning" else "Expand appearance tuning",
                tint = primary,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(visible = showAdvanced) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Header Style", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = onSurface)
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.05f)).padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    listOf(HeaderStyle.PROGRESSIVE_BLUR to "Default", HeaderStyle.FULL_WIDTH to "Full-Width", HeaderStyle.FLOATING_GLASS to "Floating")
                        .forEach { (style, shortLabel) ->
                            val selected = headerStyle == style
                            Box(
                                modifier = Modifier.weight(1f).heightIn(min = 38.dp).clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) primary.copy(alpha = 0.20f) else Color.Transparent)
                                    .clickable { onHeaderStyleChange(style) }.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(shortLabel, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) primary else subtle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                }

                Text("UI Font", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = onSurface)
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.05f)).padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    AppUiFont.entries.forEach { font ->
                        val selected = appUiFont == font
                        Box(
                            modifier = Modifier.weight(1f).heightIn(min = 38.dp).clip(RoundedCornerShape(9.dp))
                                .background(if (selected) primary.copy(alpha = 0.20f) else Color.Transparent)
                                .clickable { onAppUiFontChange(font) }.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(font.label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) primary else subtle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                if (liquidGlassEnabled) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                    Text("GLASS OPTICS", style = EditorialMicroLabel, color = subtle)
                    TuningSliderRow("Refraction", tuning.refractionPercent, primary, onSurface) { onTuningChange(tuning.copy(refractionPercent = it)) }
                    TuningSliderRow("Frost", tuning.frostPercent, primary, onSurface) { onTuningChange(tuning.copy(frostPercent = it)) }
                    ToggleRow(
                        title = "Chromatic Aberration",
                        subtitle = "RGB prism dispersion on glass rims",
                        checked = tuning.chromaticAberrationEnabled,
                        onSurface = onSurface,
                        subtle = subtle,
                        onCheckedChange = { onTuningChange(tuning.copy(chromaticAberrationEnabled = it)) }
                    )
                }

                if (backdropViz.enabled) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                    Text("BACKDROP VISUALIZER", style = EditorialMicroLabel, color = subtle)
                    TuningSliderRow("Background Blur", backdropViz.blurPercent, primary, onSurface) { onBackdropVizChange(backdropViz.copy(blurPercent = it)) }
                    TuningSliderRow("Dimness", backdropViz.dimPercent, primary, onSurface) { onBackdropVizChange(backdropViz.copy(dimPercent = it)) }
                    TuningSliderRow("Glow", backdropViz.glowPercent, primary, onSurface, maxPercent = 150) { onBackdropVizChange(backdropViz.copy(glowPercent = it)) }
                    TuningSliderRow("Animation Speed", backdropViz.speedPercent, primary, onSurface, maxPercent = 150) { onBackdropVizChange(backdropViz.copy(speedPercent = it)) }
                    TuningSliderRow("Sensitivity", backdropViz.sensitivityPercent, primary, onSurface, maxPercent = 150) { onBackdropVizChange(backdropViz.copy(sensitivityPercent = it)) }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onSurface: Color,
    subtle: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = subtle)
        }
        PulsoSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TuningSliderRow(label: String, valuePercent: Int, primary: Color, labelColor: Color, maxPercent: Int = 100, onValueChange: (Int) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = labelColor)
            Text("$valuePercent%", style = TabularTelemetry.copy(fontSize = 11.5.sp), color = primary)
        }
        PulsoSlider(value = valuePercent.toFloat(), onValueChange = { onValueChange(it.roundToInt().coerceIn(0, maxPercent)) }, valueRange = 0f..maxPercent.toFloat(), accentColor = primary)
    }
}
