package com.kurixutian.pulso.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class AutoEqOnlineEntry(
    val name: String,
    val source: String,
    val relativePath: String
) {
    val parametricEqUrl: String
        get() = AutoEqOnlineClient.buildParametricEqUrl(this)
}

/**
 * Zero-dependency online client for the official `jaakkopasanen/AutoEq` GitHub database.
 * Caches `INDEX.md` locally for 7 days so searching 5,000+ headphones & IEMs stays instant.
 */
object AutoEqOnlineClient {
    private const val RAW_BASE = "https://raw.githubusercontent.com/jaakkopasanen/AutoEq/master/results"
    private const val INDEX_URL = "$RAW_BASE/INDEX.md"
    private const val CACHE_FILE_NAME = "autoeq_index.md"
    private const val CACHE_TTL_MS = 7L * 24L * 60L * 60L * 1000L
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 12_000

    @Volatile
    private var memoryCache: List<AutoEqOnlineEntry>? = null

    fun parseIndexMarkdown(markdown: String): List<AutoEqOnlineEntry> {
        val result = ArrayList<AutoEqOnlineEntry>(512)
        for (rawLine in markdown.lineSequence()) {
            val line = rawLine.trim()
            if (!line.startsWith("- [")) continue
            val nameEnd = line.indexOf("](./", startIndex = 3)
            if (nameEnd < 0) continue
            val name = line.substring(3, nameEnd).trim()
            val pathStart = nameEnd + 4
            val byIdx = line.lastIndexOf(") by ")
            val pathEnd = if (byIdx >= pathStart) byIdx else line.lastIndexOf(')')
            if (pathEnd <= pathStart) continue
            val relPath = line.substring(pathStart, pathEnd).trim().trimStart('/').trimEnd('/')
            val source = if (byIdx >= pathStart) line.substring(byIdx + 5).trim().ifEmpty { "AutoEq" } else "AutoEq"
            if (name.isNotEmpty() && relPath.isNotEmpty()) {
                result.add(AutoEqOnlineEntry(name = name, source = source, relativePath = relPath))
            }
        }
        return result
    }

    fun buildParametricEqUrl(entry: AutoEqOnlineEntry): String {
        val decodedSegments = entry.relativePath.split('/').filter { it.isNotEmpty() }.map { seg ->
            // INDEX.md already percent-encodes spaces as %20; normalize cleanly without double-encoding.
            encodePathSegment(seg.replace("%20", " "))
        }
        val fileSeg = encodePathSegment("${entry.name} ParametricEQ.txt")
        return "$RAW_BASE/${decodedSegments.joinToString("/")}/$fileSeg"
    }

    fun search(entries: List<AutoEqOnlineEntry>, query: String, limit: Int = 20): List<AutoEqOnlineEntry> {
        val tokens = query.trim().lowercase().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return entries.take(limit)
        val matches = ArrayList<AutoEqOnlineEntry>(limit)
        for (item in entries) {
            val haystack = "${item.name} ${item.source}".lowercase()
            if (tokens.all { haystack.contains(it) }) {
                matches.add(item)
                if (matches.size >= limit) break
            }
        }
        return matches
    }

    suspend fun loadIndex(cacheDir: File?, forceRefresh: Boolean = false): Result<List<AutoEqOnlineEntry>> =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) {
                memoryCache?.let { if (it.isNotEmpty()) return@withContext Result.success(it) }
                val cacheFile = cacheDir?.let { File(it, CACHE_FILE_NAME) }
                if (cacheFile != null && cacheFile.exists() &&
                    System.currentTimeMillis() - cacheFile.lastModified() < CACHE_TTL_MS
                ) {
                    val parsed = runCatching { parseIndexMarkdown(cacheFile.readText(Charsets.UTF_8)) }.getOrNull()
                    if (!parsed.isNullOrEmpty()) {
                        memoryCache = parsed
                        return@withContext Result.success(parsed)
                    }
                }
            }
            runCatching {
                val text = httpGet(INDEX_URL)
                val parsed = parseIndexMarkdown(text)
                if (parsed.isEmpty()) error("AutoEq index returned no entries.")
                cacheDir?.let { dir ->
                    runCatching { File(dir, CACHE_FILE_NAME).writeText(text, Charsets.UTF_8) }
                }
                memoryCache = parsed
                parsed
            }
        }

    suspend fun fetchParametricEqTxt(entry: AutoEqOnlineEntry): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching { httpGet(entry.parametricEqUrl) }
        }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", "PulsoEQ-Android")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code from AutoEq")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun encodePathSegment(raw: String): String =
        URLEncoder.encode(raw, "UTF-8")
            .replace("+", "%20")
            .replace("%28", "(")
            .replace("%29", ")")
            .replace("%2C", ",")
            .replace("%26", "&")
}
