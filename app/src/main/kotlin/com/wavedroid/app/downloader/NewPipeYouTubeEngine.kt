package com.wavedroid.app.downloader

import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.domain.model.AudioFormatOption
import com.wavedroid.app.domain.model.RemotePlaylistInfo
import com.wavedroid.app.domain.model.RemoteSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong

/**
 * Pure-JVM YouTube extraction engine powered by NewPipe Extractor.
 * Handles search, playlist inspection, format inspection, and direct audio URL resolution
 * without spawning heavy Python/yt-dlp subprocesses.
 */
@Singleton
class NewPipeYouTubeEngine internal constructor(
    private val downloader: Downloader
) {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        cookieStore: YouTubeCookieStore
    ) : this(
        downloader = NewPipeOkHttpDownloader(
            client = okHttpClient,
            cookieHeaderProvider = { cookieStore.getRawCookieHeader() }
        )
    )

    private val initLock = Any()

    @Volatile
    private var initialized = false

    fun ensureInitialized() {
        if (initialized) return
        synchronized(initLock) {
            if (!initialized) {
                NewPipe.init(downloader, Localization("tr", "TR"), ContentCountry("TR"))
                initialized = true
            }
        }
    }

    suspend fun extractAudioStreamUrl(videoUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            val trimmed = videoUrl.trim()
            val info = StreamInfo.getInfo(ServiceList.YouTube, trimmed)
            val audioCandidates = info.audioStreams.orEmpty().toCandidates()
            val fallbackVideoUrl = info.videoStreams.orEmpty()
                .filter { it.isUrl && it.content.startsWith("http", ignoreCase = true) }
                .maxByOrNull { it.bitrate }
                ?.content

            pickBestAudioStreamUrl(
                audioCandidates = audioCandidates,
                hlsUrl = info.hlsUrl,
                fallbackVideoUrl = fallbackVideoUrl
            ) ?: throw IllegalStateException("Ses akışı bulunamadı.")
        }
    }

    suspend fun search(query: String, limit: Int = 20): Result<List<RemoteSearchResult>> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureInitialized()
                val trimmed = query.trim()
                if (YtDlpParser.isYouTubeUrl(trimmed) && !YtDlpParser.isPlaylistUrl(trimmed)) {
                    val info = StreamInfo.getInfo(ServiceList.YouTube, trimmed)
                    return@runCatching listOf(info.toRemoteSearchResult())
                }

                val handler = ServiceList.YouTube.searchQHFactory.fromQuery(
                    trimmed,
                    listOf("videos"),
                    ""
                )
                val searchInfo = SearchInfo.getInfo(ServiceList.YouTube, handler)
                val seenIds = HashSet<String>()
                searchInfo.relatedItems.orEmpty()
                    .filterIsInstance<StreamInfoItem>()
                    .mapNotNull { item -> item.toRemoteSearchResult() }
                    .filter { seenIds.add(it.id) }
                    .take(limit.coerceAtLeast(1))
            }
        }

    suspend fun inspectPlaylist(url: String): Result<RemotePlaylistInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureInitialized()
                val trimmed = url.trim()
                val playlistInfo = PlaylistInfo.getInfo(ServiceList.YouTube, trimmed)
                val seenIds = HashSet<String>()
                val items = playlistInfo.relatedItems.orEmpty()
                    .mapNotNull { item -> item.toRemoteSearchResult() }
                    .filter { seenIds.add(it.id) }

                RemotePlaylistInfo(
                    title = playlistInfo.name.orEmpty().ifBlank { "YouTube Çalma Listesi" },
                    url = trimmed,
                    items = items
                )
            }
        }

    suspend fun fetchFormatOptions(videoUrl: String): Result<Pair<RemoteSearchResult?, List<AudioFormatOption>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureInitialized()
                val trimmed = videoUrl.trim()
                val info = StreamInfo.getInfo(ServiceList.YouTube, trimmed)
                val video = info.toRemoteSearchResult()
                val durationSec = info.duration.coerceAtLeast(1L)
                val candidates = info.audioStreams.orEmpty().toCandidates()
                val options = buildFormatOptions(
                    durationSeconds = durationSec,
                    audioCandidates = candidates
                )
                video to options
            }
        }

    private fun List<AudioStream>.toCandidates(): List<AudioStreamCandidate> =
        mapNotNull { stream ->
            if (!stream.isUrl) return@mapNotNull null
            val contentUrl = stream.content.orEmpty()
            if (!contentUrl.startsWith("http", ignoreCase = true)) return@mapNotNull null
            val format = stream.format
            val isM4a = format == MediaFormat.M4A ||
                format?.mimeType?.contains("mp4", ignoreCase = true) == true
            val isOpus = format == MediaFormat.OPUS ||
                format == MediaFormat.WEBMA_OPUS ||
                format == MediaFormat.WEBMA ||
                format?.mimeType?.contains("opus", ignoreCase = true) == true ||
                stream.codec.orEmpty().contains("opus", ignoreCase = true)
            val bitrateBps = when {
                stream.bitrate > 0 -> stream.bitrate
                stream.averageBitrate > 0 -> stream.averageBitrate * 1000
                else -> 0
            }
            AudioStreamCandidate(
                url = contentUrl,
                isM4a = isM4a,
                isOpus = isOpus,
                bitrateBps = bitrateBps
            )
        }

    private fun StreamInfo.toRemoteSearchResult(): RemoteSearchResult {
        val rawUrl = url.orEmpty()
        val id = FastStreamResolver.extractVideoId(rawUrl) ?: id.orEmpty().ifBlank { rawUrl }
        return RemoteSearchResult(
            id = id,
            url = rawUrl.ifBlank { "https://www.youtube.com/watch?v=$id" },
            title = name.orEmpty().ifBlank { "Bilinmeyen Parça" },
            artist = uploaderName.orEmpty().ifBlank { "Bilinmeyen Sanatçı" },
            durationSeconds = duration.coerceAtLeast(0L),
            thumbnailUrl = pickBestThumbnail(thumbnails),
            viewCount = viewCount.takeIf { it > 0L }
        )
    }

    private fun StreamInfoItem.toRemoteSearchResult(): RemoteSearchResult? {
        val rawUrl = url.orEmpty()
        if (rawUrl.isBlank()) return null
        val id = FastStreamResolver.extractVideoId(rawUrl) ?: rawUrl
        return RemoteSearchResult(
            id = id,
            url = rawUrl,
            title = name.orEmpty().ifBlank { "Bilinmeyen Parça" },
            artist = uploaderName.orEmpty().ifBlank { "Bilinmeyen Sanatçı" },
            durationSeconds = duration.coerceAtLeast(0L),
            thumbnailUrl = pickBestThumbnail(thumbnails),
            viewCount = viewCount.takeIf { it > 0L }
        )
    }

    private fun pickBestThumbnail(images: List<Image>?): String? {
        val pairs = images.orEmpty().map { image ->
            image.url to maxOf(image.width, image.height)
        }
        return pickBestThumbnailUrl(pairs)
    }

    data class AudioStreamCandidate(
        val url: String,
        val isM4a: Boolean,
        val bitrateBps: Int,
        val isOpus: Boolean = !isM4a
    )

    companion object {
        fun pickBestAudioStreamUrl(
            audioCandidates: List<AudioStreamCandidate>,
            hlsUrl: String?,
            fallbackVideoUrl: String?
        ): String? {
            val validAudio = audioCandidates.filter { it.url.startsWith("http", ignoreCase = true) }
            if (validAudio.isNotEmpty()) {
                val best = validAudio.maxWithOrNull(
                    compareBy<AudioStreamCandidate>(
                        { if (it.isM4a) 1 else 0 },
                        { it.bitrateBps }
                    )
                )
                if (best != null) return best.url
            }

            if (!hlsUrl.isNullOrBlank() && hlsUrl.startsWith("http", ignoreCase = true)) {
                return hlsUrl
            }

            if (!fallbackVideoUrl.isNullOrBlank() && fallbackVideoUrl.startsWith("http", ignoreCase = true)) {
                return fallbackVideoUrl
            }

            return null
        }

        fun pickBestThumbnailUrl(thumbnails: List<Pair<String, Int>>): String? =
            thumbnails
                .filter { (url, _) -> url.startsWith("http", ignoreCase = true) }
                .maxByOrNull { (_, size) -> size }
                ?.first

        fun buildFormatOptions(
            durationSeconds: Long,
            audioCandidates: List<AudioStreamCandidate>
        ): List<AudioFormatOption> {
            val safeDuration = durationSeconds.coerceAtLeast(1L)
            val bestM4a = audioCandidates
                .filter { it.isM4a }
                .maxByOrNull { it.bitrateBps }
            val bestOpus = audioCandidates
                .filter { it.isOpus }
                .maxByOrNull { it.bitrateBps }

            val m4aKbps = ((bestM4a?.bitrateBps ?: 0) / 1000.0)
                .roundToLong().toInt().takeIf { it > 0 }?.coerceAtLeast(96) ?: 128
            val opusKbps = ((bestOpus?.bitrateBps ?: 0) / 1000.0)
                .roundToLong().toInt().takeIf { it > 0 }?.coerceAtLeast(96) ?: 160

            fun estimateBytes(kbps: Int): Long = (safeDuration * kbps * 1000L) / 8L

            return listOf(
                AudioFormatOption(
                    format = AudioFormat.M4A,
                    bitrateKbps = m4aKbps,
                    label = "M4A (AAC)",
                    subtitle = "Hızlı indirme • ~$m4aKbps kbps",
                    estimatedBytes = estimateBytes(m4aKbps),
                    formatSelector = "bestaudio[ext=m4a]/bestaudio",
                    requiresTranscode = false
                ),
                AudioFormatOption(
                    format = AudioFormat.OPUS,
                    bitrateKbps = opusKbps,
                    label = "Opus",
                    subtitle = "Küçük boyut, yüksek kalite • ~$opusKbps kbps",
                    estimatedBytes = estimateBytes(opusKbps),
                    formatSelector = "bestaudio[acodec*=opus]/bestaudio",
                    requiresTranscode = true
                ),
                AudioFormatOption(
                    format = AudioFormat.MP3,
                    bitrateKbps = 320,
                    label = "MP3 • 320 kbps",
                    subtitle = "En yüksek MP3 kalitesi (FFmpeg)",
                    estimatedBytes = estimateBytes(320) + 150_000L,
                    formatSelector = "bestaudio/best",
                    requiresTranscode = true
                ),
                AudioFormatOption(
                    format = AudioFormat.MP3,
                    bitrateKbps = 192,
                    label = "MP3 • 192 kbps",
                    subtitle = "Dengeli kalite ve boyut (FFmpeg)",
                    estimatedBytes = estimateBytes(192) + 150_000L,
                    formatSelector = "bestaudio/best",
                    requiresTranscode = true
                ),
                AudioFormatOption(
                    format = AudioFormat.MP3,
                    bitrateKbps = 128,
                    label = "MP3 • 128 kbps",
                    subtitle = "Tasarruflu MP3 boyutu (FFmpeg)",
                    estimatedBytes = estimateBytes(128) + 150_000L,
                    formatSelector = "bestaudio/best",
                    requiresTranscode = true
                )
            )
        }
    }
}
