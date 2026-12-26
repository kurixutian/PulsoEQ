package com.kurixutian.pulso

import com.kurixutian.pulso.engine.AudioEngineKind
import com.kurixutian.pulso.engine.math.PulsoDspConfig
import com.kurixutian.pulso.session.ActiveAudioOutput
import com.kurixutian.pulso.session.OutputRouteType
import com.kurixutian.pulso.session.PulsoRuntimeSnapshot
import com.kurixutian.pulso.widget.PulsoWidgetStateFormatter
import com.kurixutian.pulso.widget.PulsoWidgetStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PulsoWidgetStateFormatterTest {
    @Test
    fun format_mapsAllFourStatusesAndEngineBadgeAccurately() {
        val btOut = ActiveAudioOutput("bt:xm5", "Sony WH-1000XM5", OutputRouteType.BLUETOOTH)

        val stopped = PulsoWidgetStateFormatter.format(
            PulsoRuntimeSnapshot(isServiceRunning = false, activeOutput = btOut, activeConfig = PulsoDspConfig(preset = "Harman Neutral"))
        )
        assertEquals(PulsoWidgetStatus.STOPPED, stopped.status)
        assertEquals("Stopped", stopped.statusLine)
        assertFalse(stopped.isToggleOn)
        assertEquals("DP", stopped.engineBadge)

        val paused = PulsoWidgetStateFormatter.format(
            PulsoRuntimeSnapshot(isServiceRunning = true, activeOutput = btOut, activeConfig = PulsoDspConfig(masterEnabled = false, preset = "Warm & Punchy"))
        )
        assertEquals(PulsoWidgetStatus.PAUSED, paused.status)
        assertEquals("Paused", paused.statusLine)
        assertFalse(paused.isToggleOn)

        val bypass = PulsoWidgetStateFormatter.format(
            PulsoRuntimeSnapshot(isServiceRunning = true, himigBypassActive = true, activeOutput = btOut, activeConfig = PulsoDspConfig(masterEnabled = true, preset = "Bass Boost"))
        )
        assertEquals(PulsoWidgetStatus.BYPASSED_HIMIG, bypass.status)
        assertEquals("Bypassed · Himig", bypass.statusLine)
        assertEquals("Himig Guard", bypass.compactLabel)
        assertFalse(bypass.isToggleOn)

        val active = PulsoWidgetStateFormatter.format(
            PulsoRuntimeSnapshot(
                isServiceRunning = true,
                activeOutput = btOut,
                activeEngineKind = AudioEngineKind.PRO_PCM,
                activeConfig = PulsoDspConfig(masterEnabled = true, preset = "Harman Neutral")
            )
        )
        assertEquals(PulsoWidgetStatus.ACTIVE, active.status)
        assertEquals("Active · Bluetooth", active.statusLine)
        assertEquals("Harman Neutral · Sony WH-1000XM5", active.detailLine)
        assertEquals("PCM", active.engineBadge)
        assertTrue(active.isToggleOn)
    }

    @Test
    fun format_truncatesVeryLongNamesCleanly() {
        val longOut = ActiveAudioOutput("bt:long", "Super Ultra Flagship Studio Reference Bluetooth Headphones Mark IV", OutputRouteType.BLUETOOTH)
        val snap = PulsoRuntimeSnapshot(
            isServiceRunning = true,
            activeOutput = longOut,
            activeConfig = PulsoDspConfig(masterEnabled = true, preset = "Extremely Detailed Custom Audiophile Preset Name")
        )
        val formatted = PulsoWidgetStateFormatter.format(snap)
        assertTrue(formatted.detailLine.length <= 38)
        assertTrue(formatted.detailLine.endsWith("…"))
        assertTrue(formatted.compactLabel.length <= 20)
        assertTrue(formatted.compactLabel.endsWith("…"))
    }
}
