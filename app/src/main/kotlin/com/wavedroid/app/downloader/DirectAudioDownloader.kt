package com.wavedroid.app.downloader

import android.content.Context
import com.wavedroid.app.data.local.DownloadTaskEntity
import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.player.YouTubeStreamHeaders
import com.wavedroid.app.util.FormatUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong

/**
 * Pure-JVM / OkHttp audio downloader powered by NewPipe Extractor.
 * Streams direct M4A / Opus (WebM) audio chunks with Range headers to avoid CDN throttling,
 * without bundling Python, yt-dlp, or FFmpeg binaries.
 */
@Singleton
class DirectAudioDownloader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val newPipeEngine: NewPipeYouTubeEngine,
    private val cookieStore: YouTubeCookieStore
) {
    private val activeCalls = ConcurrentHashMap<String, Call>()
    private val cancelledTaskIds = ConcurrentHashMap.newKeySet<String>()

    fun cancelDownload(taskId: String) {
        cancelledTaskIds.add(taskId)
        activeCalls.remove(taskId)?.cancel()
    }

    suspend fun downloadAudio(
        task: DownloadTaskEntity,
        tempDir: File,
        onProgress: (
            percent: Float,
            etaSeconds: Long,
            speedText: String,
            downloadedBytes: Long,
            totalBytes: Long,
            isConverting: Boolean
        ) -> Unit
    ): File = withContext(Dispatchers.IO) {
        cancelledTaskIds.remove(task.id)
        if (!tempDir.exists()) tempDir.mkdirs()
        tempDir.listFiles()?.filter { it.name.startsWith("${task.id}.") }?.forEach { it.delete() }

        val preferredFormat = AudioFormat.fromString(task.formatName)
        val resolved = newPipeEngine.resolveDownloadStream(task.url, preferredFormat)
            .getOrElse { err ->
                throw IllegalStateException(
                    YtDlpErrorMapper.toUserFriendlyMessage(err.message, cookieStore.isSignedIn.value),
                    err
                )
            }

        val outFile = File(tempDir, "${task.id}.${resolved.extension}")
        var totalBytes = resolved.contentLengthBytes.takeIf { it > 0L }
            ?: task.expectedBytes.takeIf { it > 0L }
            ?: 0L
        var downloadedBytes = 0L
        val startedAtMs = System.currentTimeMillis()
        var lastReportMs = 0L

        try {
            var safetyChunks = 0
            while (safetyChunks < MAX_CHUNKS) {
                safetyChunks += 1
                if (cancelledTaskIds.contains(task.id)) {
                    throw CancellationException("Kullanıcı tarafından iptal edildi")
                }

                val headers = YouTubeStreamHeaders.buildRequestHeaders(
                    url = resolved.url,
                    position = downloadedBytes,
                    length = YouTubeStreamHeaders.LENGTH_UNSET,
                    existingHeaders = mapOf("Range" to "bytes=$downloadedBytes-")
                )

                val requestBuilder = Request.Builder().url(resolved.url)
                headers.forEach { (key, value) ->
                    requestBuilder.header(key, value)
                }

                val call = okHttpClient.newCall(requestBuilder.build())
                activeCalls[task.id] = call

                var chunkBytesRead = 0L
                var responseCode = 0
                call.execute().use { response ->
                    responseCode = response.code
                    if (!response.isSuccessful && responseCode != 206) {
                        throw IOException("HTTP $responseCode indirilirken hata oluştu")
                    }

                    val body = response.body ?: throw IOException("Boş ses akışı yanıtı")
                    val contentRangeTotal = parseContentRangeTotal(response.header("Content-Range"))
                    if (contentRangeTotal != null && contentRangeTotal > 0L) {
                        totalBytes = contentRangeTotal
                    } else if (totalBytes <= 0L) {
                        val contentLength = body.contentLength()
                        if (contentLength > 0L) {
                            totalBytes = downloadedBytes + contentLength
                        }
                    }

                    val append = responseCode == 206 && downloadedBytes > 0L
                    if (!append && downloadedBytes > 0L) {
                        // Server ignored Range and returned the full body from offset 0
                        downloadedBytes = 0L
                    }

                    FileOutputStream(outFile, append).use { output ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(32 * 1024)
                            while (true) {
                                if (cancelledTaskIds.contains(task.id)) {
                                    throw CancellationException("Kullanıcı tarafından iptal edildi")
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                if (read > 0) {
                                    output.write(buffer, 0, read)
                                    chunkBytesRead += read
                                    downloadedBytes += read

                                    val now = System.currentTimeMillis()
                                    if (now - lastReportMs >= 250L) {
                                        lastReportMs = now
                                        reportProgress(
                                            downloadedBytes = downloadedBytes,
                                            totalBytes = totalBytes,
                                            elapsedMs = (now - startedAtMs).coerceAtLeast(1L),
                                            onProgress = onProgress
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (totalBytes > 0L && downloadedBytes >= totalBytes) {
                    break
                }
                if (responseCode == 200) {
                    break
                }
                if (chunkBytesRead <= 0L) {
                    break
                }
            }
        } catch (t: Throwable) {
            outFile.delete()
            if (t is CancellationException) throw t
            throw IllegalStateException(
                YtDlpErrorMapper.toUserFriendlyMessage(t.message, cookieStore.isSignedIn.value),
                t
            )
        } finally {
            activeCalls.remove(task.id)
        }

        if (!outFile.exists() || outFile.length() <= 0L) {
            outFile.delete()
            throw IllegalStateException("İndirilen ses dosyası boş veya oluşturulamadı.")
        }

        val finalTotal = maxOf(totalBytes, outFile.length())
        reportProgress(
            downloadedBytes = outFile.length(),
            totalBytes = finalTotal,
            elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L),
            onProgress = onProgress
        )

        outFile
    }

    suspend fun downloadThumbnailToLocal(url: String?, trackId: String): String? =
        withContext(Dispatchers.IO) {
            if (url.isNullOrBlank()) return@withContext null
            runCatching {
                val coversDir = File(context.filesDir, "covers")
                if (!coversDir.exists()) coversDir.mkdirs()
                val outFile = File(coversDir, "$trackId.jpg")
                val request = Request.Builder().url(url).build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body ?: return@withContext null
                    body.byteStream().use { input ->
                        outFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                }
                outFile.takeIf { it.exists() && it.length() > 0L }?.toURI()?.toString()
            }.getOrNull()
        }

    private fun reportProgress(
        downloadedBytes: Long,
        totalBytes: Long,
        elapsedMs: Long,
        onProgress: (
            percent: Float,
            etaSeconds: Long,
            speedText: String,
            downloadedBytes: Long,
            totalBytes: Long,
            isConverting: Boolean
        ) -> Unit
    ) {
        val bytesPerSecond = ((downloadedBytes * 1000.0) / elapsedMs).roundToLong().coerceAtLeast(0L)
        val speedText = formatSpeedText(bytesPerSecond)
        val percent = if (totalBytes > 0L) {
            ((downloadedBytes.toFloat() / totalBytes.toFloat()) * 99f).coerceIn(0f, 99f)
        } else {
            0f
        }
        val etaSeconds = if (totalBytes > downloadedBytes && bytesPerSecond > 0L) {
            (totalBytes - downloadedBytes) / bytesPerSecond
        } else {
            0L
        }
        onProgress(percent, etaSeconds, speedText, downloadedBytes, totalBytes, false)
    }

    companion object {
        private const val MAX_CHUNKS = 256
        private val contentRangeRegex = Regex("""bytes\s+\d+-\d+/(\d+)""", RegexOption.IGNORE_CASE)

        fun parseContentRangeTotal(header: String?): Long? {
            if (header.isNullOrBlank()) return null
            val match = contentRangeRegex.find(header.trim()) ?: return null
            return match.groupValues.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
        }

        fun formatSpeedText(bytesPerSecond: Long): String {
            if (bytesPerSecond <= 0L) return ""
            return "${FormatUtils.formatFileSize(bytesPerSecond)}/s"
        }
    }
}
