package com.kurixutian.pulso

import com.kurixutian.pulso.data.EngineMode
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.dsp.AttachedSessionInfo
import com.kurixutian.pulso.engine.dsp.DspEngineStatus
import com.kurixutian.pulso.engine.math.PulsoCurveSampler
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.session.ActiveAudioOutput
import com.kurixutian.pulso.session.NotificationMetaKey
import com.kurixutian.pulso.session.OutputRouteType
import com.kurixutian.pulso.session.PulsoRuntimeSnapshot
import com.kurixutian.pulso.ui.PulsoStateSyncPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PulsoViewModelPerformanceTest {

    @Test
    fun stateSyncPolicy_ignoresSelfEchoedConfigOnSameDevice() {
        val prev = PulsoRuntimeSnapshot(
            isServiceRunning = true,
            activeOutput = ActiveAudioOutput("speaker", "Speaker", OutputRouteType.SPEAKER),
            activeConfig = PulsoDspConfig(masterEnabled = true, eqEnabled = true, bandLevels = List(10) { 0f })
        )
        val echoed = prev.copy(
            activeConfig = prev.activeConfig.copy(bandLevels = List(10) { 3.5f }, preampDb = -2f)
        )

        assertFalse(PulsoStateSyncPolicy.shouldAdoptConfig(prev, echoed))
        assertFalse(PulsoStateSyncPolicy.shouldUpdateUiState(prev, echoed))
    }

    @Test
    fun stateSyncPolicy_adoptsConfigWhenOutputDeviceChanges() {
        val prev = PulsoRuntimeSnapshot(
            isServiceRunning = true,
            activeOutput = ActiveAudioOutput("speaker", "Speaker", OutputRouteType.SPEAKER)
        )
        val switched = prev.copy(
            activeOutput = ActiveAudioOutput("bt:xm5", "WH-1000XM5", OutputRouteType.BLUETOOTH),
            activeConfig = PulsoDspConfig(masterEnabled = true, eqEnabled = true, preset = "XM5")
        )

        assertTrue(PulsoStateSyncPolicy.shouldAdoptConfig(prev, switched))
        assertTrue(PulsoStateSyncPolicy.shouldUpdateUiState(prev, switched))
    }

    @Test
    fun notificationMetaKey_isIdenticalAcrossEqSliderAndGainChanges() {
        val base = PulsoRuntimeSnapshot(
            isServiceRunning = true,
            activeOutput = ActiveAudioOutput("usb:dac", "USB DAC", OutputRouteType.USB_DAC),
            activeEngineKind = AudioEngineKind.NATIVE_DP,
            engineStatus = DspEngineStatus(
                engineMode = EngineMode.PER_APP,
                attachedSessions = listOf(AttachedSessionInfo(12, "com.spotify.music", 10, true, null))
            ),
            activeConfig = PulsoDspConfig(masterEnabled = true, eqEnabled = true, bandLevels = List(10) { 0f })
        )
        val tweaked = base.copy(
            activeConfig = base.activeConfig.copy(
                bandLevels = List(10) { it.toFloat() - 5f },
                preampDb = -4.5f,
                limiterThresholdDb = -1.5f
            )
        )

        assertEquals(NotificationMetaKey.from(base), NotificationMetaKey.from(tweaked))
    }

    @Test
    fun notificationMetaKey_changesWhenVisibleMetadataChanges() {
        val base = PulsoRuntimeSnapshot(
            isServiceRunning = true,
            activeConfig = PulsoDspConfig(masterEnabled = true)
        )
        assertNotEquals(
            NotificationMetaKey.from(base),
            NotificationMetaKey.from(base.copy(activeConfig = base.activeConfig.copy(masterEnabled = false)))
        )
        assertNotEquals(
            NotificationMetaKey.from(base),
            NotificationMetaKey.from(base.copy(himigBypassActive = true))
        )
        assertNotEquals(
            NotificationMetaKey.from(base),
            NotificationMetaKey.from(base.copy(activeOutput = ActiveAudioOutput("bt:a", "Buds", OutputRouteType.BLUETOOTH)))
        )
        assertNotEquals(
            NotificationMetaKey.from(base),
            NotificationMetaKey.from(base.copy(isServiceRunning = false))
        )
    }

    @Test
    fun sampleDisplayCurveInto_matchesListSamplerWithoutAllocationMismatch() {
        val cfg = PulsoDspConfig(
            masterEnabled = true,
            eqEnabled = true,
            bandCount = 10,
            bandLevels = listOf(4f, 2f, 0f, -1f, -2f, 0f, 1.5f, 3f, 2f, 1f)
        )
        val expected = PulsoCurveSampler.sampleDisplayCurveForChannel(cfg, isRightChannel = false, points = 128)
        val actual = FloatArray(128)
        PulsoCurveSampler.sampleDisplayCurveInto(cfg, isRightChannel = false, outDb = actual)

        for (i in actual.indices) {
            assertEquals("Mismatch at $i", expected[i].second, actual[i], 0.001f)
        }
    }
}
