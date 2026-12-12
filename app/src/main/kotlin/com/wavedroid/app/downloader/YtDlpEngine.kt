package com.wavedroid.app.downloader

import android.content.Context
import android.util.Log
import com.wavedroid.app.data.local.DownloadTaskEntity
import com.wavedroid.app.data.local.UserPreferencesRepository
import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.domain.model.AudioFormatOption
import com.wavedroid.app.domain.model.RemotePlaylistInfo
import com.wavedroid.app.domain.model.RemoteSearchResult
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

enum class EngineInitState {
    NOT_INITIALIZED,
    INITIALIZING,
    READY,
    ERROR
}

@Singleton
class YtDlpEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: UserPreferencesRepository,
    private val cookieStore: YouTubeCookieStore
) {
    private val initMutex = Mutex()
    private val _initState = MutableStateFlow(EngineInitState.NOT_INITIALIZED)
    val initState: StateFlow<EngineInitState> = _initState.asStateFlow()

    private val _initError = MutableStateFlow<String?>(null)
    val initError: StateFlow<String?> = _initError.asStateFlow()

    suspend fun ensureInitialized(): Boolean = withContext(Dispatchers.IO) {
        if (_initState.value == EngineInitState.READY) return@withContext true

        initMutex.withLock {
            if (_initState.value == EngineInitState.READY) return@withLock true
            _initState.value = EngineInitState.INITIALIZING
            _initError.value = null
            try {
                YoutubeDL.getInstance().init(context)
                FFmpeg.getInstance().init(context)
                val version = runCatching { YoutubeDL.getInstance().version(context) }.getOrNull().orEmpty()
                if (version.isNotBlank()) {
                    preferencesRepository.setYtDlpVersion(version)
                }
                _initState.value = EngineInitState.READY
                true
            } catch (e: Throwable) {
                Log.e("YtDlpEngine", "Init failed", e)
                _initError.value = e.message ?: "yt-dlp başlatılamadı"
                _initState.value = EngineInitState.ERROR
                false
            }
        }
    }

    suspend fun getInstalledVersion(): String = withContext(Dispatchers.IO) {
        ensureInitialized()
        runCatching { YoutubeDL.getInstance().version(context) }.getOrNull().orEmpty()
    }

    suspend fun updateYtDlp(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!ensureInitialized()) {
                throw IllegalStateException(_initError.value ?: "yt-dlp başlatılamadı")
            }
            val status = YoutubeDL.getInstance().updateYoutubeDL(
                context,
                YoutubeDL.UpdateChannel.STABLE
            )
            val version = runCatching { YoutubeDL.getInstance().version(context) }.getOrNull().orEmpty()
            if (version.isNotBlank()) {
                preferencesRepository.setYtDlpVersion(version)
            }
            when (status) {
                YoutubeDL.UpdateStatus.DONE -> "yt-dlp güncellendi ($version)"
                YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "yt-dlp zaten güncel ($version)"
                else -> "Güncelleme durumu: $status"
            }
        }
    }

    suspend fun search(query: String, limit: Int = 15): Result<List<RemoteSearchResult>> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireReady()
                val trimmed = query.trim()
                val target = if (YtDlpParser.isYouTubeUrl(trimmed)) trimmed else "ytsearch$limit:$trimmed"
                val request = YoutubeDLRequest(target).apply {
                    attachCookiesIfAvailable()
                    addOption("--flat-playlist")
                    addOption("--dump-json")
                    addOption("--no-warnings")
                    addOption("--skip-download")
                }
                val response = YoutubeDL.getInstance().execute(request)
                YtDlpParser.parseFlatSearchNdjson(response.out.orEmpty())
            }
        }

    suspend fun inspectPlaylist(url: String): Result<RemotePlaylistInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireReady()
                val request = YoutubeDLRequest(url.trim()).apply {
                    attachCookiesIfAvailable()
                    addOption("--flat-playlist")
                    addOption("--dump-json")
                    addOption("--no-warnings")
                    addOption("--skip-download")
                }
                val response = YoutubeDL.getInstance().execute(request)
                YtDlpParser.parsePlaylistNdjson(response.out.orEmpty(), url.trim())
            }
        }

    suspend fun fetchFormatOptions(videoUrl: String): Result<Pair<RemoteSearchResult?, List<AudioFormatOption>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireReady()
                val request = YoutubeDLRequest(videoUrl.trim()).apply {
                    attachCookiesIfAvailable()
                    addOption("--dump-single-json")
                    addOption("--no-playlist")
                    addOption("--no-warnings")
                    addOption("--skip-download")
                }
                val response = YoutubeDL.getInstance().execute(request)
                YtDlpParser.parseSingleVideoFormats(response.out.orEmpty())
            }
        }

    suspend fun extractPreviewStreamUrl(videoUrl: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireReady()
                val trimmed = videoUrl.trim()
                val isSignedIn = cookieStore.isSignedIn.value

                val primaryRequest = YoutubeDLRequest(trimmed).apply {
                    attachCookiesIfAvailable()
                    addOption("-f", "bestaudio[ext=m4a]/bestaudio*/best")
                    addOption("--get-url")
                    addOption("--no-playlist")
                    addOption("--no-warnings")
                    addOption("--no-check-certificates")
                    addOption("--no-cache-dir")
                }

                val primaryResult = runCatching {
                    YoutubeDL.getInstance().execute(primaryRequest).out
                        .orEmpty()
                        .lineSequence()
                        .map { it.trim() }
                        .firstOrNull { it.startsWith("http") }
                }

                val primaryUrl = primaryResult.getOrNull()
                if (primaryUrl != null) return@runCatching primaryUrl

                val primaryErrMsg = primaryResult.exceptionOrNull()?.message
                if (YtDlpErrorMapper.isBotCheckOrAuthError(primaryErrMsg)) {
                    throw IllegalStateException(
                        YtDlpErrorMapper.toUserFriendlyMessage(primaryErrMsg, isSignedIn),
                        primaryResult.exceptionOrNull()
                    )
                }

                val fallbackRequest = YoutubeDLRequest(trimmed).apply {
                    attachCookiesIfAvailable()
                    addOption("--get-url")
                    addOption("--no-playlist")
                    addOption("--no-warnings")
                    addOption("--no-check-certificates")
                    addOption("--no-cache-dir")
                }
                val fallbackUrl = try {
                    YoutubeDL.getInstance().execute(fallbackRequest).out
                        .orEmpty()
                        .lineSequence()
                        .map { it.trim() }
                        .firstOrNull { it.startsWith("http") }
                } catch (e: Throwable) {
                    throw IllegalStateException(
                        YtDlpErrorMapper.toUserFriendlyMessage(e.message ?: primaryErrMsg, isSignedIn),
                        e
                    )
                }
                fallbackUrl
                    ?: throw IllegalStateException(
                        YtDlpErrorMapper.toUserFriendlyMessage(primaryErrMsg, isSignedIn)
                    )
            }
        }

    suspend fun downloadAudio(
        task: DownloadTaskEntity,
        tempDir: File,
        onProgress: (percent: Float, etaSeconds: Long, speedText: String, downloadedBytes: Long, totalBytes: Long, isConverting: Boolean) -> Unit
    ): File = withContext(Dispatchers.IO) {
        requireReady()
        if (!tempDir.exists()) tempDir.mkdirs()

        // Remove stale temp files for this task id if retrying
        tempDir.listFiles()?.filter { it.name.startsWith(task.id) }?.forEach { it.delete() }

        val format = AudioFormat.fromString(task.formatName)
        val outputTemplate = File(tempDir, "${task.id}.%(ext)s").absolutePath

        val request = YoutubeDLRequest(task.url).apply {
            attachCookiesIfAvailable()
            addOption("--no-playlist")
            addOption("--no-warnings")
            addOption("--newline")
            addOption("--embed-thumbnail")
            addOption("--add-metadata")
            addOption("-o", outputTemplate)

            when (format) {
                AudioFormat.M4A -> {
                    addOption("-f", task.formatSelector.ifBlank { "bestaudio[ext=m4a]/bestaudio" })
                    addOption("--extract-audio")
                    addOption("--audio-format", "m4a")
                }
                AudioFormat.OPUS -> {
                    addOption("-f", task.formatSelector.ifBlank { "bestaudio[acodec*=opus]/bestaudio" })
                    addOption("--extract-audio")
                    addOption("--audio-format", "opus")
                }
                AudioFormat.MP3 -> {
                    addOption("-f", "bestaudio/best")
                    addOption("--extract-audio")
                    addOption("--audio-format", "mp3")
                    addOption("--audio-quality", "${task.bitrateKbps}K")
                }
            }
        }

        YoutubeDL.getInstance().execute(request, task.id) { progress, etaInSeconds, line ->
            val parsed = line?.let { YtDlpParser.parseProgressLine(it) }
            val effectiveProgress = when {
                parsed != null && parsed.isConverting -> 99f
                progress >= 0f -> progress.coerceIn(0f, 99f)
                parsed != null -> parsed.percent.coerceIn(0f, 99f)
                else -> 0f
            }
            onProgress(
                effectiveProgress,
                etaInSeconds.coerceAtLeast(0L),
                parsed?.speedText.orEmpty(),
                parsed?.downloadedBytes ?: 0L,
                parsed?.totalBytes ?: task.expectedBytes,
                parsed?.isConverting ?: false
            )
        }

        val audioExtensions = setOf("m4a", "mp3", "opus", "ogg", "aac", "webm")
        val outputFile = tempDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("${task.id}.") }
            ?.sortedByDescending { if (it.extension.lowercase() in audioExtensions) 1 else 0 }
            ?.firstOrNull()
            ?: throw IllegalStateException("İndirilen ses dosyası bulunamadı.")

        outputFile
    }

    fun cancelProcess(taskId: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(taskId) }
    }

    suspend fun downloadThumbnailToLocal(url: String?, trackId: String): String? =
        withContext(Dispatchers.IO) {
            if (url.isNullOrBlank()) return@withContext null
            runCatching {
                val coversDir = File(context.filesDir, "covers")
                if (!coversDir.exists()) coversDir.mkdirs()
                val outFile = File(coversDir, "$trackId.jpg")
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 10_000
                }
                connection.inputStream.use { input ->
                    outFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                outFile.toURI().toString()
            }.getOrNull()
        }

    private fun YoutubeDLRequest.attachCookiesIfAvailable() {
        cookieStore.getCookieFileIfValid()?.let { file ->
            addOption("--cookies", file.absolutePath)
        }
    }

    private suspend fun requireReady() {
        if (!ensureInitialized()) {
            throw IllegalStateException(_initError.value ?: "yt-dlp motoru hazır değil.")
        }
    }
}
