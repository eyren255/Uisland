package com.uisland.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

data class LyricLine(
    val timeMs: Long,
    val text: String,
)

/** Pure LRC parser + lightweight LRCLIB client (zero extra dependencies, bounded cache). */
object LyricsEngine {
    private val TIMESTAMP_REGEX = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val NOISE_TAG_REGEX = Regex(
        pattern = "(?i)(\\([^)]*(?:official|lyric|audio|video|hd|mv|visualizer|remaster|slowed|reverb|feat\\.?|ft\\.?)[^)]*\\)|\\[[^]]*(?:official|lyric|audio|video|hd|mv|visualizer|remaster|slowed|reverb|feat\\.?|ft\\.?)[^]]*]|\\b(?:720p|1080p|4k|hd|lyrics?|official\\s+video|official\\s+audio)\\b)",
    )
    private val MULTI_SPACE_REGEX = Regex("\\s{2,}")

    private val cacheLock = Any()
    private val cache = object : LinkedHashMap<String, List<LyricLine>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<LyricLine>>?): Boolean = size > 32
    }

    fun parseLrc(lrc: String): List<LyricLine> {
        if (lrc.isBlank()) return emptyList()
        val parsed = ArrayList<LyricLine>()
        lrc.lineSequence().forEach { rawLine ->
            val matches = TIMESTAMP_REGEX.findAll(rawLine).toList()
            if (matches.isEmpty()) return@forEach
            val text = TIMESTAMP_REGEX.replace(rawLine, "").trim()
            if (text.isEmpty()) return@forEach
            matches.forEach { m ->
                val min = m.groupValues[1].toLongOrNull() ?: return@forEach
                val sec = m.groupValues[2].toLongOrNull() ?: return@forEach
                val fracRaw = m.groupValues[3]
                val ms = when (fracRaw.length) {
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    3 -> fracRaw.toLongOrNull() ?: 0L
                    else -> 0L
                }
                parsed.add(LyricLine(timeMs = (min * 60_000L) + (sec * 1000L) + ms, text = text))
            }
        }
        return parsed.sortedBy { it.timeMs }
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || positionMs < lines.first().timeMs) return -1
        var low = 0
        var high = lines.lastIndex
        var ans = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                ans = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return ans
    }

    fun cleanTrackTitle(raw: String): String =
        raw.substringBefore('|')
            .let { NOISE_TAG_REGEX.replace(it, " ") }
            .let { MULTI_SPACE_REGEX.replace(it, " ") }
            .trim()
            .ifBlank { raw.trim() }

    /** Blocking network lookup (call strictly from Dispatchers.IO). Caches misses too so tracks aren't re-queried. */
    fun fetchSyncedLyrics(title: String, artist: String, durationSec: Int): List<LyricLine> {
        val cleanTitle = cleanTrackTitle(title)
        val cleanArtist = artist.substringBefore(',').trim()
        val cacheKey = "${title.lowercase()}|${artist.lowercase()}|$durationSec"
        synchronized(cacheLock) {
            cache[cacheKey]?.let { return it }
        }

        val exact = queryGet(title, artist, durationSec)
            .ifEmpty { if (cleanTitle != title || cleanArtist != artist) queryGet(cleanTitle, cleanArtist, durationSec) else emptyList() }
            .ifEmpty { querySearch(cleanTitle, cleanArtist, durationSec) }

        if (exact.isNotEmpty()) {
            synchronized(cacheLock) {
                cache[cacheKey] = exact
            }
        }
        return exact
    }

    private fun queryGet(title: String, artist: String, durationSec: Int): List<LyricLine> = runCatching {
        val params = buildString {
            append("track_name=").append(enc(title))
            if (artist.isNotBlank()) append("&artist_name=").append(enc(artist))
            if (durationSec > 0) append("&duration=").append(durationSec)
        }
        val body = httpGet("https://lrclib.net/api/get?$params") ?: return@runCatching emptyList()
        val json = JSONObject(body)
        parseLrc(json.optString("syncedLyrics", ""))
    }.getOrDefault(emptyList())

    private fun querySearch(title: String, artist: String, durationSec: Int): List<LyricLine> = runCatching {
        val params = buildString {
            append("track_name=").append(enc(title))
            if (artist.isNotBlank()) append("&artist_name=").append(enc(artist))
        }
        val body = httpGet("https://lrclib.net/api/search?$params") ?: return@runCatching emptyList()
        val arr = JSONArray(body)
        var bestSynced = ""
        var bestDiff = Int.MAX_VALUE
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val synced = obj.optString("syncedLyrics", "")
            if (synced.isBlank()) continue
            if (durationSec <= 0) return@runCatching parseLrc(synced)
            val d = obj.optDouble("duration", -1.0)
            val diff = if (d > 0) abs(d.toInt() - durationSec) else 999
            if (diff < bestDiff) {
                bestDiff = diff
                bestSynced = synced
            }
        }
        parseLrc(bestSynced)
    }.getOrDefault(emptyList())

    private fun httpGet(urlStr: String): String? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7000
            readTimeout = 7000
            setRequestProperty("User-Agent", "Uisland/0.4.0-beta (Android)")
        }
        return try {
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
