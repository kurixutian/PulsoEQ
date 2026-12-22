package com.kurixutian.pulso.engine

/**
 * Guarantees strict mutual exclusion between [AudioEngineKind.NATIVE_DP] and
 * [AudioEngineKind.PRO_PCM]: the outgoing engine is ALWAYS torn down synchronously
 * via [PulsoAudioEngine.releaseAllSync] before the incoming engine is activated.
 */
class EngineSwitcherCoordinator(
    private val createEngine: (AudioEngineKind) -> PulsoAudioEngine,
    private val onKindPersisted: (AudioEngineKind) -> Unit = {}
) {
    private var _activeEngine: PulsoAudioEngine? = null
    val activeEngine: PulsoAudioEngine? get() = _activeEngine

    val activeKind: AudioEngineKind? get() = _activeEngine?.kind

    @Synchronized
    fun ensureActive(kind: AudioEngineKind): PulsoAudioEngine {
        val current = _activeEngine
        if (current != null && current.kind == kind) return current

        // Strict no-double-DSP guarantee across engines.
        current?.releaseAllSync()
        _activeEngine = null

        val next = createEngine(kind)
        _activeEngine = next
        onKindPersisted(kind)
        return next
    }

    @Synchronized
    fun releaseActiveSync() {
        _activeEngine?.releaseAllSync()
        _activeEngine = null
    }
}
