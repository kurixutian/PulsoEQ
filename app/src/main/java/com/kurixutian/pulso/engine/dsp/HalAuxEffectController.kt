package com.kurixutian.pulso.engine.dsp

import android.media.audiofx.AudioEffect
import android.media.audiofx.EnvironmentalReverb
import android.media.audiofx.Virtualizer
import com.kurixutian.pulso.engine.pcm.ReverbConfig
import com.kurixutian.pulso.engine.pcm.SpatialDspConfig
import kotlin.math.roundToInt

/**
 * Optional Native-Engine fallback attaching Android HAL [EnvironmentalReverb]
 * and [Virtualizer] to active session IDs only when [HalCapabilities] confirms support.
 */
@Suppress("DEPRECATION")
class HalAuxEffectController(
    private val capabilities: HalCapabilities = HalEffectProbe.probe()
) {
    private class SessionAux(
        var envReverb: EnvironmentalReverb? = null,
        var virtualizer: Virtualizer? = null
    )

    private val attached = linkedMapOf<Int, SessionAux>()

    @Volatile
    var lastError: String? = null
        private set

    fun sync(
        sessionIds: Collection<Int>,
        spatial: SpatialDspConfig,
        active: Boolean
    ) {
        val wantReverb = active && capabilities.hasEnvReverb && spatial.reverb.enabled && spatial.reverb.mix > 0.005f
        val wantVirt = active && capabilities.hasVirtualizer && spatial.stereoExpandPercent > 0

        if (!wantReverb && !wantVirt) {
            lastError = null
            releaseAllSync()
            return
        }

        lastError = null
        val desired = sessionIds.toSet()
        val stale = attached.keys.filter { it !in desired }
        stale.forEach { id -> attached.remove(id)?.let(::releaseAux) }

        for (sessionId in desired) {
            val aux = attached.getOrPut(sessionId) { SessionAux() }
            if (wantReverb) {
                applyReverb(sessionId, aux, spatial.reverb)
            } else {
                releaseReverb(aux)
            }
            if (wantVirt) {
                applyVirtualizer(sessionId, aux, spatial.stereoExpandPercent)
            } else {
                releaseVirtualizer(aux)
            }
        }
    }

    fun releaseSession(sessionId: Int) {
        attached.remove(sessionId)?.let(::releaseAux)
    }

    fun releaseAllSync() {
        val copy = synchronized(this) {
            val list = attached.values.toList()
            attached.clear()
            list
        }
        copy.forEach(::releaseAux)
        lastError = null
    }

    private fun applyReverb(sessionId: Int, aux: SessionAux, cfg: ReverbConfig) {
        try {
            val rev = aux.envReverb ?: EnvironmentalReverb(PRIORITY, sessionId).also { aux.envReverb = it }
            // On global session 0, an auxiliary-only reverb receives zero audio from third-party apps.
            val connectMode = runCatching { rev.descriptor?.connectMode }.getOrNull()
            if (sessionId == 0 && connectMode == AudioEffect.EFFECT_AUXILIARY) {
                lastError = "HAL only exposes auxiliary reverb on global mix (no insert reverb)."
                releaseReverb(aux)
                return
            }

            val mix = cfg.mix.coerceIn(0f, 1f)
            val size = cfg.size.coerceIn(0f, 1f)
            val damp = cfg.damp.coerceIn(0f, 1f)
            val preDelay = cfg.preDelay.coerceIn(0f, 1f)
            val fade = cfg.fade.coerceIn(0f, 1f)

            // Safe AOSP/LVM bounds (some OEM forks reject decayHFRatio > 1000 or positive levels).
            setRevParam("roomLevel") { rev.setRoomLevel((-3000f + mix * 2500f).roundToInt().coerceIn(-9000, 0).toShort()) }
            setRevParam("roomHFLevel") { rev.setRoomHFLevel((-2000f + (1f - damp) * 1800f).roundToInt().coerceIn(-9000, 0).toShort()) }
            setRevParam("decayTime") { rev.setDecayTime((200f + (size * 0.6f + fade * 0.4f) * 3800f).roundToInt().coerceIn(100, 7000)) }
            setRevParam("decayHFRatio") { rev.setDecayHFRatio((400f + (1f - damp) * 600f).roundToInt().coerceIn(100, 1000).toShort()) }
            setRevParam("reflectionsDelay") { rev.setReflectionsDelay((preDelay * 90f).roundToInt().coerceIn(0, 90)) }
            setRevParam("reflectionsLevel") { rev.setReflectionsLevel((-4000f + cfg.preDelayMix.coerceIn(0f, 1f) * 3000f).roundToInt().coerceIn(-9000, 0).toShort()) }
            setRevParam("reverbLevel") { rev.setReverbLevel((-3000f + mix * 3000f).roundToInt().coerceIn(-9000, 0).toShort()) }
            setRevParam("reverbDelay") { rev.setReverbDelay((10f + size * 60f).roundToInt().coerceIn(0, 100)) }
            setRevParam("diffusion") { rev.setDiffusion((size * 1000f).roundToInt().coerceIn(0, 1000).toShort()) }
            setRevParam("density") { rev.setDensity((500f + size * 500f).roundToInt().coerceIn(0, 1000).toShort()) }
            rev.enabled = true
        } catch (t: Throwable) {
            lastError = "envReverb: ${t.message ?: t::class.simpleName}"
            releaseReverb(aux)
        }
    }

    private inline fun setRevParam(name: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            throw IllegalArgumentException("$name (${t.message ?: t::class.simpleName})", t)
        }
    }

    private fun applyVirtualizer(sessionId: Int, aux: SessionAux, expandPercent: Int) {
        try {
            val virt = aux.virtualizer ?: Virtualizer(PRIORITY, sessionId).also { aux.virtualizer = it }
            if (runCatching { virt.strengthSupported }.getOrDefault(false)) {
                val strength = (expandPercent.coerceIn(0, 100) * 10).coerceIn(0, 1000).toShort()
                virt.setStrength(strength)
            }
            // Prefer binaural mode so Bluetooth/wired headphones engage audible widening.
            runCatching { virt.forceVirtualizationMode(Virtualizer.VIRTUALIZATION_MODE_BINAURAL) }
            virt.enabled = true
        } catch (t: Throwable) {
            lastError = "virtualizer: ${t.message ?: t::class.simpleName}"
            releaseVirtualizer(aux)
        }
    }

    private fun releaseAux(aux: SessionAux) {
        releaseReverb(aux)
        releaseVirtualizer(aux)
    }

    private fun releaseReverb(aux: SessionAux) {
        aux.envReverb?.let {
            runCatching { it.enabled = false }
            runCatching { it.release() }
        }
        aux.envReverb = null
    }

    private fun releaseVirtualizer(aux: SessionAux) {
        aux.virtualizer?.let {
            runCatching { it.enabled = false }
            runCatching { it.release() }
        }
        aux.virtualizer = null
    }

    companion object {
        private const val PRIORITY = 0
    }
}
