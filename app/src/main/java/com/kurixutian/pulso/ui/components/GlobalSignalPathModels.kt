package com.kurixutian.pulso.ui.components

import com.kurixutian.pulso.data.EngineMode
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.math.AudioPipelineMode
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.session.PulsoRuntimeSnapshot
import java.util.Locale
import kotlin.math.abs

data class SignalPathStageModel(
    val title: String,
    val primary: String,
    val secondary: String
)

data class GlobalSignalPathModel(
    val headerTitle: String,
    val isWarning: Boolean,
    val isActive: Boolean,
    val stage1: SignalPathStageModel,
    val stage2: SignalPathStageModel,
    val stage3: SignalPathStageModel,
    val stage4: SignalPathStageModel
)

/**
 * Pure Kotlin formatter for Global Pulso Signal Path telemetry stages.
 * Zero Android imports so formatting logic is directly JVM unit-testable.
 */
object GlobalSignalPathModels {
    fun build(runtime: PulsoRuntimeSnapshot, config: PulsoDspConfig): GlobalSignalPathModel {
        val isProPcm = runtime.activeEngineKind == AudioEngineKind.PRO_PCM
        val engineLabel = if (isProPcm) "Pro PCM" else "Native DP"
        val sessionModeLabel = if (runtime.engineStatus.engineMode == EngineMode.GLOBAL_SESSION_0) {
            "Global Session 0"
        } else {
            "Per-App Pool"
        }
        val dumpNote = if (runtime.dumpTrackingEnabled) {
            if (runtime.dumpPermissionGranted) " · DUMP On" else " · DUMP Needs Grant"
        } else ""

        val stage1Primary = when {
            runtime.himigBypassActive -> "Bypassed — Himig Playing"
            !runtime.activeMediaPackage.isNullOrBlank() -> runtime.activeMediaPackage
            isProPcm -> "AudioPlaybackCapture Mix"
            runtime.engineStatus.engineMode == EngineMode.GLOBAL_SESSION_0 -> "System Output Mix"
            else -> "Waiting for Media Session"
        }
        val stage1Secondary = buildString {
            append("$engineLabel · $sessionModeLabel")
            append(if (runtime.notificationAccessGranted) " · Guard Armed" else " · No Notif Access")
            append(dumpNote)
        }

        val eqLabel = if (config.peqMode) {
            "PEQ ${config.safeResolutionBands}-Band Biquad"
        } else {
            "${config.safeBandCount}-Band Graphic EQ"
        }
        val splitLabel = if (config.channelSplitEnabled) " · L/R Split" else ""
        val toneLabel = if (config.tone.enabled) "Tone On" else "Tone Off"
        val balLabel = when {
            abs(config.balance) < 0.01f -> "Center"
            config.balance < 0f -> String.format(Locale.US, "L %.0f%%", -config.balance * 100f)
            else -> String.format(Locale.US, "R %.0f%%", config.balance * 100f)
        }
        val spatialParts = buildList {
            if (config.spatial.stereoExpandPercent > 0) add("Expand ${config.spatial.stereoExpandPercent}%")
            if (config.spatial.crossfeedEnabled) add("Crossfeed")
            if (config.spatial.monoDownmix) add("Mono")
            if (config.spatial.reverb.enabled) add("Reverb ${config.spatial.reverb.preset}")
        }
        val stage2Secondary = buildString {
            if (config.peqMode) append("${config.peqBands.count { it.enabled }} active · ")
            append("$toneLabel · Preamp ${String.format(Locale.US, "%+.1f dB", config.preampDb)} · Bal $balLabel")
            if (spatialParts.isNotEmpty()) append(" · ${spatialParts.joinToString(", ")}")
        }

        val pipeLabel = when (config.pipelineMode) {
            AudioPipelineMode.CONTROLLED -> "PreEQ Only"
            AudioPipelineMode.TRANSPARENT -> "PostEQ Only"
            AudioPipelineMode.MAXIMUM -> "Pre+Post Split"
        }
        val stage3Primary = if (isProPcm) {
            "Pulso Pro PCM (1:1 Himig DSP)"
        } else {
            "DynamicsProcessing (API 28+)"
        }
        val stage3Secondary = if (isProPcm) {
            buildString {
                append(if (config.limiterEnabled) "tanh Limiter" else "Limiter Off")
                val bufLabel = if (runtime.pcmBufferSizeMs <= 0) "Auto" else "${runtime.pcmBufferSizeMs} ms"
                append(" · Buf $bufLabel")
                if (runtime.captureWarning != null) append(" · Capture Note")
                runtime.engineStatus.lastError?.let { append(" · Err: $it") }
            }
        } else {
            buildString {
                append(pipeLabel)
                append(if (config.mbc.enabled) " · MBC On" else " · MBC Off")
                append(" · Lim ${if (config.limiterEnabled) String.format(Locale.US, "%.1f dB", config.limiterThresholdDb) else "Off"}")
                append(" · ${runtime.engineStatus.attachedSessions.size} sess")
                if (runtime.halBufferInfo.isValid) append(" · HAL ${runtime.halBufferInfo.formatLabel()}")
                val caps = runtime.halCapabilities
                if (caps.hasEnvReverb || caps.hasVirtualizer) {
                    val halList = buildList {
                        if (caps.hasEnvReverb) add("Rev")
                        if (caps.hasVirtualizer) add("Virt")
                    }
                    append(" · HAL ${halList.joinToString("+")}")
                }
                runtime.engineStatus.lastError?.let { append(" · Err: $it") }
            }
        }

        return GlobalSignalPathModel(
            headerTitle = if (runtime.himigBypassActive) "Himig Auto-Bypass Active" else "$engineLabel Pipeline",
            isWarning = runtime.himigBypassActive,
            isActive = runtime.isServiceRunning && runtime.engineStatus.isEffectivelyActive && !runtime.himigBypassActive,
            stage1 = SignalPathStageModel("1 · Source & Session", stage1Primary, stage1Secondary),
            stage2 = SignalPathStageModel("2 · Pulso Math Engine", "$eqLabel$splitLabel", stage2Secondary),
            stage3 = SignalPathStageModel(
                if (isProPcm) "3 · Pro PCM Processor" else "3 · Android DynamicsProcessing",
                stage3Primary,
                stage3Secondary
            ),
            stage4 = SignalPathStageModel(
                "4 · Output Route",
                runtime.activeOutput.displayName,
                "${runtime.activeOutput.routeType.label} · Key: ${runtime.activeOutput.deviceKey}"
            )
        )
    }
}
