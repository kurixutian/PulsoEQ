package com.kurixutian.pulso.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurixutian.pulso.ui.theme.EditorialMicroLabel
import com.kurixutian.pulso.ui.theme.PulsoAccentGreen
import com.kurixutian.pulso.ui.theme.PulsoWarningDark

@Composable
fun ReliabilityStatusCard(
    notificationAccessGranted: Boolean,
    batteryUnrestricted: Boolean,
    notificationsAllowed: Boolean,
    onOpenNotificationAccess: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val okCount = listOf(notificationAccessGranted, batteryUnrestricted, notificationsAllowed).count { it }
    val allOk = okCount == 3
    var expanded by rememberSaveable(allOk) { mutableStateOf(!allOk) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(shape = RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("RELIABILITY & GUARD", style = EditorialMicroLabel, color = primary)
                Text(
                    text = if (allOk) "All 3 checks OK" else "$okCount/3 checks ready · Tap to review",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (allOk) PulsoAccentGreen else PulsoWarningDark
                )
            }
            Icon(
                imageVector = if (expanded) PulsoIcons.ExpandLess else PulsoIcons.ExpandMore,
                contentDescription = if (expanded) "Collapse reliability checks" else "Expand reliability checks",
                tint = if (allOk) PulsoAccentGreen else PulsoWarningDark,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadinessRow(
                    title = "Himig Auto-Bypass Guard",
                    subtitle = if (notificationAccessGranted) "Notification Access active" else "Needed to detect Himig playback",
                    ok = notificationAccessGranted,
                    actionLabel = if (notificationAccessGranted) "OK" else "Grant",
                    onClick = onOpenNotificationAccess
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                ReadinessRow(
                    title = "Background Stability",
                    subtitle = if (batteryUnrestricted) "Battery unrestricted" else "Set Unrestricted for HyperOS/OEM killers",
                    ok = batteryUnrestricted,
                    actionLabel = if (batteryUnrestricted) "OK" else "Open",
                    onClick = onOpenBatterySettings
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                ReadinessRow(
                    title = "Service Notifications",
                    subtitle = if (notificationsAllowed) "Status notification allowed" else "Allow notifications for foreground DSP",
                    ok = notificationsAllowed,
                    actionLabel = if (notificationsAllowed) "OK" else "Allow",
                    onClick = onOpenBatterySettings
                )
                Text(
                    text = "On HyperOS/MIUI, also enable Autostart if the OS kills it overnight.",
                    style = MaterialTheme.typography.bodySmall,
                    color = subtle.copy(alpha = 0.72f)
                )
            }
        }
    }
}

@Composable
private fun ReadinessRow(title: String, subtitle: String, ok: Boolean, actionLabel: String, onClick: () -> Unit) {
    val tint = if (ok) PulsoAccentGreen else PulsoWarningDark
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (ok) PulsoIcons.CheckCircle else PulsoIcons.AlertTriangle,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.White)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = actionLabel,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = tint,
            modifier = Modifier
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f))
                .clickable(enabled = !ok, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
