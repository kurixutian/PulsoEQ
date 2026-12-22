package com.kurixutian.pulso.engine.dsp

import com.kurixutian.pulso.data.HIMIG_EXCLUDED_PACKAGES

/**
 * Pure Kotlin per-app session tracker enforcing:
 * - Hard Himig exclusion (always unioned with user exclusions).
 * - Valid positive session IDs and non-blank package names.
 * - Bounded LRU pool cap ([maxSessions]) to avoid exhausting AudioEffect HAL slots.
 */
class SessionPoolRegistry(
    val maxSessions: Int = MAX_PER_APP_BACKENDS
) {
    private val sessions = LinkedHashMap<Int, String>(16, 0.75f, true)
    private var userExcludedPackages: Set<String> = emptySet()

    fun effectiveExcludedPackages(): Set<String> =
        userExcludedPackages + HIMIG_EXCLUDED_PACKAGES

    /**
     * Records an opened per-app session and moves it to most-recently-used.
     * Returns evicted session IDs if the pool exceeded [maxSessions], or null if rejected.
     */
    fun recordOpened(sessionId: Int, packageName: String): List<Int>? {
        if (sessionId <= 0 || packageName.isBlank()) return null
        if (packageName in effectiveExcludedPackages()) return null

        sessions[sessionId] = packageName
        return trimToCap()
    }

    fun recordClosed(sessionId: Int): String? = sessions.remove(sessionId)

    /**
     * Updates user exclusions and removes any tracked sessions now excluded.
     * Returns the removed session IDs.
     */
    fun updateUserExcludedPackages(packages: Set<String>): List<Int> {
        userExcludedPackages = packages.filter { it.isNotBlank() }.toSet()
        val excluded = effectiveExcludedPackages()
        val toDetach = sessions.entries
            .filter { it.value in excluded }
            .map { it.key }
        toDetach.forEach { sessions.remove(it) }
        return toDetach
    }

    fun snapshot(): Map<Int, String> = LinkedHashMap(sessions)

    fun clear() {
        sessions.clear()
    }

    private fun trimToCap(): List<Int> {
        val evicted = mutableListOf<Int>()
        val iter = sessions.entries.iterator()
        while (sessions.size > maxSessions && iter.hasNext()) {
            evicted.add(iter.next().key)
            iter.remove()
        }
        return evicted
    }

    companion object {
        const val MAX_PER_APP_BACKENDS = 8
    }
}
