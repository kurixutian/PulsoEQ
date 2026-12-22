package com.kurixutian.pulso

import com.kurixutian.pulso.data.EngineMode
import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.dsp.AttachedSessionInfo
import com.kurixutian.pulso.engine.dsp.DspEngineStatus
import com.kurixutian.pulso.engine.dsp.HalCapabilities
import com.kurixutian.pulso.engine.math.MbcConfig
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.engine.pcm.ReverbConfig
import com.kurixutian.pulso.engine.pcm.SpatialDspConfig
import com.kurixutian.pulso.session.ActiveAudioOutput
import com.kurixutian.pulso.session.OutputRouteType
import com.kurixutian.pulso.session.PulsoRuntimeSnapshot
import com.kurixutian.pulso.ui.components.GlobalSignalPathModels
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalSignalPathModelsTest {

    @Test
    fun nativeDpWithMbcAndSplit_formatsStagesAccurately() {
        val runtime = PulsoRuntimeSnapshot(
            isServiceRunning = true,
            activeEngineKind = AudioEngineKind.NATIVE_DP,
            engineStatus = DspEngineStatus(
                engineMode = EngineMode.PER_APP,
                isEffectivelyActive = true,
                attachedSessions = listOf(AttachedSessionInfo(42, "com.spotify.music", 10, true))
            ),
            activeOutput = ActiveAudioOutput("bt:xm5", "Sony WH-1000XM5", OutputRouteType.BLUETOOTH),
            notificationAccessGranted = true,
            halCapabilities = HalCapabilities(hasDynamicsProcessing = true, hasEnvReverb = true, hasVirtualizer = true),
            dumpTrackingEnabled = true,
            dumpPermissionGranted = true
        )
        val cfg = PulsoDspConfig(
            masterEnabled = true,
            eqEnabled = true,
            channelSplitEnabled = true,
            mbc = MbcConfig(enabled = true)
        )

        val model = GlobalSignalPathModels.build(runtime, cfg)
        assertTrue(model.isActive)
        assertFalse(model.isWarning)
        assertTrue(model.stage1.secondary.contains("Native DP"))
        assertTrue(model.stage1.secondary.contains("DUMP On"))
        assertTrue(model.stage2.primary.contains("L/R Split"))
        assertTrue(model.stage3.secondary.contains("MBC On"))
        assertTrue(model.stage3.secondary.contains("HAL Rev+Virt"))
        assertTrue(model.stage4.primary.contains("XM5"))
    }

    @Test
    fun proPcmWithReverbAndHimigBypass_formatsWarningAndSpatialState() {
        val runtime = PulsoRuntimeSnapshot(
            isServiceRunning = true,
            activeEngineKind = AudioEngineKind.PRO_PCM,
            himigBypassActive = true,
            engineStatus = DspEngineStatus(isEffectivelyActive = false)
        )
        val cfg = PulsoDspConfig(
            masterEnabled = true,
            spatial = SpatialDspConfig(
                stereoExpandPercent = 40,
                crossfeedEnabled = true,
                reverb = ReverbConfig.fromPreset("Hall")
            )
        )

        val model = GlobalSignalPathModels.build(runtime, cfg)
        assertTrue(model.isWarning)
        assertFalse(model.isActive)
        assertTrue(model.stage1.primary.contains("Himig Playing"))
        assertTrue(model.stage2.secondary.contains("Expand 40%"))
        assertTrue(model.stage2.secondary.contains("Crossfeed"))
        assertTrue(model.stage2.secondary.contains("Reverb Hall"))
        assertTrue(model.stage3.primary.contains("Pro PCM"))
    }
}
