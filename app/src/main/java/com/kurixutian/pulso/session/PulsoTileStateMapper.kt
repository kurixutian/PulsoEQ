package com.kurixutian.pulso.session

/**
 * Pure Kotlin state mapper for Android Quick Settings tile.
 * Zero Android framework imports so it is directly JVM unit-testable.
 */
data class PulsoTileUiState(
    val isActive: Boolean,
    val label: String,
    val subtitle: String
)

object PulsoTileStateMapper {
    fun map(snapshot: PulsoRuntimeSnapshot): PulsoTileUiState = when {
        snapshot.isServiceRunning && snapshot.himigBypassActive -> PulsoTileUiState(
            isActive = true,
            label = "Pulso EQ",
            subtitle = "Bypassed · Himig"
        )
        snapshot.isServiceRunning && snapshot.activeConfig.masterEnabled -> PulsoTileUiState(
            isActive = true,
            label = "Pulso EQ",
            subtitle = "Active · ${snapshot.activeOutput.routeType.label}"
        )
        snapshot.isServiceRunning -> PulsoTileUiState(
            isActive = false,
            label = "Pulso EQ",
            subtitle = "Paused"
        )
        else -> PulsoTileUiState(
            isActive = false,
            label = "Pulso EQ",
            subtitle = "Stopped"
        )
    }
}
