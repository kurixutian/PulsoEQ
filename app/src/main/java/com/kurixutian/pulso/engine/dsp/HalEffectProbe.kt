package com.kurixutian.pulso.engine.dsp

import android.media.audiofx.AudioEffect

data class HalCapabilities(
    val hasDynamicsProcessing: Boolean = false,
    val hasEnvReverb: Boolean = false,
    val hasVirtualizer: Boolean = false
)

/**
 * Queries OEM Audio HAL effect descriptors once defensively so Pulso EQ never
 * attaches unsupported effects or displays fake native sliders.
 */
object HalEffectProbe {
    @Volatile
    private var cached: HalCapabilities? = null

    fun probe(): HalCapabilities {
        cached?.let { return it }
        val result = runCatching {
            val descriptors = AudioEffect.queryEffects() ?: return@runCatching HalCapabilities()
            var hasDp = false
            var hasEnvRev = false
            var hasVirt = false
            for (d in descriptors) {
                when (d.type) {
                    AudioEffect.EFFECT_TYPE_DYNAMICS_PROCESSING -> hasDp = true
                    AudioEffect.EFFECT_TYPE_ENV_REVERB -> hasEnvRev = true
                    AudioEffect.EFFECT_TYPE_VIRTUALIZER -> hasVirt = true
                }
            }
            HalCapabilities(
                hasDynamicsProcessing = hasDp,
                hasEnvReverb = hasEnvRev,
                hasVirtualizer = hasVirt
            )
        }.getOrDefault(HalCapabilities())
        cached = result
        return result
    }
}
