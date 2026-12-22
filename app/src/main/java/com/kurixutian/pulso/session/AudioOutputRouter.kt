package com.kurixutian.pulso.session

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

/**
 * Tracks active media output route using `AudioManager.getDevicesForAttributes()`
 * on API 33+ and prioritized `getDevices(GET_DEVICES_OUTPUTS)` on API 28–32.
 */
class AudioOutputRouter(context: Context) {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var callback: AudioDeviceCallback? = null
    private var onOutputChanged: ((ActiveAudioOutput) -> Unit)? = null
    private var lastOutput: ActiveAudioOutput? = null

    fun start(onOutputChanged: (ActiveAudioOutput) -> Unit) {
        if (this.callback != null) return
        this.onOutputChanged = onOutputChanged
        val manager = audioManager ?: return

        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                refresh()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                refresh()
            }
        }
        callback = cb
        runCatching { manager.registerAudioDeviceCallback(cb, null) }
        refresh()
    }

    fun stop() {
        val cb = callback ?: return
        callback = null
        onOutputChanged = null
        lastOutput = null
        runCatching { audioManager?.unregisterAudioDeviceCallback(cb) }
    }

    fun refresh(): ActiveAudioOutput {
        val manager = audioManager ?: return ActiveAudioOutput()
        val devices: List<AudioDeviceInfo> = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                manager.getAudioDevicesForAttributes(attrs).takeIf { it.isNotEmpty() }
                    ?: manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
            } else {
                manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
            }
        }.getOrDefault(emptyList())

        val candidates = devices.mapNotNull(::toCandidate)
        val output = AudioOutputPolicy.selectBestOutput(candidates)
        if (output != lastOutput) {
            lastOutput = output
            onOutputChanged?.invoke(output)
        }
        return output
    }

    private fun toCandidate(device: AudioDeviceInfo): OutputCandidate? {
        val routeType = when (device.type) {
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET -> OutputRouteType.USB_DAC
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER -> OutputRouteType.BLUETOOTH
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_LINE_ANALOG,
            AudioDeviceInfo.TYPE_LINE_DIGITAL -> OutputRouteType.WIRED
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> OutputRouteType.SPEAKER
            else -> return null
        }
        val rawName = device.productName?.toString()
        return OutputCandidate(routeType = routeType, rawName = rawName)
    }
}
