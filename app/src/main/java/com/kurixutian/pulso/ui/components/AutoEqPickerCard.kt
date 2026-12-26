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
 * Collapsible matte-frosted AutoEQ picker backed by the bundled compressed offline index
 * (`assets/autoeq_index.tsv.gz`) with optional live `jaakkopasanen/AutoEq` online search.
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
    var loadingOnline by remember { mutableStateOf(false) }
    var offlineEntries by remember { mutableStateOf(AutoEqCatalog.entries) }
    var onlineEntries by remember { mutableStateOf<List<AutoEqOnlineEntry>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        offlineEntries = AutoEqCatalog.loadFromAssets(context)
    }

    LaunchedEffect(expanded) {
        if (!expanded || onlineEntries != null || loadingOnline) return@LaunchedEffect
        loadingOnline = true
        loadError = null
        AutoEqOnlineClient.loadIndex(context.cacheDir)
            .onSuccess { onlineEntries = it }
            .onFailure { loadError = "Offline index active (${it.message ?: "no network"})" }
        loadingOnline = false
    }

    val liveList = onlineEntries
    val badgeColor = if (liveList != null) PulsoAccentGreen else PulsoWarningDark
    val badgeText = when {
        loadingOnline -> "Syncing…"
        liveList != null -> "Online · ${liveList.size}"
        else -> "Offline · ${offlineEntries.size}"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pulsoContentCard(shape = RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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
                    text = if (expanded) "Tap to collapse" else "Search ${offlineEntries.size} offline · online AutoEQ supported",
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
                PulsoSearchBar(query, { query = it }, "e.g. Sony XM5, Moondrop, Harman…")

                if (loadingOnline) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = primary)
                        Text("Syncing online AutoEQ index… showing ${offlineEntries.size} offline", style = MaterialTheme.typography.bodySmall, color = subtle)
                    }
                }
                loadError?.let {
                    Text(it, style = TabularTelemetry.copy(fontSize = 10.5.sp), color = PulsoWarningDark)
                }

                val offlineMatches = remember(offlineEntries, query) {
                    AutoEqCatalog.search(query, offlineEntries, limit = 12)
                }
                val onlineMatches = remember(liveList, query, offlineMatches) {
                    if (liveList == null) emptyList()
                    else {
                        val seen = offlineMatches.map { it.name.lowercase() }.toSet()
                        AutoEqOnlineClient.search(liveList, query, limit = 18)
                            .filterNot { it.name.lowercase() in seen }
                            .take(12)
                    }
                }

                if (offlineMatches.isEmpty() && onlineMatches.isEmpty()) {
                    Text(
                        if (liveList == null) "No offline match for \"$query\". Connect to search online AutoEQ."
                        else "No AutoEQ match for \"$query\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = subtle
                    )
                } else {
                    var rendered = 0
                    offlineMatches.take(if (onlineMatches.isNotEmpty()) 6 else 12).forEach { item ->
                        if (rendered++ > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                        val brandPrefix = if (item.brand.isNotEmpty() && !item.name.startsWith(item.brand, ignoreCase = true)) "${item.brand} · " else ""
                        CatalogRow(
                            title = item.name,
                            subtitle = "Offline · ${brandPrefix}${item.category} · ${item.bands.size}B · ${item.preampDb} dB"
                        ) { onApplyOfflineEntry(item) }
                    }
                    onlineMatches.forEach { item ->
                        if (rendered++ > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                        CatalogRow(item.name, "Online · ${item.source}") { onApplyOnlineEntry(item) }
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
