package com.kurixutian.pulso.engine.dsp

import com.kurixutian.pulso.data.EngineMode

enum class BypassReason {
    NONE,
    USER_DISABLED,
    HIMIG_PLAYING,
    AUDIO_ERROR
}

data class AttachedSessionInfo(
    val sessionId: Int,
    val packageName: String,
    val bandCount: Int,
    val isEnabled: Boolean,
    val errorMessage: String? = null
)

data class DspEngineStatus(
    val engineMode: EngineMode = EngineMode.PER_APP,
    val isEffectivelyActive: Boolean = false,
    val bypassReason: BypassReason = BypassReason.NONE,
    val attachedSessions: List<AttachedSessionInfo> = emptyList(),
    val activeBandCount: Int = 0,
    val limiterEnabled: Boolean = true,
    val lastError: String? = null
)
