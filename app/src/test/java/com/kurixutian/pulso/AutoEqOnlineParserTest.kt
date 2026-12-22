package com.kurixutian.pulso

import com.kurixutian.pulso.data.AutoEqOnlineClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoEqOnlineParserTest {
    private val sampleIndex = """
        # AutoEq Results
        - [CMF by Nothing Buds 2 Plus (ANC on, pop)](./Regan%20Cipher/in-ear/CMF%20by%20Nothing%20Buds%202%20Plus%20(ANC%20on,%20pop)) by Regan Cipher
        - [CMF by Nothing Buds Pro 2](./Rtings/Bruel%20&%20Kjaer%205128%20in-ear/CMF%20by%20Nothing%20Buds%20Pro%202) by Rtings on Bruel & Kjaer 5128
        - [Sony WH-1000XM5](./crinacle/GRAS%2043AG-7%20over-ear/Sony%20WH-1000XM5) by crinacle
    """.trimIndent()

    @Test
    fun parseIndexAndMultiTokenSearch_findsCmfBudsEntries() {
        val entries = AutoEqOnlineClient.parseIndexMarkdown(sampleIndex)
        assertEquals(3, entries.size)

        val cmf = AutoEqOnlineClient.search(entries, "cmf buds 2")
        assertEquals(2, cmf.size)
        assertTrue(cmf.any { it.name == "CMF by Nothing Buds Pro 2" })

        val none = AutoEqOnlineClient.search(entries, "xiaomi sound outdoor")
        assertTrue(none.isEmpty())
    }

    @Test
    fun buildParametricEqUrl_encodesSpacesWithoutDoubleEncodingOrBreakingSymbols() {
        val entries = AutoEqOnlineClient.parseIndexMarkdown(sampleIndex)
        val pro2 = entries[1]
        val expected = "https://raw.githubusercontent.com/jaakkopasanen/AutoEq/master/results/" +
            "Rtings/Bruel%20&%20Kjaer%205128%20in-ear/CMF%20by%20Nothing%20Buds%20Pro%202/" +
            "CMF%20by%20Nothing%20Buds%20Pro%202%20ParametricEQ.txt"
        assertEquals(expected, pro2.parametricEqUrl)
    }
}
