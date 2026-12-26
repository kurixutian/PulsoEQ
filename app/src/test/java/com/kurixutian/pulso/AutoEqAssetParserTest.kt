package com.kurixutian.pulso

import com.kurixutian.pulso.engine.math.AutoEqAssetParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AutoEqAssetParserTest {
    private fun resolveAssetFile(): File {
        val candidates = listOf(
            File("src/main/assets/autoeq_index.tsv.gz"),
            File("app/src/main/assets/autoeq_index.tsv.gz")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate autoeq_index.tsv.gz from ${File(".").absolutePath}")
    }

    @Test
    fun bundledGzipAsset_parsesCleanlyWithValidBoundsAndReasonableSize() {
        val asset = resolveAssetFile()
        assertTrue("Asset exceeds 350 KB cap: ${asset.length()} bytes", asset.length() < 350 * 1024)

        val summary = asset.inputStream().use { AutoEqAssetParser.parseGzip(it) }
        assertEquals("Unexpected skipped malformed lines", 0, summary.skippedLines)
        assertTrue("Expected >= 150 bundled entries, got ${summary.entries.size}", summary.entries.size >= 150)

        for (entry in summary.entries) {
            assertTrue("Blank name for ${entry.id}", entry.name.isNotBlank())
            assertTrue("Blank brand for ${entry.id}", entry.brand.isNotBlank())
            assertTrue("Blank category for ${entry.id}", entry.category.isNotBlank())
            assertTrue("Preamp out of range for ${entry.name}: ${entry.preampDb}", entry.preampDb in -18f..6f)
            assertTrue("Band count out of range for ${entry.name}: ${entry.bands.size}", entry.bands.size in 1..16)
            for (band in entry.bands) {
                assertTrue("Freq out of range for ${entry.name}: ${band.frequencyHz}", band.frequencyHz in 20f..20_000f)
                assertTrue("Gain out of range for ${entry.name}: ${band.gainDb}", band.gainDb in -18f..18f)
                assertTrue("Q out of range for ${entry.name}: ${band.q}", band.q in 0.1f..16.0f)
            }
        }
    }

    @Test
    fun multiTokenSearch_matchesBrandModelAndTargetsCaseInsensitively() {
        val summary = resolveAssetFile().inputStream().use { AutoEqAssetParser.parseGzip(it) }
        val entries = summary.entries

        val sonyXm5 = AutoEqAssetParser.search(entries, "sony xm5")
        assertTrue(sonyXm5.any { it.name.contains("WH-1000XM5") })
        assertTrue(sonyXm5.any { it.name.contains("WF-1000XM5") })

        val moondrop = AutoEqAssetParser.search(entries, "MOONDROP")
        assertTrue("Expected multiple Moondrop entries", moondrop.size >= 10)

        val harman = AutoEqAssetParser.search(entries, "harman")
        assertTrue(harman.any { it.name.contains("Harman Over-Ear 2018") })
        assertTrue(harman.any { it.name.contains("Harman IE 2019") })

        assertTrue(AutoEqAssetParser.search(entries, "zzzz_nonexistent_model_999").isEmpty())
    }

    @Test
    fun parser_skipsCommentsAndMalformedLinesSafely() {
        val raw = """
            # comment line
            Good Phone	Acme	IEM	-2.5	LSC:100:2.5:0.71;PK:3000:-1.5:1.8
            Bad Line Too Few Cols
            Bad Preamp	Acme	IEM	-99.0	PK:1000:1.0:1.0
            Bad Filter	Acme	IEM	-1.0	BOGUS:1000:1.0:1.0
        """.trimIndent()

        val summary = AutoEqAssetParser.parseText(raw)
        assertEquals(1, summary.entries.size)
        assertEquals(3, summary.skippedLines)
        assertEquals("Good Phone", summary.entries[0].name)
        assertEquals(2, summary.entries[0].bands.size)
    }
}
