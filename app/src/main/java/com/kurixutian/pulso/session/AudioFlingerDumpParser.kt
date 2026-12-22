package com.kurixutian.pulso.session

data class ActiveDumpTrack(
    val sessionId: Int,
    val uid: Int,
    val isActive: Boolean
)

/**
 * Pure Kotlin parser for `dumpsys media.audio_flinger` output across Android 9–16.
 * Zero Android imports so fixtures are directly JVM unit-testable.
 */
object AudioFlingerDumpParser {
    // Matches typical Android 12–16 track lines:
    //   "    123 yes    54   10301   48000 ..."
    //   "   T  54  10301   yes   ..."
    //   "Session ID: 54  UID: 10301  Active: yes"
    private val MODERN_TRACK_ROW = Regex(
        """^\s*(?:[A-Z]\s+)?\d*\s*(yes|no|active|inactive|stopped)\s+(\d+)\s+(\d+)\b""",
        RegexOption.IGNORE_CASE
    )
    private val LABELED_TRACK_ROW = Regex(
        """session(?:\s*id)?\s*[:=]\s*(\d+).*?uid\s*[:=]\s*(\d+)(?:.*?active\s*[:=]\s*(yes|no|active|inactive|stopped|paused|idle))?""",
        RegexOption.IGNORE_CASE
    )
    private val TRACK_HEADER_ROW = Regex(
        """^\s*[\w-]*\s+(\d+)\s+(\d+)\s+(yes|no|paused|stopped|active)\b""",
        RegexOption.IGNORE_CASE
    )

    fun parseActiveTracks(dumpText: String): List<ActiveDumpTrack> {
        if (dumpText.isBlank()) return emptyList()
        val bySession = linkedMapOf<Int, ActiveDumpTrack>()

        dumpText.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach

            val parsed = parseLabeled(trimmed)
                ?: parseModern(trimmed)
                ?: parseHeaderTable(trimmed)
                ?: return@forEach

            if (parsed.sessionId <= 0 || parsed.uid < 0 || !parsed.isActive) return@forEach
            bySession[parsed.sessionId] = parsed
        }
        return bySession.values.toList()
    }

    /**
     * Filters parsed tracks against resolved UID->packages, hard-rejecting any UID
     * that owns a package in [excludedPackages].
     */
    fun filterAllowedTracks(
        tracks: List<ActiveDumpTrack>,
        resolvePackagesForUid: (Int) -> List<String>,
        excludedPackages: Set<String>
    ): List<Pair<Int, String>> {
        val allowed = mutableListOf<Pair<Int, String>>()
        for (track in tracks) {
            if (!track.isActive || track.sessionId <= 0) continue
            val pkgs = resolvePackagesForUid(track.uid).filter { it.isNotBlank() }
            if (pkgs.isEmpty()) continue
            if (pkgs.any { it in excludedPackages }) continue
            allowed.add(track.sessionId to pkgs.first())
        }
        return allowed
    }

    private fun parseLabeled(line: String): ActiveDumpTrack? {
        val m = LABELED_TRACK_ROW.find(line) ?: return null
        val sessionId = m.groupValues[1].toIntOrNull() ?: return null
        val uid = m.groupValues[2].toIntOrNull() ?: return null
        val state = m.groupValues[3].lowercase()
        val active = state.isEmpty() || state == "active" || state == "yes"
        return ActiveDumpTrack(sessionId = sessionId, uid = uid, isActive = active)
    }

    private fun parseModern(line: String): ActiveDumpTrack? {
        val m = MODERN_TRACK_ROW.find(line) ?: return null
        val state = m.groupValues[1].lowercase()
        val active = state == "yes" || state == "active"
        val sessionId = m.groupValues[2].toIntOrNull() ?: return null
        val uid = m.groupValues[3].toIntOrNull() ?: return null
        return ActiveDumpTrack(sessionId = sessionId, uid = uid, isActive = active)
    }

    private fun parseHeaderTable(line: String): ActiveDumpTrack? {
        val m = TRACK_HEADER_ROW.find(line) ?: return null
        val sessionId = m.groupValues[1].toIntOrNull() ?: return null
        val uid = m.groupValues[2].toIntOrNull() ?: return null
        val state = m.groupValues[3].lowercase()
        val active = state == "yes" || state == "active"
        return ActiveDumpTrack(sessionId = sessionId, uid = uid, isActive = active)
    }
}
