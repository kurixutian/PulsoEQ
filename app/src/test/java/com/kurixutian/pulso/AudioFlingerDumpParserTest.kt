package com.kurixutian.pulso

import com.kurixutian.pulso.data.HIMIG_EXCLUDED_PACKAGES
import com.kurixutian.pulso.session.ActiveDumpTrack
import com.kurixutian.pulso.session.AudioFlingerDumpParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioFlingerDumpParserTest {

    @Test
    fun parseActiveTracks_handlesModernHeaderAndLabeledRowsAndSkipsInactive() {
        val dump = """
            Output thread 0xb400007a, name AudioOut_D, tid 1234
              Type: MIXER
              Tracks of which 2 are active
                T  101  10301   yes    48000  2
                T  102  10302   no     48000  2
                103   yes   104   10303   48000
                104   no    105   10304   48000
              Session ID: 200  UID: 10305  Active: yes
              Session ID: 201  UID: 10306  Active: stopped
              Session ID: 0    UID: 10307  Active: yes
        """.trimIndent()

        val tracks = AudioFlingerDumpParser.parseActiveTracks(dump)
        val sessions = tracks.map { it.sessionId }.toSet()
        assertTrue(101 in sessions)
        assertTrue(104 in sessions)
        assertTrue(200 in sessions)
        assertTrue(102 !in sessions)
        assertTrue(105 !in sessions)
        assertTrue(201 !in sessions)
        assertTrue(0 !in sessions)
    }

    @Test
    fun filterAllowedTracks_hardRejectsHimigUid() {
        val tracks = listOf(
            ActiveDumpTrack(sessionId = 10, uid = 10_100, isActive = true),
            ActiveDumpTrack(sessionId = 11, uid = 10_200, isActive = true),
            ActiveDumpTrack(sessionId = 12, uid = 10_300, isActive = true),
            ActiveDumpTrack(sessionId = 13, uid = 10_400, isActive = false)
        )
        val uidMap = mapOf(
            10_100 to listOf("com.spotify.music"),
            10_200 to listOf("com.kurixutian.himig"),
            10_300 to listOf("com.kurixutian.himig.debug"),
            10_400 to listOf("com.google.android.youtube")
        )

        val allowed = AudioFlingerDumpParser.filterAllowedTracks(
            tracks = tracks,
            resolvePackagesForUid = { uidMap[it].orEmpty() },
            excludedPackages = HIMIG_EXCLUDED_PACKAGES
        )
        assertEquals(listOf(10 to "com.spotify.music"), allowed)
    }
}
