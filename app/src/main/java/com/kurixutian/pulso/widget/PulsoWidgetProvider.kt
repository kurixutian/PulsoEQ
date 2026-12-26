package com.kurixutian.pulso.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.kurixutian.pulso.MainActivity
import com.kurixutian.pulso.R
import com.kurixutian.pulso.data.PulsoPreferences
import com.kurixutian.pulso.session.PulsoDspService
import com.kurixutian.pulso.session.PulsoRuntimeBus

/** 2×1 compact Pulso EQ toggle widget matching Wave 9C matte dark AMOLED styling. */
class PulsoWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        PulsoWidgetUpdater.updateCompact(context, manager, appWidgetIds)
    }
}

/** 4×1 wide status bar Pulso EQ widget with device, preset, engine badge, and quick toggle. */
class PulsoWideWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        PulsoWidgetUpdater.updateWide(context, manager, appWidgetIds)
    }
}

object PulsoWidgetUpdater {
    fun requestUpdate(context: Context) {
        runCatching {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val compactIds = manager.getAppWidgetIds(ComponentName(appCtx, PulsoWidgetProvider::class.java))
            if (compactIds.isNotEmpty()) updateCompact(appCtx, manager, compactIds)
            val wideIds = manager.getAppWidgetIds(ComponentName(appCtx, PulsoWideWidgetProvider::class.java))
            if (wideIds.isNotEmpty()) updateWide(appCtx, manager, wideIds)
        }
    }

    internal fun updateCompact(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val state = resolveDisplayState(context)
        val openAppPi = buildOpenAppIntent(context, requestCode = 4101)
        val togglePi = buildToggleIntent(context, state.status, requestCode = 4102)

        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_pulso_compact).apply {
                setTextViewText(R.id.widget_title, state.title)
                setTextViewText(R.id.widget_status, state.statusLine)
                setTextViewText(R.id.widget_detail, state.compactLabel)
                setImageViewResource(R.id.widget_status_dot, statusDotDrawable(state.status))
                setTextViewText(R.id.widget_btn_toggle, toggleLabel(state.status))
                setInt(
                    R.id.widget_btn_toggle,
                    "setBackgroundResource",
                    if (state.isToggleOn) R.drawable.widget_pulso_btn_active else R.drawable.widget_pulso_btn_inactive
                )
                setOnClickPendingIntent(R.id.widget_root, openAppPi)
                setOnClickPendingIntent(R.id.widget_btn_toggle, togglePi)
            }
            manager.updateAppWidget(id, views)
        }
    }

    internal fun updateWide(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val state = resolveDisplayState(context)
        val openAppPi = buildOpenAppIntent(context, requestCode = 4201)
        val togglePi = buildToggleIntent(context, state.status, requestCode = 4202)

        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_pulso_wide).apply {
                setTextViewText(R.id.widget_title, state.title)
                setTextViewText(R.id.widget_engine_badge, state.engineBadge)
                setTextViewText(R.id.widget_status, state.statusLine)
                setTextViewText(R.id.widget_detail, state.detailLine)
                setImageViewResource(R.id.widget_status_dot, statusDotDrawable(state.status))
                setTextViewText(R.id.widget_btn_toggle, toggleLabel(state.status))
                setInt(
                    R.id.widget_btn_toggle,
                    "setBackgroundResource",
                    if (state.isToggleOn) R.drawable.widget_pulso_btn_active else R.drawable.widget_pulso_btn_inactive
                )
                setOnClickPendingIntent(R.id.widget_root, openAppPi)
                setOnClickPendingIntent(R.id.widget_btn_open, openAppPi)
                setOnClickPendingIntent(R.id.widget_btn_toggle, togglePi)
            }
            manager.updateAppWidget(id, views)
        }
    }

    private fun resolveDisplayState(context: Context): PulsoWidgetDisplayState {
        val prefs = PulsoPreferences(context)
        val snap = PulsoRuntimeBus.snapshot.value.let {
            if (it.isServiceRunning) it else it.copy(activeConfig = prefs.getActiveConfig())
        }
        return PulsoWidgetStateFormatter.format(snap)
    }

    private fun statusDotDrawable(status: PulsoWidgetStatus): Int = when (status) {
        PulsoWidgetStatus.ACTIVE -> R.drawable.widget_dot_active
        PulsoWidgetStatus.BYPASSED_HIMIG -> R.drawable.widget_dot_bypass
        PulsoWidgetStatus.PAUSED, PulsoWidgetStatus.STOPPED -> R.drawable.widget_dot_idle
    }

    private fun toggleLabel(status: PulsoWidgetStatus): String = when (status) {
        PulsoWidgetStatus.ACTIVE -> "ON"
        PulsoWidgetStatus.BYPASSED_HIMIG -> "HOLD"
        PulsoWidgetStatus.PAUSED -> "OFF"
        PulsoWidgetStatus.STOPPED -> "START"
    }

    private fun buildOpenAppIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, requestCode, intent, flags)
    }

    private fun buildToggleIntent(context: Context, status: PulsoWidgetStatus, requestCode: Int): PendingIntent {
        val running = status != PulsoWidgetStatus.STOPPED
        val intent = Intent(context, PulsoDspService::class.java).apply {
            action = if (running) PulsoDspService.ACTION_TOGGLE_MASTER else PulsoDspService.ACTION_START
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return if (!running && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(context, requestCode, intent, flags)
        } else {
            PendingIntent.getService(context, requestCode, intent, flags)
        }
    }
}
