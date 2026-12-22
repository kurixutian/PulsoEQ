package com.kurixutian.pulso.data

import java.util.Locale

private val VENDOR_DEVICE_FLAG_REGEX = Regex(
    "(?i)(?:dontapplycevolume|applycevolume|bt_a2dp|ble_headset|ble_speaker|a2dp_sink|audio_device)"
)

object AudioDeviceKeyHelper {
    const val KEY_SPEAKER: String = "speaker"
    const val KEY_WIRED: String = "wired"

    /** Strips MIUI / vendor internal audio-routing tokens that leak into productName. */
    fun sanitizeAudioDeviceName(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var cleaned = raw.trim()
        var prev: String
        do {
            prev = cleaned
            cleaned = VENDOR_DEVICE_FLAG_REGEX.replace(cleaned, " ").trim()
        } while (cleaned != prev)
        return cleaned
            .trim { it.isWhitespace() || it == ';' || it == ':' || it == '_' || it == '|' || it == '-' || it == '/' }
            .replace(Regex("\\s{2,}"), " ")
    }

    fun bluetoothKey(rawName: String?): String {
        val cleaned = sanitizeAudioDeviceName(rawName).lowercase(Locale.ROOT)
        return if (cleaned.isBlank()) "bt:bluetooth audio" else "bt:$cleaned"
    }

    fun usbKey(rawName: String?): String {
        val cleaned = sanitizeAudioDeviceName(rawName).lowercase(Locale.ROOT)
        return if (cleaned.isBlank()) "usb:usb dac" else "usb:$cleaned"
    }

    fun buildKey(outputType: String, rawDeviceName: String? = null): String =
        when (outputType.trim().lowercase(Locale.ROOT)) {
            "usb", "usb dac" -> usbKey(rawDeviceName)
            "bt", "bluetooth" -> bluetoothKey(rawDeviceName)
            "wired" -> KEY_WIRED
            else -> KEY_SPEAKER
        }
}
