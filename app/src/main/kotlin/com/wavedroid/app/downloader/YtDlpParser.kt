package com.wavedroid.app.downloader

import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.domain.model.AudioFormatOption
import com.wavedroid.app.domain.model.RemotePlaylistInfo
import com.wavedroid.app.domain.model.RemoteSearchResult
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.util.Locale
import kotlin.math.roundToLong

data class ParsedProgressLine(
    val percent: Float,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedText: String,
    val isConverting: Boolean
)

/**
 * Pure Kotlin parser for yt-dlp JSON metadata, URLs, format size estimation, and progress output.
 */
object YtDlpParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val youtubeUrlRegex = Regex(
        """^(https?://)?(www\.|m\.|music\.)?(youtube\.com|youtu\.be)/.+""",
        RegexOption.IGNORE_CASE
    )

    private val playlistUrlRegex = Regex(
        """([?&]list=[^&]+|/playlist\?)""",
        RegexOption.IGNORE_CASE
    )

    private val downloadProgressRegex = Regex(
        """\[download\]\s+(\d+(?:\.\d+)?)%\s+of\s+~?\s*([\d.]+)\s*([KMGTP]?i?B)(?:\s+at\s+([^\s]+))?""",
        RegexOption.IGNORE_CASE
    )

    fun isYouTubeUrl(input: String): Boolean =
        youtubeUrlRegex.containsMatchIn(input.trim())

    fun isPlaylistUrl(input: String): Boolean {
        val trimmed = input.trim()
        return isYouTubeUrl(trimmed) && playlistUrlRegex.containsMatchIn(trimmed)
    }

    fun parseFlatSearchNdjson(ndjson: String): List<RemoteSearchResult> {
        val results = mutableListOf<RemoteSearchResult>()
        val seenIds = HashSet<String>()

        ndjson.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("{") && it.endsWith("}") }
            .forEach { line ->
                runCatching {
                    val obj = json.parseToJsonElement(line).jsonObject
                    val item = parseSearchEntry(obj)
                    if (item != null && seenIds.add(item.id)) {
                        results.add(item)
                    }
                }
            }
        return results
    }

    fun parsePlaylistNdjson(ndjson: String, fallbackUrl: String): RemotePlaylistInfo {
        var playlistTitle = "YouTube Çalma Listesi"
        val items = mutableListOf<RemoteSearchResult>()
        val seenIds = HashSet<String>()

        ndjson.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("{") && it.endsWith("}") }
            .forEach { line ->
                runCatching {
                    val obj = json.parseToJsonElement(line).jsonObject
                    obj.stringOrNull("playlist_title")?.takeIf { it.isNotBlank() }?.let {
                        playlistTitle = it
                    }
                    if (obj.stringOrNull("_type") == "playlist") {
                        obj.stringOrNull("title")?.takeIf { it.isNotBlank() }?.let {
                            playlistTitle = it
                        }
                        val entries = obj["entries"] as? JsonArray
                        entries?.forEach { elem ->
                            runCatching {
                                parseSearchEntry(elem.jsonObject)?.let { item ->
                                    if (seenIds.add(item.id)) items.add(item)
                                }
                            }
                        }
                    } else {
                        parseSearchEntry(obj)?.let { item ->
                            if (seenIds.add(item.id)) items.add(item)
                        }
                    }
                }
            }

        return RemotePlaylistInfo(
            title = playlistTitle,
            url = fallbackUrl,
            items = items
        )
    }

    fun parseSingleVideoFormats(jsonText: String): Pair<RemoteSearchResult?, List<AudioFormatOption>> {
        val fullObject = run {
            val start = jsonText.indexOf('{')
            val end = jsonText.lastIndexOf('}')
            if (start >= 0 && end > start) {
                runCatching { json.parseToJsonElement(jsonText.substring(start, end + 1)).jsonObject }.getOrNull()
            } else {
                null
            }
        }

        val obj = fullObject ?: jsonText.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("{") && it.endsWith("}") }
            .mapNotNull { line -> runCatching { json.parseToJsonElement(line).jsonObject }.getOrNull() }
            .firstOrNull { it.containsKey("id") || it.containsKey("formats") }
            ?: return null to defaultFallbackOptions(durationSec = 180L)
            ?: return null to defaultFallbackOptions(durationSec = 180L)

        val video = parseSearchEntry(obj)
        val durationSec = obj.doubleOrNull("duration")?.roundToLong()?.coerceAtLeast(1L)
            ?: video?.durationSeconds?.coerceAtLeast(1L)
            ?: 180L

        val formatsArray = obj["formats"] as? JsonArray
        val options = buildFormatOptions(formatsArray, durationSec)
        return video to options
    }

    fun buildFormatOptions(formats: JsonArray?, durationSec: Long): List<AudioFormatOption> {
        val audioOnlyFormats = formats?.mapNotNull { element ->
            runCatching { element.jsonObject }.getOrNull()
        }?.filter { fmt ->
            val vcodec = fmt.stringOrNull("vcodec").orEmpty()
            val acodec = fmt.stringOrNull("acodec").orEmpty()
            (vcodec == "none" || vcodec.isBlank()) && acodec != "none" && acodec.isNotBlank()
        }.orEmpty()

        val bestM4a = audioOnlyFormats
            .filter {
                val ext = it.stringOrNull("ext").orEmpty()
                val acodec = it.stringOrNull("acodec").orEmpty()
                ext.equals("m4a", ignoreCase = true) || acodec.startsWith("mp4a", ignoreCase = true)
            }
            .maxByOrNull { it.doubleOrNull("abr") ?: it.doubleOrNull("tbr") ?: 0.0 }

        val bestOpus = audioOnlyFormats
            .filter {
                val ext = it.stringOrNull("ext").orEmpty()
                val acodec = it.stringOrNull("acodec").orEmpty()
                ext.equals("webm", ignoreCase = true) || acodec.contains("opus", ignoreCase = true)
            }
            .maxByOrNull { it.doubleOrNull("abr") ?: it.doubleOrNull("tbr") ?: 0.0 }

        val m4aBitrate = (bestM4a?.doubleOrNull("abr") ?: bestM4a?.doubleOrNull("tbr") ?: 128.0)
            .roundToLong().toInt().coerceAtLeast(96)
        val m4aBytes = estimateFormatBytes(bestM4a, durationSec, m4aBitrate)

        val opusBitrate = (bestOpus?.doubleOrNull("abr") ?: bestOpus?.doubleOrNull("tbr") ?: 160.0)
            .roundToLong().toInt().coerceAtLeast(96)
        val opusBytes = estimateFormatBytes(bestOpus, durationSec, opusBitrate)

        return listOf(
            AudioFormatOption(
                format = AudioFormat.M4A,
                bitrateKbps = m4aBitrate,
                label = "M4A (AAC)",
                subtitle = "Hızlı indirme • ~$m4aBitrate kbps",
                estimatedBytes = m4aBytes,
                formatSelector = "bestaudio[ext=m4a]/bestaudio",
                requiresTranscode = false
            ),
            AudioFormatOption(
                format = AudioFormat.OPUS,
                bitrateKbps = opusBitrate,
                label = "Opus",
                subtitle = "Küçük boyut, yüksek kalite • ~$opusBitrate kbps",
                estimatedBytes = opusBytes,
                formatSelector = "bestaudio[acodec*=opus]/bestaudio",
                requiresTranscode = true
            ),
            AudioFormatOption(
                format = AudioFormat.MP3,
                bitrateKbps = 320,
                label = "MP3 • 320 kbps",
                subtitle = "En yüksek MP3 kalitesi (FFmpeg)",
                estimatedBytes = estimateBytesByBitrate(durationSec, 320) + 150_000L,
                formatSelector = "bestaudio/best",
                requiresTranscode = true
            ),
            AudioFormatOption(
                format = AudioFormat.MP3,
                bitrateKbps = 192,
                label = "MP3 • 192 kbps",
                subtitle = "Dengeli kalite ve boyut (FFmpeg)",
                estimatedBytes = estimateBytesByBitrate(durationSec, 192) + 150_000L,
                formatSelector = "bestaudio/best",
                requiresTranscode = true
            ),
            AudioFormatOption(
                format = AudioFormat.MP3,
                bitrateKbps = 128,
                label = "MP3 • 128 kbps",
                subtitle = "Tasarruflu MP3 boyutu (FFmpeg)",
                estimatedBytes = estimateBytesByBitrate(durationSec, 128) + 150_000L,
                formatSelector = "bestaudio/best",
                requiresTranscode = true
            )
        )
    }

    fun defaultFallbackOptions(durationSec: Long): List<AudioFormatOption> =
        buildFormatOptions(formats = null, durationSec = durationSec.coerceAtLeast(1L))

    fun parseProgressLine(line: String): ParsedProgressLine? {
        if (line.contains("[ExtractAudio]", ignoreCase = true) ||
            line.contains("[ffmpeg]", ignoreCase = true) ||
            line.contains("[EmbedThumbnail]", ignoreCase = true) ||
            line.contains("[Metadata]", ignoreCase = true)
        ) {
            return ParsedProgressLine(
                percent = 99f,
                downloadedBytes = 0L,
                totalBytes = 0L,
                speedText = "Dönüştürülüyor...",
                isConverting = true
            )
        }

        val match = downloadProgressRegex.find(line) ?: return null
        val percent = match.groupValues[1].toFloatOrNull()?.coerceIn(0f, 100f) ?: return null
        val totalVal = match.groupValues[2].toDoubleOrNull() ?: return null
        val unit = match.groupValues[3]
        val speed = match.groupValues.getOrNull(4).orEmpty()

        val totalBytes = toBytes(totalVal, unit)
        val downloadedBytes = ((percent / 100.0) * totalBytes).roundToLong()

        return ParsedProgressLine(
            percent = percent,
            downloadedBytes = downloadedBytes,
            totalBytes = totalBytes,
            speedText = speed,
            isConverting = false
        )
    }

    private fun parseSearchEntry(obj: JsonObject): RemoteSearchResult? {
        val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() } ?: return null
        val title = obj.stringOrNull("title")?.takeIf { it.isNotBlank() } ?: return null
        if (title == "[Deleted video]" || title == "[Private video]") return null

        val rawUrl = obj.stringOrNull("webpage_url")
            ?: obj.stringOrNull("url")
            ?: "https://www.youtube.com/watch?v=$id"
        val normalizedUrl = if (rawUrl.startsWith("http")) {
            rawUrl
        } else {
            "https://www.youtube.com/watch?v=$id"
        }

        val artist = obj.stringOrNull("artist")
            ?: obj.stringOrNull("channel")
            ?: obj.stringOrNull("uploader")
            ?: "Bilinmeyen Sanatçı"

        val duration = obj.doubleOrNull("duration")?.roundToLong() ?: 0L
        val thumbnail = obj.stringOrNull("thumbnail")
            ?: (obj["thumbnails"] as? JsonArray)
                ?.lastOrNull()
                ?.let { runCatching { it.jsonObject.stringOrNull("url") }.getOrNull() }
            ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"

        val viewCount = obj.longOrNull("view_count")

        return RemoteSearchResult(
            id = id,
            url = normalizedUrl,
            title = title,
            artist = artist,
            durationSeconds = duration,
            thumbnailUrl = thumbnail,
            viewCount = viewCount
        )
    }

    private fun estimateFormatBytes(
        fmt: JsonObject?,
        durationSec: Long,
        fallbackBitrateKbps: Int
    ): Long {
        if (fmt != null) {
            val exact = fmt.longOrNull("filesize")
            if (exact != null && exact > 0L) return exact
            val approx = fmt.longOrNull("filesize_approx")
            if (approx != null && approx > 0L) return approx
            val tbr = fmt.doubleOrNull("abr") ?: fmt.doubleOrNull("tbr")
            if (tbr != null && tbr > 0.0) {
                return estimateBytesByBitrate(durationSec, tbr.roundToLong().toInt())
            }
        }
        return estimateBytesByBitrate(durationSec, fallbackBitrateKbps)
    }

    private fun estimateBytesByBitrate(durationSec: Long, bitrateKbps: Int): Long {
        val safeDuration = durationSec.coerceAtLeast(1L)
        return (bitrateKbps.toLong() * 1000L / 8L) * safeDuration
    }

    private fun toBytes(value: Double, unit: String): Long {
        val multiplier = when (unit.uppercase(Locale.US)) {
            "B" -> 1.0
            "KB" -> 1_000.0
            "KIB" -> 1_024.0
            "MB" -> 1_000_000.0
            "MIB" -> 1_048_576.0
            "GB" -> 1_000_000_000.0
            "GIB" -> 1_073_741_824.0
            else -> 1_048_576.0
        }
        return (value * multiplier).roundToLong()
    }

    private fun JsonObject.stringOrNull(key: String): String? =
        this[key]?.jsonPrimitive?.let { if (it.isString) it.content else it.content.takeIf { c -> c != "null" } }

    private fun JsonObject.doubleOrNull(key: String): Double? =
        this[key]?.jsonPrimitive?.doubleOrNull

    private fun JsonObject.longOrNull(key: String): Long? =
        this[key]?.jsonPrimitive?.longOrNull
}
