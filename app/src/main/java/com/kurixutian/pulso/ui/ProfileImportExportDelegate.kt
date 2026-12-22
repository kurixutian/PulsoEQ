package com.kurixutian.pulso.ui

import com.kurixutian.pulso.data.PulsoPreferences
import com.kurixutian.pulso.data.PulsoProfileJsonCodec
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.math.parseEqualizerApoTxt

/**
 * Handles AutoEQ `.txt` parsing and Pulso/Himig JSON profile import/export
 * cleanly outside [PulsoViewModel].
 */
class ProfileImportExportDelegate(private val prefs: PulsoPreferences) {

    fun importAutoEqTxt(
        rawText: String,
        fileName: String?,
        currentConfig: PulsoDspConfig
    ): Pair<PulsoDspConfig?, String> {
        val result = parseEqualizerApoTxt(rawText)
        return result.fold(
            onSuccess = { parsed ->
                val title = fileName?.substringBeforeLast('.')?.ifBlank { "AutoEQ" }?.take(32) ?: "AutoEQ"
                val next = currentConfig.copy(
                    eqEnabled = true,
                    peqMode = true,
                    preampDb = parsed.preampDb,
                    peqBands = parsed.bands,
                    preset = title
                )
                next to "Imported ${parsed.bands.size}-band AutoEQ profile"
            },
            onFailure = { err ->
                null to "Import failed: ${err.message ?: "invalid .txt"}"
            }
        )
    }

    fun importProfileJson(rawJson: String): Pair<Boolean, String> =
        PulsoProfileJsonCodec.decodeBundleOrHimig(rawJson).fold(
            onSuccess = { bundle ->
                bundle.profiles.forEach { (k, p) -> prefs.saveDeviceProfile(k, p) }
                bundle.customPresets.forEach { (k, p) -> prefs.saveCustomPreset(k, p) }
                val total = bundle.profiles.size + bundle.customPresets.size
                true to "Imported $total profile${if (total == 1) "" else "s"}"
            },
            onFailure = { err ->
                false to "Import failed: ${err.message ?: "invalid JSON"}"
            }
        )

    fun exportJson(): String = prefs.exportBundleJson()
}
