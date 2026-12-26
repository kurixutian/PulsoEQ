package com.kurixutian.pulso.engine.pcm

import com.kurixutian.pulso.data.EngineMode
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.PulsoAudioEngine
import com.kurixutian.pulso.engine.dsp.AttachedSessionInfo
import com.kurixutian.pulso.engine.dsp.BypassReason
import com.kurixutian.pulso.engine.dsp.DspEngineStatus
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [PulsoAudioEngine] adapter bridging [PulsoPcmProcessor] and a pluggable
 * [PcmCaptureTransport] (`AudioPlaybackCapture` today, Shizuku loopback later).
 */
class PulsoPcmEngineAdapter(
    private val transport: PcmCaptureTransport,
    private val processor: PulsoPcmProcessor = PulsoPcmProcessor(),
    private val onReleaseProjection: () -> Unit = {}
) : PulsoAudioEngine {
    override val kind: AudioEngineKind = AudioEngineKind.PRO_PCM

    private var currentConfig: PulsoDspConfig = PulsoDspConfig()
    private var externalBypass: BypassReason = BypassReason.NONE
    private var userExcludedPackages: Set<String> = emptySet()
    private var lastError: String? = null
    private var nonHimigMediaPlaying: Boolean = false
    private var bufferSizeMs: Int = 0

    private val _status = MutableStateFlow(DspEngineStatus(engineMode = EngineMode.GLOBAL_SESSION_0))
    override val status: StateFlow<DspEngineStatus> = _status.asStateFlow()

    fun setNonHimigMediaPlaying(playing: Boolean) {
        nonHimigMediaPlaying = playing
        transport.setNonHimigMediaPlaying(playing)
    }

    fun updateBufferSizeMs(ms: Int) {
        val safe = PcmBufferSizing.normalizeMs(ms)
        if (bufferSizeMs == safe) return
        bufferSizeMs = safe
        transport.setBufferSizeMs(safe)
        if (transport.isRunning) {
            transport.stopSync()
            if (resolveBypassReason() == BypassReason.NONE) {
                startCaptureIfNeeded()
            }
        }
        publishStatus()
    }

    fun reportError(error: String?) {
        lastError = error
        publishStatus()
    }

    fun startCaptureIfNeeded() {
        if (transport.isRunning) return
        transport.start(
            processor = processor,
            userExcludedPackages = userExcludedPackages,
            includeGames = false
        )
        publishStatus()
    }

    override suspend fun updateConfig(config: PulsoDspConfig) {
        currentConfig = config
        processor.updateConfig(config)
        val bypassed = resolveBypassReason() != BypassReason.NONE
        transport.setPaused(bypassed)
        if (!bypassed && !transport.isRunning) {
            startCaptureIfNeeded()
        } else {
            publishStatus()
        }
    }

    override suspend fun setExternalBypass(reason: BypassReason) {
        externalBypass = reason
        val bypassed = resolveBypassReason() != BypassReason.NONE
        transport.setPaused(bypassed)
        publishStatus()
    }

    override suspend fun setEngineMode(mode: EngineMode) {
        // Pro PCM always processes the captured global mix; ignore PER_APP mode cleanly.
        publishStatus()
    }

    override suspend fun onSessionOpened(sessionId: Int, packageName: String) {
        // Pro PCM uses UID-filtered capture rather than per-session AudioEffect handles.
    }

    override suspend fun onSessionClosed(sessionId: Int, packageName: String) {
        // No per-session AudioEffect handles held.
    }

    override suspend fun updateUserExcludedPackages(packages: Set<String>) {
        val changed = userExcludedPackages != packages
        userExcludedPackages = packages.filter { it.isNotBlank() }.toSet()
        if (changed && transport.isRunning) {
            // Restart capture so AudioPlaybackCaptureConfiguration rebuilds UID exclusions.
            transport.stopSync()
            if (resolveBypassReason() == BypassReason.NONE) {
                startCaptureIfNeeded()
            }
        }
        publishStatus()
    }

    override fun releaseAllSync() {
        transport.stopSync()
        processor.reset()
        onReleaseProjection()
        publishStatus()
    }

    private fun resolveBypassReason(): BypassReason = when {
        externalBypass != BypassReason.NONE -> externalBypass
        !currentConfig.masterEnabled -> BypassReason.USER_DISABLED
        else -> BypassReason.NONE
    }

    private fun publishStatus() {
        val reason = resolveBypassReason()
        val running = transport.isRunning
        val sessions = if (running) {
            listOf(
                AttachedSessionInfo(
                    sessionId = 0,
                    packageName = "Pro PCM Capture",
                    bandCount = if (currentConfig.peqMode) currentConfig.peqBands.size else currentConfig.safeBandCount,
                    isEnabled = reason == BypassReason.NONE,
                    errorMessage = lastError
                )
            )
        } else {
            emptyList()
        }
        _status.value = DspEngineStatus(
            engineMode = EngineMode.GLOBAL_SESSION_0,
            isEffectivelyActive = running && reason == BypassReason.NONE,
            bypassReason = reason,
            attachedSessions = sessions,
            activeBandCount = if (currentConfig.peqMode) currentConfig.peqBands.size else currentConfig.safeBandCount,
            limiterEnabled = currentConfig.limiterEnabled,
            lastError = lastError
        )
    }
}
