package com.kurixutian.pulso

import com.kurixutian.pulso.data.EngineMode
import com.kurixutian.pulso.engine.dsp.BypassReason
import com.kurixutian.pulso.engine.dsp.DspBackendFactory
import com.kurixutian.pulso.engine.dsp.DspEffectBackend
import com.kurixutian.pulso.engine.dsp.PulsoGlobalDspEngine
import com.kurixutian.pulso.engine.math.GeqPresets
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.math.SampledDspPlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PulsoGlobalDspEngineTest {

    private sealed class Event {
        data class Create(val sessionId: Int, val bandCount: Int) : Event()
        data class Apply(val sessionId: Int, val maxAbsGain: Float) : Event()
        data class SetEnabled(val sessionId: Int, val enabled: Boolean) : Event()
        data class Release(val sessionId: Int) : Event()
    }

    private class FakeBackend(
        override val sessionId: Int,
        override val bandCount: Int,
        private val log: MutableList<Event>
    ) : DspEffectBackend {
        private var enabled = false
        var released = false
        var applyCount = 0

        override fun applyPlan(plan: SampledDspPlan) {
            applyCount++
            val maxAbs = (plan.preEqGainsDb + plan.postEqGainsDb).maxOfOrNull { kotlin.math.abs(it) } ?: 0f
            log.add(Event.Apply(sessionId, maxAbs))
        }

        override fun setEnabled(enabled: Boolean) {
            this.enabled = enabled
            log.add(Event.SetEnabled(sessionId, enabled))
        }

        override fun isEnabled(): Boolean = enabled

        override fun release() {
            released = true
            enabled = false
            log.add(Event.Release(sessionId))
        }
    }

    private fun createHarness(
        events: MutableList<Event> = mutableListOf(),
        backends: MutableList<FakeBackend> = mutableListOf(),
        failOnCreate: Throwable? = null
    ): PulsoGlobalDspEngine {
        val factory = DspBackendFactory { sessionId, freqs ->
            failOnCreate?.let { throw it }
            events.add(Event.Create(sessionId, freqs.size))
            FakeBackend(sessionId, freqs.size, events).also { backends.add(it) }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        return PulsoGlobalDspEngine(
            backendFactory = factory,
            scope = scope,
            rampStepDelayMs = 0L,
            rampSteps = 4
        )
    }

    @Test
    fun himigPackages_areHardExcludedEvenWhenUserListIsEmpty() = runBlocking {
        val events = mutableListOf<Event>()
        val engine = createHarness(events = events)
        engine.updateUserExcludedPackages(emptySet())

        engine.onSessionOpened(42, "com.kurixutian.himig")
        engine.onSessionOpened(43, "com.kurixutian.himig.debug")

        assertTrue(events.none { it is Event.Create })
        assertTrue(engine.status.value.attachedSessions.isEmpty())
    }

    @Test
    fun dynamicUserExclusion_detachesAndReleasesActiveSession() = runBlocking {
        val backends = mutableListOf<FakeBackend>()
        val engine = createHarness(backends = backends)

        engine.onSessionOpened(100, "com.spotify.music")
        assertEquals(1, engine.status.value.attachedSessions.size)
        assertFalse(backends[0].released)

        engine.updateUserExcludedPackages(setOf("com.spotify.music"))
        assertTrue(backends[0].released)
        assertTrue(engine.status.value.attachedSessions.isEmpty())
    }

    @Test
    fun engineModeSwitch_neverLeavesSession0AndPerAppActiveSimultaneously() = runBlocking {
        val events = mutableListOf<Event>()
        val engine = createHarness(events = events)

        engine.onSessionOpened(101, "com.spotify.music")
        events.clear()

        engine.setEngineMode(EngineMode.GLOBAL_SESSION_0)
        val releasePerAppIdx = events.indexOfFirst { it is Event.Release && it.sessionId == 101 }
        val createGlobalIdx = events.indexOfFirst { it is Event.Create && it.sessionId == 0 }
        assertTrue("Per-app backend must be released before Session 0 is created", releasePerAppIdx in 0 until createGlobalIdx)
        assertEquals(listOf(0), engine.status.value.attachedSessions.map { it.sessionId })

        events.clear()
        engine.setEngineMode(EngineMode.PER_APP)
        val releaseGlobalIdx = events.indexOfFirst { it is Event.Release && it.sessionId == 0 }
        val recreatePerAppIdx = events.indexOfFirst { it is Event.Create && it.sessionId == 101 }
        assertTrue("Session 0 must be released before per-app is re-attached", releaseGlobalIdx in 0 until recreatePerAppIdx)
        assertEquals(listOf(101), engine.status.value.attachedSessions.map { it.sessionId })
    }

    @Test
    fun configUpdate_appliesInPlaceForSameBandCountAndRebuildsOnBandCountChange() = runBlocking {
        val backends = mutableListOf<FakeBackend>()
        val engine = createHarness(backends = backends)

        engine.onSessionOpened(10, "com.spotify.music")
        assertEquals(1, backends.size)
        assertEquals(10, backends[0].bandCount)

        engine.updateConfig(
            PulsoDspConfig(
                masterEnabled = true,
                eqEnabled = true,
                peqMode = false,
                bandCount = 10,
                bandLevels = GeqPresets.levelsFor("Bass Boost", 10)
            )
        )
        assertEquals("Expected in-place update without recreation", 1, backends.size)
        assertTrue(backends[0].applyCount >= 2)

        engine.updateConfig(
            PulsoDspConfig(
                masterEnabled = true,
                eqEnabled = true,
                peqMode = true,
                peqResolutionBands = 31
            )
        )
        assertEquals("Expected rebuild when switching 10 -> 31 bands", 2, backends.size)
        assertTrue(backends[0].released)
        assertEquals(31, backends[1].bandCount)
    }

    @Test
    fun externalBypass_rampsToZeroBeforeDisableAndEnablesAtZeroBeforeRampUp() = runBlocking {
        val events = mutableListOf<Event>()
        val engine = createHarness(events = events)
        engine.updateConfig(
            PulsoDspConfig(
                masterEnabled = true,
                eqEnabled = true,
                bandCount = 10,
                bandLevels = GeqPresets.levelsFor("Bass Boost", 10)
            )
        )
        engine.onSessionOpened(55, "com.spotify.music")
        events.clear()

        // Ramp OUT: last Apply before SetEnabled(false) must be 0f
        engine.setExternalBypass(BypassReason.HIMIG_PLAYING)
        val disableIdx = events.indexOfFirst { it == Event.SetEnabled(55, false) }
        assertTrue(disableIdx > 0)
        val lastApplyBeforeDisable = events.subList(0, disableIdx).filterIsInstance<Event.Apply>().last()
        assertEquals(0f, lastApplyBeforeDisable.maxAbsGain, 0.001f)
        assertEquals(BypassReason.HIMIG_PLAYING, engine.status.value.bypassReason)
        assertFalse(engine.status.value.isEffectivelyActive)

        events.clear()
        // Ramp IN: Apply(0f) must precede SetEnabled(true), followed by positive ramp steps
        engine.setExternalBypass(BypassReason.NONE)
        val enableIdx = events.indexOfFirst { it == Event.SetEnabled(55, true) }
        assertTrue(enableIdx > 0)
        val firstApplyBeforeEnable = events.subList(0, enableIdx).filterIsInstance<Event.Apply>().last()
        assertEquals(0f, firstApplyBeforeEnable.maxAbsGain, 0.001f)
        val afterEnableApplies = events.subList(enableIdx + 1, events.size).filterIsInstance<Event.Apply>()
        assertTrue(afterEnableApplies.isNotEmpty())
        assertEquals(4.5f, afterEnableApplies.last().maxAbsGain, 0.05f)
        assertTrue(engine.status.value.isEffectivelyActive)
    }

    @Test
    fun failingBackend_doesNotCrashAndPopulatesLastError() = runBlocking {
        val engine = createHarness(failOnCreate = UnsupportedOperationException("HAL rejected DP"))
        engine.onSessionOpened(77, "com.spotify.music")

        assertNotNull(engine.status.value.lastError)
        assertTrue(engine.status.value.lastError!!.contains("HAL rejected DP"))
        assertTrue(engine.status.value.attachedSessions.isEmpty())
    }

    @Test
    fun lruSessionCap_evictsOldestPerAppBackendAtEight() = runBlocking {
        val backends = mutableListOf<FakeBackend>()
        val engine = createHarness(backends = backends)

        for (i in 1..9) {
            engine.onSessionOpened(i, "com.example.app$i")
        }

        val attachedIds = engine.status.value.attachedSessions.map { it.sessionId }.toSet()
        assertEquals(8, attachedIds.size)
        assertFalse("Oldest session 1 should be evicted", 1 in attachedIds)
        assertTrue("Newest session 9 should remain attached", 9 in attachedIds)
        assertTrue("Evicted backend 1 must be released", backends.first { it.sessionId == 1 }.released)
    }

    @Test
    fun releaseAllSync_releasesBackendsImmediatelyWithoutSuspending() {
        val backends = mutableListOf<FakeBackend>()
        val engine = createHarness(backends = backends)
        runBlocking {
            engine.onSessionOpened(10, "com.spotify.music")
            engine.onSessionOpened(20, "com.google.android.youtube")
        }
        assertEquals(2, engine.status.value.attachedSessions.size)

        engine.releaseAllSync()

        assertTrue(backends.all { it.released })
        assertTrue(engine.status.value.attachedSessions.isEmpty())
        assertFalse(engine.status.value.isEffectivelyActive)
    }
}
