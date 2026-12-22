package com.kurixutian.pulso

import com.kurixutian.pulso.session.AudioOutputPolicy
import com.kurixutian.pulso.session.OutputCandidate
import com.kurixutian.pulso.session.OutputRouteType
import org.junit.Assert.assertEquals
import org.junit.Test

class AudioOutputRouterPolicyTest {

    @Test
    fun selectBestOutput_followsStrictPriorityOrder() {
        val speaker = OutputCandidate(OutputRouteType.SPEAKER, "Speaker")
        val wired = OutputCandidate(OutputRouteType.WIRED, "Wired")
        val bt = OutputCandidate(OutputRouteType.BLUETOOTH, "Sony WH-1000XM5 dontapplycevolume")
        val usb = OutputCandidate(OutputRouteType.USB_DAC, "FiiO K7 audio_device")

        val usbWin = AudioOutputPolicy.selectBestOutput(listOf(speaker, wired, bt, usb))
        assertEquals(OutputRouteType.USB_DAC, usbWin.routeType)
        assertEquals("usb:fiio k7", usbWin.deviceKey)
        assertEquals("FiiO K7", usbWin.displayName)

        val btWin = AudioOutputPolicy.selectBestOutput(listOf(speaker, wired, bt))
        assertEquals(OutputRouteType.BLUETOOTH, btWin.routeType)
        assertEquals("bt:sony wh-1000xm5", btWin.deviceKey)
        assertEquals("Sony WH-1000XM5", btWin.displayName)

        val wiredWin = AudioOutputPolicy.selectBestOutput(listOf(speaker, wired))
        assertEquals(OutputRouteType.WIRED, wiredWin.routeType)
        assertEquals("wired", wiredWin.deviceKey)

        val speakerWin = AudioOutputPolicy.selectBestOutput(listOf(speaker))
        assertEquals(OutputRouteType.SPEAKER, speakerWin.routeType)
        assertEquals("speaker", speakerWin.deviceKey)

        val emptyWin = AudioOutputPolicy.selectBestOutput(emptyList())
        assertEquals(OutputRouteType.SPEAKER, emptyWin.routeType)
        assertEquals("speaker", emptyWin.deviceKey)
    }
}
