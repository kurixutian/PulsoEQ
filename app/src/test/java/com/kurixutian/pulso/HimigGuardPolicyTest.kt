package com.kurixutian.pulso

import com.kurixutian.pulso.session.HimigGuardPolicy
import com.kurixutian.pulso.session.MediaSessionSnapshot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HimigGuardPolicyTest {

    @Test
    fun himigReleaseAndDebug_engageBypassImmediately() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val policy = HimigGuardPolicy(scope, releaseDebounceMs = 1_500L) {
            CompletableDeferred<Unit>().await()
        }

        policy.onSessionsUpdated(listOf(MediaSessionSnapshot("com.kurixutian.himig", isPlayingOrBuffering = true)))
        assertTrue(policy.state.value.himigBypassActive)
        assertNull(policy.state.value.activeMediaPackage)

        policy.onSessionsUpdated(emptyList())
        assertTrue("Bypass must stay held during debounce", policy.state.value.himigBypassActive)

        policy.cancel()
        val policyDebug = HimigGuardPolicy(scope, releaseDebounceMs = 1_500L) {
            CompletableDeferred<Unit>().await()
        }
        policyDebug.onSessionsUpdated(listOf(MediaSessionSnapshot("com.kurixutian.himig.debug", isPlayingOrBuffering = true)))
        assertTrue(policyDebug.state.value.himigBypassActive)
        policyDebug.cancel()
    }

    @Test
    fun debounceRelease_holdsBypassUntilWindowExpiresThenClears() = runBlocking {
        var gate = CompletableDeferred<Unit>()
        var observedDelayMs = -1L
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val policy = HimigGuardPolicy(scope, releaseDebounceMs = 1_500L) { ms ->
            observedDelayMs = ms
            gate.await()
        }

        policy.onSessionsUpdated(listOf(MediaSessionSnapshot("com.kurixutian.himig", true)))
        assertTrue(policy.state.value.himigBypassActive)

        policy.onSessionsUpdated(listOf(MediaSessionSnapshot("com.kurixutian.himig", false)))
        assertEquals(1_500L, observedDelayMs)
        assertTrue(policy.state.value.himigBypassActive)

        gate.complete(Unit)
        assertFalse(policy.state.value.himigBypassActive)
    }

    @Test
    fun himigResumeBeforeDebounceExpires_cancelsReleaseWithoutFlicker() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val policy = HimigGuardPolicy(scope, releaseDebounceMs = 1_500L) {
            gate.await()
        }

        policy.onSessionsUpdated(listOf(MediaSessionSnapshot("com.kurixutian.himig", true)))
        policy.onSessionsUpdated(listOf(MediaSessionSnapshot("com.kurixutian.himig", false)))
        assertTrue(policy.state.value.himigBypassActive)

        // Himig resumes before debounce finishes
        policy.onSessionsUpdated(listOf(MediaSessionSnapshot("com.kurixutian.himig", true)))
        gate.complete(Unit)
        assertTrue("Bypass must remain true continuously when Himig resumes", policy.state.value.himigBypassActive)
        policy.cancel()
    }

    @Test
    fun nonHimigPlayingApp_isTrackedWithoutTriggeringBypass() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val policy = HimigGuardPolicy(scope, releaseDebounceMs = 1_500L)

        policy.onSessionsUpdated(
            listOf(
                MediaSessionSnapshot("com.spotify.music", isPlayingOrBuffering = true),
                MediaSessionSnapshot("com.kurixutian.himig", isPlayingOrBuffering = false)
            )
        )
        assertFalse(policy.state.value.himigBypassActive)
        assertEquals("com.spotify.music", policy.state.value.activeMediaPackage)
    }
}
