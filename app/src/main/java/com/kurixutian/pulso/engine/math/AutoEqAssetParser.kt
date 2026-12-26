package com.kurixutian.pulso.engine.math

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.Locale
import java.util.zip.GZIPInputStream

/** Parsed record from the bundled compressed AutoEQ TSV index. */
data class AutoEqAssetEntry(
    val id: String,
    val name: String,
    val brand: String,
    val category: String,
    val preampDb: Float,
    val bands: List<PeqBand>
)

/**
 * Pure-Kotlin parser and fast multi-token search for `autoeq_index.tsv.gz`.
 * Line format: `name\tbrand\tcategory\tpreampDb\tfilterSpec`
 * where `filterSpec` is semicolon-separated `TYPE:freqHz:gainDb:q`.
 */
object AutoEqAssetParser {
    private const val MIN_VALID_PREAMP_DB = -18f
    private const val MAX_VALID_PREAMP_DB = 6f

    data class ParseSummary(
        val entries: List<AutoEqAssetEntry>,
        val skippedLines: Int
    )

    fun parseGzip(input: InputStream): ParseSummary =
        GZIPInputStream(input).use { gz -> parseStream(gz) }

    fun parseStream(input: InputStream): ParseSummary =
        BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
            parseLines(reader.lineSequence())
        }

    fun parseText(raw: String): ParseSummary = parseLines(raw.lineSequence())

    fun parseLines(lines: Sequence<String>): ParseSummary {
        val entries = ArrayList<AutoEqAssetEntry>(256)
        var skipped = 0
        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val parsed = parseLine(line)
            if (parsed != null) {
                entries.add(parsed)
            } else {
                skipped++
            }
        }
        return ParseSummary(entries = entries, skippedLines = skipped)
    }

    fun parseLine(line: String): AutoEqAssetEntry? {
        val cols = line.split('\t')
        if (cols.size < 5) return null
        val name = cols[0].trim()
        val brand = cols[1].trim()
        val category = cols[2].trim()
        val preampRaw = cols[3].trim().toFloatOrNull() ?: return null
        if (name.isEmpty() || brand.isEmpty() || category.isEmpty()) return null
        if (preampRaw !in MIN_VALID_PREAMP_DB..MAX_VALID_PREAMP_DB) return null

        val bands = parseFilterSpec(cols[4].trim()) ?: return null
        if (bands.isEmpty() || bands.size > MAX_PEQ_BANDS) return null

        val id = "${brand}_${name}"
            .lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9]+"""), "_")
            .trim('_')

        return AutoEqAssetEntry(
            id = id,
            name = name,
            brand = brand,
            category = category,
            preampDb = preampRaw,
            bands = bands
        )
    }

    private fun parseFilterSpec(spec: String): List<PeqBand>? {
        if (spec.isEmpty()) return null
        val parts = spec.split(';')
        val bands = ArrayList<PeqBand>(parts.size)
        for (part in parts) {
            val trimmed = part.trim()
            if (trimmed.isEmpty()) continue
            val fields = trimmed.split(':')
            if (fields.size != 4) return null
            val type = parseFilterType(fields[0]) ?: return null
            val freq = fields[1].toFloatOrNull() ?: return null
            val gain = fields[2].toFloatOrNull() ?: return null
            val q = fields[3].toFloatOrNull() ?: return null
            if (freq !in MIN_FREQ_HZ..MAX_FREQ_HZ) return null
            if (gain !in MIN_PEQ_GAIN_DB..MAX_PEQ_GAIN_DB) return null
            if (q !in MIN_Q..MAX_Q) return null
            bands.add(
                PeqBand(
                    enabled = true,
                    type = type,
                    frequencyHz = freq,
                    gainDb = gain,
                    q = q
                )
            )
        }
        return bands
    }

    private fun parseFilterType(raw: String): PeqFilterType? = when (raw.trim().uppercase(Locale.ROOT)) {
        "PK" -> PeqFilterType.PK
        "LSC", "LS" -> PeqFilterType.LSC
        "HSC", "HS" -> PeqFilterType.HSC
        "LP", "LPQ" -> PeqFilterType.LP
        "HP", "HPQ" -> PeqFilterType.HP
        "BP" -> PeqFilterType.BP
        "NO", "NOTCH" -> PeqFilterType.NO
        else -> null
    }

    /** Fast case-insensitive multi-token search across name, brand, and category. */
    fun search(
        entries: List<AutoEqAssetEntry>,
        query: String,
        limit: Int = 60
    ): List<AutoEqAssetEntry> {
        val tokens = query.trim().lowercase(Locale.ROOT).split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return entries.take(limit)
        val out = ArrayList<AutoEqAssetEntry>(minOf(limit, entries.size))
        for (entry in entries) {
            val haystack = "${entry.name} ${entry.brand} ${entry.category}".lowercase(Locale.ROOT)
            if (tokens.all { haystack.contains(it) }) {
                out.add(entry)
                if (out.size >= limit) break
            }
        }
        return out
    }
}
