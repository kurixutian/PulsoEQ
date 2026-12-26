package com.kurixutian.pulso.session

import com.kurixutian.pulso.data.EngineMode
import com.kurixutian.pulso.engine.AudioEngineKind

/**
 * Metadata fingerprint used to gate `NotificationManager.notify()` and
 * `TileService.requestListeningState()` so slider/EQ gain drags never fire IPCs.
 */
data class NotificationMetaKey(
    val isServiceRunning: Boolean,
    val masterEnabled: Boolean,
    val himigBypassActive: Boolean,
    val deviceKey: String,
    val engineMode: EngineMode,
    val attachedCount: Int,
    val activeEngineKind: AudioEngineKind
) {
    companion object {
        fun from(snapshot: PulsoRuntimeSnapshot): NotificationMetaKey = NotificationMetaKey(
            isServiceRunning = snapshot.isServiceRunning,
            masterEnabled = snapshot.activeConfig.masterEnabled,
            himigBypassActive = snapshot.himigBypassActive,
            deviceKey = snapshot.activeOutput.deviceKey,
            engineMode = snapshot.engineStatus.engineMode,
            attachedCount = snapshot.engineStatus.attachedSessions.size,
            activeEngineKind = snapshot.activeEngineKind
        )
    }
}
