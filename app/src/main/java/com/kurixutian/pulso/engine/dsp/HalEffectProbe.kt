package com.kurixutian.pulso.engine.dsp

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import com.kurixutian.pulso.engine.pcm.HalBufferInfo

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

    /** Queries hardware audio output sample rate and frames-per-buffer from [AudioManager]. */
    fun probeBufferInfo(context: Context): HalBufferInfo = runCatching {
        val mgr = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return@runCatching HalBufferInfo()
        val sr = mgr.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 0
        val frames = mgr.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull() ?: 0
        HalBufferInfo(sampleRateHz = sr, framesPerBuffer = frames)
    }.getOrDefault(HalBufferInfo())
}
