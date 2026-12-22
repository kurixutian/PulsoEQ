package com.kurixutian.pulso

import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.session.ActiveAudioOutput
import com.kurixutian.pulso.session.OutputRouteType
import com.kurixutian.pulso.session.PulsoRuntimeSnapshot
import com.kurixutian.pulso.session.PulsoTileStateMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PulsoTileStateMapperTest {

    @Test
    fun stoppedState_mapsInactiveStopped() {
        val state = PulsoTileStateMapper.map(PulsoRuntimeSnapshot(isServiceRunning = false))
        assertFalse(state.isActive)
        assertEquals("Pulso EQ", state.label)
        assertEquals("Stopped", state.subtitle)
    }

    @Test
    fun pausedState_mapsInactivePaused() {
        val state = PulsoTileStateMapper.map(
            PulsoRuntimeSnapshot(
                isServiceRunning = true,
                activeConfig = PulsoDspConfig(masterEnabled = false)
            )
        )
        assertFalse(state.isActive)
        assertEquals("Paused", state.subtitle)
    }

    @Test
    fun activeState_mapsActiveWithDeviceRoute() {
        val state = PulsoTileStateMapper.map(
            PulsoRuntimeSnapshot(
                isServiceRunning = true,
                himigBypassActive = false,
                activeOutput = ActiveAudioOutput("bt:xm5", "Sony XM5", OutputRouteType.BLUETOOTH),
                activeConfig = PulsoDspConfig(masterEnabled = true)
            )
        )
        assertTrue(state.isActive)
        assertEquals("Active · Bluetooth", state.subtitle)
    }

    @Test
    fun himigBypassState_mapsActiveWithBypassSubtitle() {
        val state = PulsoTileStateMapper.map(
            PulsoRuntimeSnapshot(
                isServiceRunning = true,
                himigBypassActive = true,
                activeConfig = PulsoDspConfig(masterEnabled = true)
            )
        )
        assertTrue(state.isActive)
        assertEquals("Bypassed · Himig", state.subtitle)
    }
}
