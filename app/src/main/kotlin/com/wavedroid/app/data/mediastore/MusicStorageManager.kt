package com.wavedroid.app.data.mediastore

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.wavedroid.app.data.local.TrackEntity
import com.wavedroid.app.domain.model.PlaylistWithTracks
import com.wavedroid.app.domain.model.Track
import com.wavedroid.app.util.FormatUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class AudioFolderInfo(
    val folderName: String,
    val trackCount: Int
)

data class SavedMediaFile(
    val contentUri: String,
    val filePath: String,
    val fileSizeBytes: Long,
    val durationMs: Long
)

@Serializable
data class WaveDroidBackup(
    val exportedAt: Long,
    val playlists: List<BackupPlaylist>
)

@Serializable
data class BackupPlaylist(
    val name: String,
    val description: String,
    val trackTitles: List<String>,
    val trackSourceIds: List<String>
)

@Singleton
class MusicStorageManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json
) {
    companion object {
        const val APP_FOLDER = "WaveDroid"
    }

    suspend fun saveAudioToPublicMusic(
        sourceFile: File,
        displayName: String,
        mimeType: String,
        title: String,
        artist: String,
        album: String = APP_FOLDER
    ): SavedMediaFile = withContext(Dispatchers.IO) {
        val safeName = FormatUtils.sanitizeFileName(displayName)
        val durationMs = extractDurationMs(sourceFile)
        val sizeBytes = sourceFile.length()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, safeName)
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                put(MediaStore.Audio.Media.TITLE, title)
                put(MediaStore.Audio.Media.ARTIST, artist)
                put(MediaStore.Audio.Media.ALBUM, album)
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
                put(MediaStore.Audio.Media.DURATION, durationMs)
                put(
                    MediaStore.Audio.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MUSIC}/$APP_FOLDER"
                )
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }

            val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("MediaStore müzik kaydı oluşturulamadı.")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out, bufferSize = 32 * 1024)
                    }
                } ?: throw IllegalStateException("Dosya akışı açılamadı.")

                val publishValues = ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }
                resolver.update(uri, publishValues, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }

            SavedMediaFile(
                contentUri = uri.toString(),
                filePath = "${Environment.DIRECTORY_MUSIC}/$APP_FOLDER/$safeName",
                fileSizeBytes = sizeBytes,
                durationMs = durationMs
            )
        } else {
            @Suppress("DEPRECATION")
            val musicDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                APP_FOLDER
            )
            if (!musicDir.exists()) musicDir.mkdirs()

            var destFile = File(musicDir, safeName)
            if (destFile.exists()) {
                val base = safeName.substringBeforeLast(".")
                val ext = safeName.substringAfterLast(".", "")
                destFile = File(musicDir, "${base}_${System.currentTimeMillis()}.$ext")
            }

            sourceFile.copyTo(destFile, overwrite = true)
            MediaScannerConnection.scanFile(
                context,
                arrayOf(destFile.absolutePath),
                arrayOf(mimeType),
                null
            )

            SavedMediaFile(
                contentUri = Uri.fromFile(destFile).toString(),
                filePath = destFile.absolutePath,
                fileSizeBytes = destFile.length(),
                durationMs = durationMs
            )
        }
    }

    suspend fun listDeviceAudioFolders(): List<AudioFolderInfo> = withContext(Dispatchers.IO) {
        val counts = linkedMapOf<String, Int>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        @Suppress("DEPRECATION")
        val pathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.RELATIVE_PATH
        } else {
            MediaStore.Audio.Media.DATA
        }
        val projection = arrayOf(pathColumn)
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 5000"

        context.contentResolver.query(collection, projection, selection, null, null)?.use { cursor ->
            val pathCol = cursor.getColumnIndex(pathColumn)
            while (cursor.moveToNext()) {
                val rawPath = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else ""
                val folder = extractFolderName(rawPath)
                if (folder.isNotBlank()) {
                    counts[folder] = (counts[folder] ?: 0) + 1
                }
            }
        }
        counts.entries
            .map { AudioFolderInfo(folderName = it.key, trackCount = it.value) }
            .sortedByDescending { it.trackCount }
    }

    suspend fun scanDeviceAudioFiles(
        excludedFolders: Set<String> = emptySet()
    ): List<TrackEntity> = withContext(Dispatchers.IO) {
        val result = mutableListOf<TrackEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        @Suppress("DEPRECATION")
        val pathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.RELATIVE_PATH
        } else {
            MediaStore.Audio.Media.DATA
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            pathColumn
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 5000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val pathCol = cursor.getColumnIndex(pathColumn)

            while (cursor.moveToNext()) {
                val rawPath = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else ""
                val folder = extractFolderName(rawPath)
                if (folder in excludedFolders) continue

                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                val title = cursor.getString(titleCol).orEmpty().ifBlank {
                    cursor.getString(nameCol).orEmpty().substringBeforeLast(".")
                }
                val artist = cursor.getString(artistCol).orEmpty()
                    .let { if (it == "<unknown>" || it.isBlank()) "Bilinmeyen Sanatçı" else it }
                val album = cursor.getString(albumCol).orEmpty().ifBlank { "Cihaz Müzikleri" }
                val albumId = cursor.getLong(albumIdCol)
                val durationMs = cursor.getLong(durationCol)
                val sizeBytes = cursor.getLong(sizeCol)
                val mime = cursor.getString(mimeCol).orEmpty()
                val displayName = cursor.getString(nameCol).orEmpty()
                val extLabel = displayName.substringAfterLast(".", "").uppercase()
                    .ifBlank { mime.substringAfter("/", "AUDIO").uppercase() }

                val albumArtUri = ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"),
                    albumId
                ).toString()

                result.add(
                    TrackEntity(
                        id = "local_$id",
                        sourceId = null,
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = durationMs,
                        contentUri = uri.toString(),
                        filePath = displayName,
                        formatLabel = extLabel,
                        bitrateKbps = 0,
                        fileSizeBytes = sizeBytes,
                        thumbnailUri = albumArtUri,
                        addedAt = System.currentTimeMillis()
                    )
                )
            }
        }
        result
    }

    suspend fun saveCustomCoverImage(sourceUri: Uri, targetId: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val coversDir = File(context.filesDir, "covers")
                if (!coversDir.exists()) coversDir.mkdirs()
                val destFile = File(coversDir, "custom_${targetId}_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                } ?: return@runCatching null
                destFile.toURI().toString()
            }.getOrNull()
        }

    suspend fun saveRingtoneToPublic(
        sourceFile: File,
        displayName: String,
        mimeType: String,
        title: String,
        artist: String
    ): Uri = withContext(Dispatchers.IO) {
        val safeName = FormatUtils.sanitizeFileName(displayName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, safeName)
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                put(MediaStore.Audio.Media.TITLE, title)
                put(MediaStore.Audio.Media.ARTIST, artist)
                put(MediaStore.Audio.Media.IS_RINGTONE, 1)
                put(MediaStore.Audio.Media.IS_MUSIC, 0)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_RINGTONES}/$APP_FOLDER")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Zil sesi kaydı oluşturulamadı.")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: throw IllegalStateException("Zil sesi akışı açılamadı.")
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) },
                    null,
                    null
                )
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            uri
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_RINGTONES),
                APP_FOLDER
            )
            if (!dir.exists()) dir.mkdirs()
            val dest = File(dir, safeName)
            sourceFile.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf(mimeType), null)
            Uri.fromFile(dest)
        }
    }

    private fun extractFolderName(rawPath: String): String {
        val cleaned = rawPath.trim().trimEnd('/')
        if (cleaned.isBlank()) return "Diğer"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cleaned
        } else {
            File(cleaned).parentFile?.name?.ifBlank { "Diğer" } ?: "Diğer"
        }
    }

    suspend fun deleteMediaFile(contentUri: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(contentUri)
            when (uri.scheme) {
                "content" -> context.contentResolver.delete(uri, null, null) > 0
                "file" -> uri.path?.let { File(it).delete() } ?: false
                else -> false
            }
        }.getOrDefault(false)
    }

    suspend fun exportPlaylistToM3u(playlistWithTracks: PlaylistWithTracks): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = FormatUtils.sanitizeFileName(playlistWithTracks.playlist.name)
                val fileName = "$safeName.m3u"
                val content = buildString {
                    appendLine("#EXTM3U")
                    playlistWithTracks.tracks.forEach { track ->
                        val sec = (track.durationMs / 1000L).coerceAtLeast(0L)
                        appendLine("#EXTINF:$sec,${track.artist} - ${track.title}")
                        appendLine(track.filePath.ifBlank { track.contentUri })
                    }
                }
                writeTextExport(fileName, "audio/x-mpegurl", content)
            }
        }

    suspend fun exportBackupJson(playlists: List<PlaylistWithTracks>): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val backup = WaveDroidBackup(
                    exportedAt = System.currentTimeMillis(),
                    playlists = playlists.map { item ->
                        BackupPlaylist(
                            name = item.playlist.name,
                            description = item.playlist.description,
                            trackTitles = item.tracks.map { it.title },
                            trackSourceIds = item.tracks.mapNotNull { it.sourceId }
                        )
                    }
                )
                val jsonText = json.encodeToString(backup)
                writeTextExport("wavedroid_backup_${System.currentTimeMillis()}.json", "application/json", jsonText)
            }
        }

    private fun writeTextExport(fileName: String, mimeType: String, content: String): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(
                    MediaStore.Downloads.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DOWNLOADS}/$APP_FOLDER"
                )
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Dışa aktarma dosyası oluşturulamadı.")
            resolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) },
                null,
                null
            )
            return "Download/$APP_FOLDER/$fileName"
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                APP_FOLDER
            )
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, fileName)
            outFile.writeText(content, Charsets.UTF_8)
            return outFile.absolutePath
        }
    }

    private fun extractDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun newTrackId(): String = UUID.randomUUID().toString()
}
