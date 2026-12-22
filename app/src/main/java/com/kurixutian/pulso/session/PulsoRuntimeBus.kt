package com.kurixutian.pulso.session

import com.kurixutian.pulso.engine.math.PulsoDspConfig
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Lightweight decoupled state bus connecting PulsoDspService,
 * PulsoNotificationListenerService, and Compose UI without fragile service binding.
 */
object PulsoRuntimeBus {
    private val _snapshot = MutableStateFlow(PulsoRuntimeSnapshot())
    val snapshot: StateFlow<PulsoRuntimeSnapshot> = _snapshot.asStateFlow()

    private val _mediaSessions = MutableStateFlow<List<MediaSessionSnapshot>>(emptyList())
    val mediaSessions: StateFlow<List<MediaSessionSnapshot>> = _mediaSessions.asStateFlow()

    private val _liveConfigUpdates = MutableSharedFlow<PulsoDspConfig>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val liveConfigUpdates: SharedFlow<PulsoDspConfig> = _liveConfigUpdates.asSharedFlow()

    fun updateSnapshot(transform: (PulsoRuntimeSnapshot) -> PulsoRuntimeSnapshot) {
        _snapshot.update(transform)
    }

    fun publishMediaSessions(sessions: List<MediaSessionSnapshot>) {
        _mediaSessions.value = sessions
    }

    fun pushLiveConfig(config: PulsoDspConfig) {
        _liveConfigUpdates.tryEmit(config)
    }

    fun setNotificationAccessGranted(granted: Boolean) {
        _snapshot.update { it.copy(notificationAccessGranted = granted) }
    }
}
