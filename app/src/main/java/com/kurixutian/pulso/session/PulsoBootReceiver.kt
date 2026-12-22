package com.kurixutian.pulso.session

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.kurixutian.pulso.data.PulsoPreferences

class PulsoBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = PulsoPreferences(context)
        if (!prefs.isAutoStartOnBootEnabled() || !prefs.getMasterEnabled()) return
        runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, PulsoDspService::class.java).apply {
                    action = PulsoDspService.ACTION_START
                }
            )
        }
    }
}
