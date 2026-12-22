package com.kurixutian.pulso

import com.kurixutian.pulso.data.EngineMode
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.EngineSwitcherCoordinator
import com.kurixutian.pulso.engine.PulsoAudioEngine
import com.kurixutian.pulso.engine.dsp.BypassReason
import com.kurixutian.pulso.engine.dsp.DspEngineStatus
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.pcm.PcmCaptureConfigPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DualEngineAndCapturePolicyTest {

    private class RecordingEngine(
        override val kind: AudioEngineKind,
        private val events: MutableList<String>
    ) : PulsoAudioEngine {
        override val status: StateFlow<DspEngineStatus> = MutableStateFlow(DspEngineStatus())
        override suspend fun updateConfig(config: PulsoDspConfig) {}
        override suspend fun setExternalBypass(reason: BypassReason) {}
        override suspend fun setEngineMode(mode: EngineMode) {}
        override suspend fun onSessionOpened(sessionId: Int, packageName: String) {}
        override suspend fun onSessionClosed(sessionId: Int, packageName: String) {}
        override suspend fun updateUserExcludedPackages(packages: Set<String>) {}
        override fun releaseAllSync() {
            events.add("release:${kind.name}")
        }
    }

    @Test
    fun engineSwitcher_alwaysReleasesOutgoingBeforeCreatingIncoming() {
        val events = mutableListOf<String>()
        val persisted = mutableListOf<AudioEngineKind>()
        val switcher = EngineSwitcherCoordinator(
            createEngine = { kind ->
                events.add("create:${kind.name}")
                RecordingEngine(kind, events)
            },
            onKindPersisted = { persisted.add(it) }
        )

        val native = switcher.ensureActive(AudioEngineKind.NATIVE_DP)
        assertEquals(AudioEngineKind.NATIVE_DP, native.kind)
        // Re-requesting same kind is a no-op
        switcher.ensureActive(AudioEngineKind.NATIVE_DP)
        assertEquals(listOf("create:NATIVE_DP"), events)

        val pro = switcher.ensureActive(AudioEngineKind.PRO_PCM)
        assertEquals(AudioEngineKind.PRO_PCM, pro.kind)
        assertEquals(
            listOf("create:NATIVE_DP", "release:NATIVE_DP", "create:PRO_PCM"),
            events
        )
        assertEquals(listOf(AudioEngineKind.NATIVE_DP, AudioEngineKind.PRO_PCM), persisted)

        switcher.releaseActiveSync()
        assertEquals("release:PRO_PCM", events.last())
        assertNull(switcher.activeEngine)
    }

    @Test
    fun capturePolicy_alwaysExcludesMyUidAndHimigUids() {
        val policy = PcmCaptureConfigPolicy()
        val excluded = policy.computeExcludedUids(
            myUid = 10_200,
            himigUids = listOf(10_301, 10_302),
            userExcludedUids = emptyList()
        )
        assertTrue(10_200 in excluded)
        assertTrue(10_301 in excluded)
        assertTrue(10_302 in excluded)

        val withUser = policy.computeExcludedUids(
            myUid = 10_200,
            himigUids = listOf(10_301),
            userExcludedUids = listOf(10_400, -1)
        )
        assertEquals(setOf(10_200, 10_301, 10_400), withUser)
    }

    @Test
    fun capturePolicy_flagsDrmSilenceOnlyDuringActiveNonHimigPlayback() {
        val policy = PcmCaptureConfigPolicy(
            silenceRmsThreshold = 1e-5,
            drmSilenceDurationMs = 2_500L
        )

        // Silence with no media playing never warns
        assertNull(policy.evaluateSilenceWarning(0.0, nonHimigMediaPlaying = false, himigBypassActive = false, nowMs = 0L))
        assertNull(policy.evaluateSilenceWarning(0.0, nonHimigMediaPlaying = false, himigBypassActive = false, nowMs = 5_000L))

        // Active Himig bypass never warns
        assertNull(policy.evaluateSilenceWarning(0.0, nonHimigMediaPlaying = true, himigBypassActive = true, nowMs = 6_000L))
        assertNull(policy.evaluateSilenceWarning(0.0, nonHimigMediaPlaying = true, himigBypassActive = true, nowMs = 10_000L))

        // Active non-Himig silence warns after >= 2.5s
        assertNull(policy.evaluateSilenceWarning(0.0, nonHimigMediaPlaying = true, himigBypassActive = false, nowMs = 11_000L))
        assertNull(policy.evaluateSilenceWarning(0.0, nonHimigMediaPlaying = true, himigBypassActive = false, nowMs = 13_499L))
        val warning = policy.evaluateSilenceWarning(0.0, nonHimigMediaPlaying = true, himigBypassActive = false, nowMs = 13_500L)
        assertNotNull(warning)
        assertEquals(PcmCaptureConfigPolicy.DRM_SILENCE_WARNING, warning)

        // Non-silent audio clears timer
        assertNull(policy.evaluateSilenceWarning(0.1, nonHimigMediaPlaying = true, himigBypassActive = false, nowMs = 14_000L))
        assertNull(policy.evaluateSilenceWarning(0.0, nonHimigMediaPlaying = true, himigBypassActive = false, nowMs = 15_000L))
    }
}
