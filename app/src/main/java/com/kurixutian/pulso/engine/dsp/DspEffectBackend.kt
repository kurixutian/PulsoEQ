package com.kurixutian.pulso.engine.dsp

import com.kurixutian.pulso.engine.math.SampledDspPlan
import kotlinx.coroutines.CancellationException

interface DspEffectBackend {
    val sessionId: Int
    val bandCount: Int
    fun applyPlan(plan: SampledDspPlan)
    fun setEnabled(enabled: Boolean)
    fun isEnabled(): Boolean
    fun release()
}

fun interface DspBackendFactory {
    fun create(sessionId: Int, bandFrequenciesHz: List<Float>): DspEffectBackend
}

internal fun DspEffectBackend.releaseSafely() {
    try {
        release()
    } catch (_: Throwable) {
        // Best-effort HAL cleanup.
    }
}

internal inline fun runBackendCallSafely(
    onError: (String) -> Unit,
    opName: String,
    block: () -> Unit
): Boolean = try {
    block()
    true
} catch (ce: CancellationException) {
    throw ce
} catch (t: Throwable) {
    onError(t.message ?: t::class.simpleName ?: "$opName failed")
    false
}
