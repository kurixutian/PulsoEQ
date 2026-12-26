package com.kurixutian.pulso.session

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.kurixutian.pulso.MainActivity
import com.kurixutian.pulso.R
import com.kurixutian.pulso.data.EngineMode

internal object PulsoNotificationHelper {
    const val CHANNEL_ID = "pulso_dsp_status"
    const val CHANNEL_NAME = "Pulso EQ Engine"
    const val NOTIFICATION_ID = 2001

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Ongoing status for Pulso EQ global DSP engine"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun buildNotification(
        context: Context,
        snapshot: PulsoRuntimeSnapshot
    ): Notification {
        ensureChannel(context)

        val title = when {
            snapshot.himigBypassActive -> "Pulso EQ Bypassed — Himig Playing"
            !snapshot.activeConfig.masterEnabled -> "Pulso EQ Paused"
            else -> "Pulso EQ Active"
        }

        val modeLabel = if (snapshot.engineStatus.engineMode == EngineMode.GLOBAL_SESSION_0) {
            "Global Session 0"
        } else {
            val count = snapshot.engineStatus.attachedSessions.size
            "Per-App · $count active session${if (count == 1) "" else "s"}"
        }
        val text = "${snapshot.activeOutput.routeType.label} · ${snapshot.activeOutput.displayName} · $modeLabel"

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val toggleIntent = Intent(context, PulsoDspService::class.java).apply {
            action = PulsoDspService.ACTION_TOGGLE_MASTER
        }
        val togglePendingIntent = PendingIntent.getService(
            context,
            1,
            toggleIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggleLabel = if (snapshot.activeConfig.masterEnabled) "Pause" else "Resume"

        val stopIntent = Intent(context, PulsoDspService::class.java).apply {
            action = PulsoDspService.ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            context,
            2,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_pulso_eq)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .addAction(0, toggleLabel, togglePendingIntent)
            .addAction(0, "Stop", stopPendingIntent)
            .build()
    }

    fun updateNotification(context: Context, snapshot: PulsoRuntimeSnapshot) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(context, snapshot))
    }
}
