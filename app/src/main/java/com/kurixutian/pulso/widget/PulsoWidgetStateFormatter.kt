package com.kurixutian.pulso.widget

import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.session.PulsoRuntimeSnapshot

enum class PulsoWidgetStatus {
    ACTIVE,
    BYPASSED_HIMIG,
    PAUSED,
    STOPPED
}

data class PulsoWidgetDisplayState(
    val status: PulsoWidgetStatus,
    val title: String,
    val statusLine: String,
    val detailLine: String,
    val compactLabel: String,
    val engineBadge: String,
    val isToggleOn: Boolean
)

/**
 * Pure-Kotlin formatter mapping [PulsoRuntimeSnapshot] into concise display text
 * for the `2×1` compact and `4×1` wide Pulso EQ home screen widgets.
 */
object PulsoWidgetStateFormatter {
    private const val MAX_WIDE_DETAIL_LEN = 38
    private const val MAX_COMPACT_LABEL_LEN = 20

    fun format(
        snapshot: PulsoRuntimeSnapshot,
        activePresetFallback: String = "Flat"
    ): PulsoWidgetDisplayState {
        val status = when {
            !snapshot.isServiceRunning -> PulsoWidgetStatus.STOPPED
            snapshot.himigBypassActive -> PulsoWidgetStatus.BYPASSED_HIMIG
            !snapshot.activeConfig.masterEnabled -> PulsoWidgetStatus.PAUSED
            else -> PulsoWidgetStatus.ACTIVE
        }

        val routeLabel = snapshot.activeOutput.routeType.label.ifBlank { "Output" }
        val statusLine = when (status) {
            PulsoWidgetStatus.ACTIVE -> "Active · $routeLabel"
            PulsoWidgetStatus.BYPASSED_HIMIG -> "Bypassed · Himig"
            PulsoWidgetStatus.PAUSED -> "Paused"
            PulsoWidgetStatus.STOPPED -> "Stopped"
        }

        val preset = snapshot.activeConfig.preset.trim().ifBlank { activePresetFallback }
        val device = snapshot.activeOutput.displayName.trim().ifBlank { routeLabel }
        val detailRaw = "$preset · $device"
        val compactRaw = if (status == PulsoWidgetStatus.BYPASSED_HIMIG) "Himig Guard" else preset
        val engineBadge = if (snapshot.activeEngineKind == AudioEngineKind.PRO_PCM) "PCM" else "DP"

        return PulsoWidgetDisplayState(
            status = status,
            title = "Pulso EQ",
            statusLine = statusLine,
            detailLine = truncate(detailRaw, MAX_WIDE_DETAIL_LEN),
            compactLabel = truncate(compactRaw, MAX_COMPACT_LABEL_LEN),
            engineBadge = engineBadge,
            isToggleOn = status == PulsoWidgetStatus.ACTIVE
        )
    }

    private fun truncate(text: String, maxLen: Int): String =
        if (text.length <= maxLen) text else text.take((maxLen - 1).coerceAtLeast(1)).trimEnd() + "…"
}
