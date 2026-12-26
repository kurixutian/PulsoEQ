package com.kurixutian.pulso.ui

import com.kurixutian.pulso.data.DecodedBackupResult
import com.kurixutian.pulso.data.PulsoBackupArchive
import com.kurixutian.pulso.data.PulsoBackupHelper
import com.kurixutian.pulso.data.PulsoPreferences
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.math.parseEqualizerApoTxt

data class ImportBackupOutcome(
    val ok: Boolean,
    val restoredFullV2: Boolean,
    val message: String
)

/**
 * Handles AutoEQ `.txt` parsing and Pulso v2 full backup / v1 bundle / Himig JSON
 * import-export cleanly outside [PulsoViewModel].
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

    fun importProfileJson(rawJson: String): ImportBackupOutcome =
        PulsoBackupArchive.decodeBackup(rawJson).fold(
            onSuccess = { decoded ->
                when (decoded) {
                    is DecodedBackupResult.FullV2 -> {
                        val snap = decoded.snapshot
                        PulsoBackupHelper.restoreSnapshot(prefs, snap)
                        val msg = "Restored v2 backup · ${snap.deviceProfiles.size} device, ${snap.appProfiles.size} app, ${snap.customPresets.size} presets & settings"
                        ImportBackupOutcome(ok = true, restoredFullV2 = true, message = msg)
                    }
                    is DecodedBackupResult.LegacyProfiles -> {
                        val b = decoded.bundle
                        b.profiles.forEach { (k, p) -> prefs.saveDeviceProfile(k, p) }
                        b.customPresets.forEach { (k, p) -> prefs.saveCustomPreset(k, p) }
                        val total = b.profiles.size + b.customPresets.size
                        ImportBackupOutcome(
                            ok = true,
                            restoredFullV2 = false,
                            message = "Imported $total profile${if (total == 1) "" else "s"} from ${decoded.sourceLabel}"
                        )
                    }
                }
            },
            onFailure = { err ->
                ImportBackupOutcome(ok = false, restoredFullV2 = false, message = "Import failed: ${err.message ?: "invalid JSON"}")
            }
        )

    fun exportJson(): String = PulsoBackupHelper.exportSnapshotJson(prefs)
}
