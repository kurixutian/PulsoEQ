package com.kurixutian.pulso.engine

import com.kurixutian.pulso.data.EngineMode
import com.kurixutian.pulso.engine.dsp.BypassReason
import com.kurixutian.pulso.engine.dsp.DspEngineStatus
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import kotlinx.coroutines.flow.StateFlow

enum class AudioEngineKind {
    NATIVE_DP,
    PRO_PCM
}

/**
 * Unified dual-engine contract allowing [NATIVE_DP] (`DynamicsProcessing`) and
 * [PRO_PCM] (clean-room Himig `PulsoPcmProcessor` + `AudioPlaybackCapture`)
 * to share session, config, and Himig auto-bypass orchestration cleanly.
 */
interface PulsoAudioEngine {
    val kind: AudioEngineKind
    val status: StateFlow<DspEngineStatus>
    suspend fun updateConfig(config: PulsoDspConfig)
    suspend fun updateVolumeFraction(volumeFraction: Float) {}
    suspend fun setExternalBypass(reason: BypassReason)
    suspend fun setEngineMode(mode: EngineMode)
    suspend fun onSessionOpened(sessionId: Int, packageName: String)
    suspend fun onSessionClosed(sessionId: Int, packageName: String)
    suspend fun updateUserExcludedPackages(packages: Set<String>)
    fun releaseAllSync()
}
