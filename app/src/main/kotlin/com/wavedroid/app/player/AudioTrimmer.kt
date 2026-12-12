package com.wavedroid.app.player

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import com.wavedroid.app.data.local.TrackEntity
import com.wavedroid.app.data.mediastore.MusicStorageManager
import com.wavedroid.app.data.repository.LibraryRepository
import com.wavedroid.app.domain.model.Track
import com.wavedroid.app.util.FormatUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import javax.inject.Inject
import javax.inject.Singleton

class MissingWriteSettingsPermissionException :
    SecurityException("Zil sesi ayarlamak için sistem ayarları değiştirme izni gerekiyor.")

@Singleton
class AudioTrimmer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storageManager: MusicStorageManager,
    private val libraryRepository: LibraryRepository
) {
    suspend fun saveTrimmedClipToLibrary(
        track: Track,
        startMs: Long,
        endMs: Long
    ): Result<Track> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = trimTrackToTempFile(track, startMs, endMs)
            try {
                val ext = trimmed.extension.lowercase().ifBlank { "m4a" }
                val mime = mimeForExtension(ext)
                val newTitle = "${track.title} (Kırpılmış)"
                val fileName = "${FormatUtils.sanitizeFileName("${track.artist} - $newTitle")}.$ext"

                val saved = storageManager.saveAudioToPublicMusic(
                    sourceFile = trimmed,
                    displayName = fileName,
                    mimeType = mime,
                    title = newTitle,
                    artist = track.artist,
                    album = track.album
                )

                val newId = storageManager.newTrackId()
                val entity = TrackEntity(
                    id = newId,
                    sourceId = null,
                    title = newTitle,
                    artist = track.artist,
                    album = track.album,
                    durationMs = saved.durationMs.takeIf { it > 0L } ?: (endMs - startMs),
                    contentUri = saved.contentUri,
                    filePath = saved.filePath,
                    formatLabel = ext.uppercase(),
                    bitrateKbps = track.bitrateKbps,
                    fileSizeBytes = saved.fileSizeBytes,
                    thumbnailUri = track.thumbnailUri,
                    addedAt = System.currentTimeMillis()
                )
                libraryRepository.upsertTrack(entity)
                entity.toDomain()
            } finally {
                trimmed.delete()
            }
        }
    }

    suspend fun setAsRingtone(
        track: Track,
        startMs: Long,
        endMs: Long
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!Settings.System.canWrite(context)) {
                throw MissingWriteSettingsPermissionException()
            }
            val trimmed = trimTrackToTempFile(track, startMs, endMs)
            try {
                val ext = trimmed.extension.lowercase().ifBlank { "m4a" }
                val mime = mimeForExtension(ext)
                val fileName = "${FormatUtils.sanitizeFileName("${track.title}_ringtone")}.$ext"
                val ringtoneUri = storageManager.saveRingtoneToPublic(
                    sourceFile = trimmed,
                    displayName = fileName,
                    mimeType = mime,
                    title = "${track.title} (Zil Sesi)",
                    artist = track.artist
                )
                RingtoneManager.setActualDefaultRingtoneUri(
                    context,
                    RingtoneManager.TYPE_RINGTONE,
                    ringtoneUri
                )
                "Zil sesi olarak ayarlandı: ${track.title}"
            } finally {
                trimmed.delete()
            }
        }
    }

    private fun trimTrackToTempFile(track: Track, startMs: Long, endMs: Long): File {
        require(endMs > startMs + 1000L) { "Kırpma süresi en az 1 saniye olmalıdır." }
        val tmpDir = File(context.cacheDir, "trim_tmp").apply { mkdirs() }
        val ext = track.formatLabel.lowercase().takeIf { it in setOf("m4a", "mp3", "opus", "ogg", "aac") }
            ?: "m4a"
        val sourceFile = File(tmpDir, "src_${System.currentTimeMillis()}.$ext")
        val outFile = File(tmpDir, "out_${System.currentTimeMillis()}.$ext")

        context.contentResolver.openInputStream(Uri.parse(track.contentUri))?.use { input ->
            sourceFile.outputStream().use { output -> input.copyTo(output, bufferSize = 32 * 1024) }
        } ?: throw IllegalStateException("Kaynak ses dosyası okunamadı.")

        try {
            if (ext == "mp3") {
                trimMp3ByByteRange(sourceFile, outFile, track.durationMs, startMs, endMs)
                return outFile
            }
            val muxSuccess = runCatching {
                trimWithMediaMuxer(sourceFile, outFile, startMs, endMs, ext)
            }.getOrDefault(false)

            if (muxSuccess && outFile.exists() && outFile.length() > 0L) {
                return outFile
            }
            // Fallback copy/byte-slice if muxer container rejects codec
            trimMp3ByByteRange(sourceFile, outFile, track.durationMs, startMs, endMs)
            return outFile
        } finally {
            sourceFile.delete()
        }
    }

    private fun trimWithMediaMuxer(
        sourceFile: File,
        outFile: File,
        startMs: Long,
        endMs: Long,
        ext: String
    ): Boolean {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            extractor.setDataSource(sourceFile.absolutePath)
            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || trackFormat == null) return false

            val outputFormat = when (ext) {
                "ogg", "opus" -> MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG
                else -> MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            }

            extractor.selectTrack(audioTrackIndex)
            val startUs = startMs * 1000L
            val endUs = endMs * 1000L
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            muxer = MediaMuxer(outFile.absolutePath, outputFormat)
            val dstTrack = muxer.addTrack(trackFormat)
            muxer.start()

            val maxInputSize = runCatching {
                trackFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            }.getOrDefault(256 * 1024).coerceAtLeast(64 * 1024)

            val buffer = ByteBuffer.allocate(maxInputSize)
            val bufferInfo = MediaCodec.BufferInfo()
            var basePtsUs = -1L

            while (true) {
                bufferInfo.offset = 0
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > endUs) break

                if (sampleTimeUs >= startUs) {
                    if (basePtsUs < 0L) basePtsUs = sampleTimeUs
                    bufferInfo.size = sampleSize
                    bufferInfo.presentationTimeUs = (sampleTimeUs - basePtsUs).coerceAtLeast(0L)
                    bufferInfo.flags = extractor.sampleFlags
                    muxer.writeSampleData(dstTrack, buffer, bufferInfo)
                }
                if (!extractor.advance()) break
            }
            true
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun trimMp3ByByteRange(
        sourceFile: File,
        outFile: File,
        durationMs: Long,
        startMs: Long,
        endMs: Long
    ) {
        val totalLen = sourceFile.length()
        if (durationMs <= 0L || totalLen <= 0L) {
            sourceFile.copyTo(outFile, overwrite = true)
            return
        }
        val startRatio = (startMs.toDouble() / durationMs.toDouble()).coerceIn(0.0, 0.95)
        val endRatio = (endMs.toDouble() / durationMs.toDouble()).coerceIn(startRatio + 0.02, 1.0)
        val startByte = (totalLen * startRatio).toLong()
        val endByte = (totalLen * endRatio).toLong().coerceAtLeast(startByte + 1024L).coerceAtMost(totalLen)

        sourceFile.inputStream().use { input ->
            input.skip(startByte)
            var remaining = endByte - startByte
            val buf = ByteArray(16 * 1024)
            outFile.outputStream().use { out ->
                while (remaining > 0L) {
                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                    val read = input.read(buf, 0, toRead)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                    remaining -= read
                }
            }
        }
    }

    private fun mimeForExtension(ext: String): String = when (ext) {
        "mp3" -> "audio/mpeg"
        "opus", "ogg" -> "audio/ogg"
        else -> "audio/mp4"
    }
}
