package com.kurixutian.pulso.session

import com.kurixutian.pulso.data.AudioDeviceKeyHelper
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.dsp.DspEngineStatus
import com.kurixutian.pulso.engine.dsp.HalCapabilities
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.pcm.HalBufferInfo

enum class OutputRouteType(val label: String, val priority: Int) {
    SPEAKER("Speaker", 0),
    WIRED("Wired", 1),
    BLUETOOTH("Bluetooth", 2),
    USB_DAC("USB DAC", 3)
}

data class ActiveAudioOutput(
    val deviceKey: String = AudioDeviceKeyHelper.KEY_SPEAKER,
    val displayName: String = "This Device (Speaker)",
    val routeType: OutputRouteType = OutputRouteType.SPEAKER
)

data class OutputCandidate(
    val routeType: OutputRouteType,
    val rawName: String?
)

data class MediaSessionSnapshot(
    val packageName: String,
    val isPlayingOrBuffering: Boolean
)

data class PulsoRuntimeSnapshot(
    val isServiceRunning: Boolean = false,
    val engineStatus: DspEngineStatus = DspEngineStatus(),
    val activeOutput: ActiveAudioOutput = ActiveAudioOutput(),
    val himigBypassActive: Boolean = false,
    val activeMediaPackage: String? = null,
    val notificationAccessGranted: Boolean = false,
    val activeConfig: PulsoDspConfig = PulsoDspConfig(),
    val activeEngineKind: AudioEngineKind = AudioEngineKind.NATIVE_DP,
    val halCapabilities: HalCapabilities = HalCapabilities(),
    val halBufferInfo: HalBufferInfo = HalBufferInfo(),
    val pcmBufferSizeMs: Int = 0,
    val currentVolumeFraction: Float = 1f,
    val activeAutoHeadroomDb: Float = 0f,
    val proPcmReady: Boolean = false,
    val captureWarning: String? = null,
    val dumpPermissionGranted: Boolean = false,
    val dumpTrackingEnabled: Boolean = false
)

object AudioOutputPolicy {
    fun selectBestOutput(candidates: List<OutputCandidate>): ActiveAudioOutput {
        val chosen = candidates.maxByOrNull { it.routeType.priority }
            ?: return ActiveAudioOutput()
        val cleaned = AudioDeviceKeyHelper.sanitizeAudioDeviceName(chosen.rawName)
        return when (chosen.routeType) {
            OutputRouteType.USB_DAC -> ActiveAudioOutput(
                deviceKey = AudioDeviceKeyHelper.usbKey(cleaned),
                displayName = cleaned.ifBlank { "External USB DAC" },
                routeType = OutputRouteType.USB_DAC
            )
            OutputRouteType.BLUETOOTH -> ActiveAudioOutput(
                deviceKey = AudioDeviceKeyHelper.bluetoothKey(cleaned),
                displayName = cleaned.ifBlank { "Bluetooth Audio" },
                routeType = OutputRouteType.BLUETOOTH
            )
            OutputRouteType.WIRED -> ActiveAudioOutput(
                deviceKey = AudioDeviceKeyHelper.KEY_WIRED,
                displayName = cleaned.ifBlank { "Wired Headphones" },
                routeType = OutputRouteType.WIRED
            )
            OutputRouteType.SPEAKER -> ActiveAudioOutput()
        }
    }
}
