package com.wavedroid.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches synchronized (.lrc) or plain lyrics from LRCLIB public API.
 */
@Singleton
class LyricsFetcher @Inject constructor(
    private val json: Json
) {
    suspend fun fetchLyrics(title: String, artist: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = cleanQueryPart(title)
            val cleanArtist = cleanQueryPart(artist)

            val encodedTitle = URLEncoder.encode(cleanTitle, "UTF-8")
            val encodedArtist = URLEncoder.encode(cleanArtist, "UTF-8")

            val directUrl = "https://lrclib.net/api/get?track_name=$encodedTitle&artist_name=$encodedArtist"
            val directBody = httpGet(directUrl)
            if (directBody != null) {
                extractLyricsFromObject(directBody)?.let { return@runCatching it }
            }

            val q = URLEncoder.encode("$cleanArtist $cleanTitle".trim(), "UTF-8")
            val searchUrl = "https://lrclib.net/api/search?q=$q"
            val searchBody = httpGet(searchUrl)
                ?: throw IllegalStateException("Şarkı sözü servisine ulaşılamadı.")

            val arr = json.parseToJsonElement(searchBody).jsonArray
            for (elem in arr) {
                val obj = elem.jsonObject
                val synced = obj["syncedLyrics"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "null" }
                if (synced != null) return@runCatching synced
                val plain = obj["plainLyrics"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "null" }
                if (plain != null) return@runCatching plain
            }

            throw IllegalStateException("Bu şarkı için söz bulunamadı.")
        }
    }

    private fun extractLyricsFromObject(body: String): String? = runCatching {
        val obj = json.parseToJsonElement(body).jsonObject
        val synced = obj["syncedLyrics"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "null" }
        val plain = obj["plainLyrics"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "null" }
        synced ?: plain
    }.getOrNull()

    private fun httpGet(urlString: String): String? {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "WaveDroid/1.0")
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun cleanQueryPart(raw: String): String {
        if (raw.equals("Bilinmeyen Sanatçı", ignoreCase = true)) return ""
        return raw
            .replace(Regex("""\([^)]*(official|video|audio|lyrics|hd|4k|klip)[^)]*\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[[^]]*]"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
