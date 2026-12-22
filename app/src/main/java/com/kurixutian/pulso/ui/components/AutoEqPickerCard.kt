package com.kurixutian.pulso.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.data.AutoEqCatalog
import com.kurixutian.pulso.data.AutoEqCatalogEntry
import com.kurixutian.pulso.data.AutoEqOnlineClient
import com.kurixutian.pulso.data.AutoEqOnlineEntry
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.PulsoAccentGreen
import com.kurixutian.pulso.ui.theme.PulsoWarningDark
import com.kurixutian.pulso.ui.theme.TabularTelemetry

/**
 * Collapsible Liquid Glass AutoEQ picker that searches the live `jaakkopasanen/AutoEq`
 * GitHub database (5,000+ headphones & IEMs, cached 7 days) and falls back cleanly
 * to the built-in [AutoEqCatalog] when offline.
 */
@Composable
fun AutoEqPickerCard(
    onApplyOfflineEntry: (AutoEqCatalogEntry) -> Unit,
    onApplyOnlineEntry: (AutoEqOnlineEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant

    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var onlineEntries by remember { mutableStateOf<List<AutoEqOnlineEntry>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(expanded) {
        if (!expanded || onlineEntries != null || loading) return@LaunchedEffect
        loading = true
        loadError = null
        AutoEqOnlineClient.loadIndex(context.cacheDir)
            .onSuccess { onlineEntries = it }
            .onFailure { loadError = "Offline fallback active (${it.message ?: "no network"})" }
        loading = false
    }

    val liveList = onlineEntries
    val badgeColor = if (liveList != null) PulsoAccentGreen else PulsoWarningDark
    val badgeText = when {
        loading -> "Syncing…"
        liveList != null -> "Online · ${liveList.size}"
        else -> "Offline · ${AutoEqCatalog.entries.size}"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(shape = RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Collapsible dropdown trigger header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("AUTOEQ DATABASE", style = EditorialMicroLabel, color = primary)
                Text(
                    text = if (expanded) "Tap to collapse" else "Search 5,000+ headphones & IEMs",
                    style = MaterialTheme.typography.bodySmall,
                    color = subtle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(badgeColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(badgeText, style = TabularTelemetry.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold), color = badgeColor)
                }
                Icon(
                    imageVector = if (expanded) PulsoIcons.ExpandLess else PulsoIcons.ExpandMore,
                    contentDescription = if (expanded) "Collapse AutoEQ" else "Expand AutoEQ",
                    tint = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PulsoSearchBar(query, { query = it }, "e.g. CMF Buds 2, AirPods, HD 600…")

                if (loading) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = primary)
                        Text("Loading AutoEq database…", style = MaterialTheme.typography.bodySmall, color = subtle)
                    }
                }
                loadError?.let {
                    Text(it, style = TabularTelemetry.copy(fontSize = 10.5.sp), color = PulsoWarningDark)
                }

                if (liveList != null) {
                    val matches = remember(liveList, query) { AutoEqOnlineClient.search(liveList, query, limit = 15) }
                    if (matches.isEmpty()) {
                        Text(
                            "No AutoEq match for \"$query\". AutoEq only covers measured headphones & IEMs (most Bluetooth speakers aren't listed).",
                            style = MaterialTheme.typography.bodySmall,
                            color = subtle
                        )
                    } else {
                        matches.forEachIndexed { idx, item ->
                            if (idx > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                            CatalogRow(item.name, item.source) { onApplyOnlineEntry(item) }
                        }
                    }
                } else if (!loading) {
                    val matches = remember(query) { AutoEqCatalog.search(query).take(8) }
                    if (matches.isEmpty()) {
                        Text("No offline match. Connect to internet to search 5,000+ models.", style = MaterialTheme.typography.bodySmall, color = subtle)
                    } else {
                        matches.forEachIndexed { idx, item ->
                            if (idx > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                            CatalogRow(item.name, "${item.category} · ${item.bands.size} bands · ${item.preampDb} dB") {
                                onApplyOfflineEntry(item)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = TabularTelemetry.copy(fontSize = 10.5.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
