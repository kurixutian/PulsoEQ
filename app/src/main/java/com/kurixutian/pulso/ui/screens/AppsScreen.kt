package com.kurixutian.pulso.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.BuildConfig
import com.kurixutian.pulso.data.EngineMode
import com.kurixutian.pulso.data.HIMIG_EXCLUDED_PACKAGES
import com.kurixutian.pulso.data.ProfileResolutionPolicy
import com.kurixutian.pulso.session.DumpAudioSessionTracker
import com.kurixutian.pulso.ui.PulsoUiState
import com.kurixutian.pulso.ui.components.PulsoIcons
import com.kurixutian.pulso.ui.components.PulsoPillButton
import com.kurixutian.pulso.ui.components.PulsoSearchBar
import com.kurixutian.pulso.ui.components.PulsoSwitch
import com.kurixutian.pulso.ui.components.ReliabilityStatusCard
import com.kurixutian.pulso.ui.components.pulsoContentCard
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.PulsoAccentGreen
import com.kurixutian.pulso.ui.theme.PulsoWarningDark
import com.kurixutian.pulso.ui.theme.TabularTelemetry

@Composable
fun AppsScreen(
    state: PulsoUiState,
    onEngineModeChange: (EngineMode) -> Unit,
    onDumpTrackingChange: (Boolean) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onToggleExcludedApp: (String) -> Unit,
    onAssignAppProfile: (packageName: String, label: String) -> Unit,
    topContentPadding: Dp = 108.dp,
    bottomContentPadding: Dp = 120.dp,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val adbCommand = remember(context.packageName) { DumpAudioSessionTracker.adbGrantCommandFor(context.packageName) }
    var search by remember { mutableStateOf("") }

    val filtered = remember(state.installedApps, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) state.installedApps
        else state.installedApps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topContentPadding + 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "engine_mode") {
            Column(
                modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("ENGINE MODE", style = EditorialMicroLabel, color = primary)
                Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.05f)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    SegmentedPill("Per-App", state.engineMode == EngineMode.PER_APP, primary, Modifier.weight(1f)) { onEngineModeChange(EngineMode.PER_APP) }
                    SegmentedPill("Global Session 0", state.engineMode == EngineMode.GLOBAL_SESSION_0, primary, Modifier.weight(1f)) { onEngineModeChange(EngineMode.GLOBAL_SESSION_0) }
                }
                Text(
                    text = if (state.engineMode == EngineMode.PER_APP) "Attaches only to active app audio sessions."
                    else "Processes the entire mix. Himig Guard auto-bypasses when Himig plays.",
                    style = MaterialTheme.typography.bodySmall,
                    color = subtle
                )
                if (state.engineMode == EngineMode.PER_APP && state.runtime.engineStatus.attachedSessions.isNotEmpty()) {
                    state.runtime.engineStatus.attachedSessions.forEach { s ->
                        Text("• Session ${s.sessionId} · ${s.packageName}", style = TabularTelemetry.copy(fontSize = 11.sp), color = PulsoAccentGreen, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        item(key = "dump_tracking") {
            val granted = state.runtime.dumpPermissionGranted
            Column(
                modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ADVANCED TRACKING (DUMP)", style = EditorialMicroLabel, color = if (granted) PulsoAccentGreen else primary)
                        Text(if (granted) "Granted — polls AudioFlinger every 2.5s" else "Optional ADB/Shizuku grant tracks silent apps", style = MaterialTheme.typography.bodySmall, color = subtle)
                    }
                    PulsoSwitch(checked = state.dumpTrackingEnabled, onCheckedChange = onDumpTrackingChange)
                }
                if (!granted) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.045f)).padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(adbCommand, style = TabularTelemetry.copy(fontSize = 10.sp), color = Color.White.copy(alpha = 0.80f), modifier = Modifier.weight(1f))
                        IconButton(onClick = { clipboard.setText(AnnotatedString(adbCommand)) }, modifier = Modifier.size(48.dp)) {
                            Icon(PulsoIcons.Copy, contentDescription = "Copy ADB command", tint = primary, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }

        item(key = "himig_guard") {
            val guardColor = if (!state.runtime.notificationAccessGranted || state.runtime.himigBypassActive) PulsoWarningDark else PulsoAccentGreen
            Column(
                modifier = Modifier.fillMaxWidth().pulsoContentCard(shape = RoundedCornerShape(24.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(PulsoIcons.Shield, contentDescription = null, tint = guardColor, modifier = Modifier.size(17.dp))
                    Text("HIMIG AUTO-BYPASS GUARD", style = EditorialMicroLabel, color = guardColor)
                }
                Text(
                    text = when {
                        !state.runtime.notificationAccessGranted -> "Grant Notification Access so Pulso EQ stays bypassed when Himig plays."
                        state.runtime.himigBypassActive -> "Bypassed — Himig is actively playing right now."
                        else -> "Protected — monitoring MediaSessions with 1.5s debounce."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = subtle
                )
                if (!state.runtime.notificationAccessGranted) {
                    PulsoPillButton("Grant Notification Access", onOpenNotificationAccess, Modifier.fillMaxWidth(), filled = true, accentColor = guardColor)
                }
            }
        }

        item(key = "reliability") {
            ReliabilityStatusCard(state.runtime.notificationAccessGranted, state.batteryUnrestricted, state.notificationsAllowed, onOpenNotificationAccess, onOpenBatterySettings)
        }

        item(key = "exclusions_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("APP EXCLUSIONS & PROFILES", style = EditorialMicroLabel, color = primary, modifier = Modifier.padding(horizontal = 4.dp))
                val shownProtected = remember {
                    if (BuildConfig.DEBUG) HIMIG_EXCLUDED_PACKAGES.sorted()
                    else HIMIG_EXCLUDED_PACKAGES.filter { !it.endsWith(".debug") }.sorted()
                }
                shownProtected.forEach { pkg ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(PulsoWarningDark.copy(alpha = 0.10f)).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Himig (Protected)", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = PulsoWarningDark)
                            Text(pkg, style = TabularTelemetry.copy(fontSize = 10.5.sp), color = subtle)
                        }
                        Icon(PulsoIcons.Lock, contentDescription = "Permanently excluded", tint = PulsoWarningDark, modifier = Modifier.size(17.dp))
                    }
                }
                PulsoSearchBar(search, { search = it }, "Search installed apps")
            }
        }

        items(filtered, key = { it.packageName }) { app ->
            val excluded = app.packageName in state.userExcludedPackages
            val hasAppProfile = state.appProfiles.containsKey(ProfileResolutionPolicy.appGlobalKey(app.packageName))
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                        Text(app.label, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = if (hasAppProfile) "${app.packageName} · Assigned" else app.packageName,
                            style = TabularTelemetry.copy(fontSize = 10.5.sp),
                            color = if (hasAppProfile) PulsoAccentGreen else subtle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { onAssignAppProfile(app.packageName, app.label) }, enabled = !excluded, modifier = Modifier.size(48.dp)) {
                        Icon(PulsoIcons.BookmarkPlus, contentDescription = "Assign current EQ", tint = if (hasAppProfile) PulsoAccentGreen else Color.White.copy(alpha = 0.56f), modifier = Modifier.size(18.dp))
                    }
                    PulsoSwitch(checked = excluded, onCheckedChange = { onToggleExcludedApp(app.packageName) })
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.045f))
            }
        }
    }
}
