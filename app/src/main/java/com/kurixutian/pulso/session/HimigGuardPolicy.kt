package com.kurixutian.pulso.session

import com.kurixutian.pulso.data.HIMIG_EXCLUDED_PACKAGES
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HimigGuardState(
    val himigBypassActive: Boolean = false,
    val activeMediaPackage: String? = null
)

/**
 * Pure Kotlin state machine for Himig Auto-Bypass:
 * - Immediate engage (0 ms) when Himig enters playing/buffering.
 * - Debounced release (default 1500 ms) so track transitions/crossfades never flutter Session 0 EQ.
 */
class HimigGuardPolicy(
    private val scope: CoroutineScope,
    private val releaseDebounceMs: Long = DEFAULT_RELEASE_DEBOUNCE_MS,
    private val scheduleDelay: suspend (Long) -> Unit = { ms -> delay(ms) }
) {
    private val _state = MutableStateFlow(HimigGuardState())
    val state: StateFlow<HimigGuardState> = _state.asStateFlow()

    private var pendingReleaseJob: Job? = null

    fun onSessionsUpdated(sessions: List<MediaSessionSnapshot>) {
        val himigPlaying = sessions.any {
            it.packageName in HIMIG_EXCLUDED_PACKAGES && it.isPlayingOrBuffering
        }
        val activeNonHimig = sessions.firstOrNull {
            it.packageName !in HIMIG_EXCLUDED_PACKAGES && it.isPlayingOrBuffering
        }?.packageName

        if (himigPlaying) {
            pendingReleaseJob?.cancel()
            pendingReleaseJob = null
            _state.value = HimigGuardState(
                himigBypassActive = true,
                activeMediaPackage = activeNonHimig
            )
            return
        }

        // Update active non-Himig package immediately while holding bypass through debounce window.
        val currentBypass = _state.value.himigBypassActive
        _state.value = _state.value.copy(activeMediaPackage = activeNonHimig)

        if (currentBypass && pendingReleaseJob == null) {
            if (releaseDebounceMs <= 0L) {
                _state.value = HimigGuardState(
                    himigBypassActive = false,
                    activeMediaPackage = activeNonHimig
                )
            } else {
                pendingReleaseJob = scope.launch {
                    scheduleDelay(releaseDebounceMs)
                    pendingReleaseJob = null
                    _state.value = _state.value.copy(himigBypassActive = false)
                }
            }
        }
    }

    fun cancel() {
        pendingReleaseJob?.cancel()
        pendingReleaseJob = null
    }

    companion object {
        const val DEFAULT_RELEASE_DEBOUNCE_MS: Long = 1_500L
    }
}
