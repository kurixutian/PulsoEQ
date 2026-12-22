package com.kurixutian.pulso.session

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.kurixutian.pulso.data.PulsoPreferences

class PulsoQsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val running = PulsoRuntimeBus.snapshot.value.isServiceRunning
        val intent = Intent(this, PulsoDspService::class.java).apply {
            action = if (running) PulsoDspService.ACTION_TOGGLE_MASTER else PulsoDspService.ACTION_START
        }
        runCatching {
            if (running) {
                startService(intent)
            } else {
                ContextCompat.startForegroundService(this, intent)
            }
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val prefs = PulsoPreferences(this)
        val snap = PulsoRuntimeBus.snapshot.value.let {
            if (it.isServiceRunning) it else it.copy(activeConfig = prefs.getActiveConfig())
        }
        val mapped = PulsoTileStateMapper.map(snap)
        tile.state = if (mapped.isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = mapped.label
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = mapped.subtitle
        }
        tile.updateTile()
    }

    companion object {
        fun requestRefresh(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, PulsoQsTileService::class.java)
                )
            }
        }
    }
}
