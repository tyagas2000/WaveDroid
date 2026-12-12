package com.wavedroid.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {

    @Query("SELECT * FROM tracks ORDER BY addedAt DESC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isFavorite = 1 ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE lastPlayedAt IS NOT NULL ORDER BY lastPlayedAt DESC LIMIT 20")
    fun observeRecentlyPlayed(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE playCount > 0 ORDER BY playCount DESC, lastPlayedAt DESC LIMIT 20")
    fun observeMostPlayed(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY addedAt DESC LIMIT 20")
    fun observeRecentlyAdded(): Flow<List<TrackEntity>>

    @Query(
        """
        SELECT * FROM tracks
        WHERE title LIKE '%' || :query || '%'
           OR artist LIKE '%' || :query || '%'
           OR album LIKE '%' || :query || '%'
        ORDER BY addedAt DESC
        """
    )
    fun searchTracks(query: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<TrackEntity?>

    @Query("SELECT * FROM tracks WHERE sourceId = :sourceId LIMIT 1")
    suspend fun getBySourceId(sourceId: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE contentUri = :contentUri LIMIT 1")
    suspend fun getByContentUri(contentUri: String): TrackEntity?

    @Query("SELECT * FROM tracks")
    suspend fun getAllOnce(): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(track: TrackEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(tracks: List<TrackEntity>)

    @Query("UPDATE tracks SET isFavorite = :isFavorite WHERE id = :trackId")
    suspend fun updateFavorite(trackId: String, isFavorite: Boolean)

    @Query("UPDATE tracks SET playCount = playCount + 1, lastPlayedAt = :timestamp WHERE id = :trackId")
    suspend fun recordPlay(trackId: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE tracks SET lyrics = :lyrics WHERE id = :trackId")
    suspend fun updateLyrics(trackId: String, lyrics: String?)

    @Query("UPDATE tracks SET title = :title, artist = :artist, album = :album WHERE id = :trackId")
    suspend fun updateMetadata(trackId: String, title: String, artist: String, album: String)

    @Query("UPDATE tracks SET thumbnailUri = :thumbnailUri WHERE id = :trackId")
    suspend fun updateThumbnail(trackId: String, thumbnailUri: String?)

    @Query("DELETE FROM tracks WHERE id = :trackId")
    suspend fun deleteById(trackId: String)
}

data class PlaylistSummaryRow(
    val id: String,
    val name: String,
    val description: String,
    val coverUri: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val trackCount: Int
)

@Dao
interface PlaylistDao {

    @Query(
        """
        SELECT p.*, COUNT(pt.trackId) AS trackCount
        FROM playlists p
        LEFT JOIN playlist_track_cross_ref pt ON p.id = pt.playlistId
        GROUP BY p.id
        ORDER BY p.updatedAt DESC
        """
    )
    fun observePlaylistSummaries(): Flow<List<PlaylistSummaryRow>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    fun observePlaylist(playlistId: String): Flow<PlaylistEntity?>

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getPlaylistOnce(playlistId: String): PlaylistEntity?

    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    suspend fun getAllPlaylistsOnce(): List<PlaylistEntity>

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN playlist_track_cross_ref pt ON t.id = pt.trackId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """
    )
    fun observeTracksForPlaylist(playlistId: String): Flow<List<TrackEntity>>

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN playlist_track_cross_ref pt ON t.id = pt.trackId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """
    )
    suspend fun getTracksForPlaylistOnce(playlistId: String): List<TrackEntity>

    @Query(
        """
        SELECT t.thumbnailUri FROM tracks t
        INNER JOIN playlist_track_cross_ref pt ON t.id = pt.trackId
        WHERE pt.playlistId = :playlistId AND t.thumbnailUri IS NOT NULL
        ORDER BY pt.position ASC
        LIMIT 4
        """
    )
    suspend fun getPreviewThumbnails(playlistId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Query("UPDATE playlists SET name = :name, description = :description, updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun renamePlaylist(
        playlistId: String,
        name: String,
        description: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE playlists SET updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun touchPlaylist(playlistId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE playlists SET coverUri = :coverUri, updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun updateCover(
        playlistId: String,
        coverUri: String?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_track_cross_ref WHERE playlistId = :playlistId")
    suspend fun getMaxPosition(playlistId: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRef(crossRef: PlaylistTrackCrossRef)

    @Transaction
    suspend fun addTrackToPlaylist(playlistId: String, trackId: String) {
        val nextPos = getMaxPosition(playlistId) + 1
        insertCrossRef(PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId, position = nextPos))
        touchPlaylist(playlistId)
    }

    @Query("DELETE FROM playlist_track_cross_ref WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String)

    @Query("UPDATE playlist_track_cross_ref SET position = :position WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun updateTrackPosition(playlistId: String, trackId: String, position: Int)

    @Transaction
    suspend fun reorderTracks(playlistId: String, orderedTrackIds: List<String>) {
        orderedTrackIds.forEachIndexed { index, trackId ->
            updateTrackPosition(playlistId, trackId, index)
        }
        touchPlaylist(playlistId)
    }
}

@Dao
interface DownloadTaskDao {

    @Query("SELECT * FROM download_tasks ORDER BY createdAt DESC")
    fun observeAllTasks(): Flow<List<DownloadTaskEntity>>

    @Query(
        """
        SELECT COUNT(*) FROM download_tasks
        WHERE statusName IN ('QUEUED', 'DOWNLOADING', 'CONVERTING', 'SAVING')
        """
    )
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT * FROM download_tasks WHERE statusName = 'QUEUED' ORDER BY createdAt ASC LIMIT 1")
    suspend fun getNextQueuedTask(): DownloadTaskEntity?

    @Query("SELECT * FROM download_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getById(taskId: String): DownloadTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: DownloadTaskEntity)

    @Update
    suspend fun update(task: DownloadTaskEntity)

    @Query(
        """
        UPDATE download_tasks
        SET statusName = :statusName,
            progress = :progress,
            downloadedBytes = :downloadedBytes,
            expectedBytes = CASE WHEN :expectedBytes > 0 THEN :expectedBytes ELSE expectedBytes END,
            speedText = :speedText,
            etaSeconds = :etaSeconds
        WHERE id = :taskId
        """
    )
    suspend fun updateProgress(
        taskId: String,
        statusName: String,
        progress: Float,
        downloadedBytes: Long,
        expectedBytes: Long,
        speedText: String,
        etaSeconds: Long
    )

    @Query("UPDATE download_tasks SET statusName = :statusName, errorMessage = :errorMessage WHERE id = :taskId")
    suspend fun updateStatus(taskId: String, statusName: String, errorMessage: String? = null)

    @Query(
        """
        UPDATE download_tasks
        SET statusName = 'COMPLETED', progress = 1.0, savedTrackId = :savedTrackId, errorMessage = NULL
        WHERE id = :taskId
        """
    )
    suspend fun markCompleted(taskId: String, savedTrackId: String)

    @Query(
        """
        UPDATE download_tasks
        SET statusName = 'QUEUED', progress = 0.0, speedText = ''
        WHERE statusName IN ('DOWNLOADING', 'CONVERTING', 'SAVING')
        """
    )
    suspend fun resetStaleRunningTasks()

    @Query("DELETE FROM download_tasks WHERE statusName IN ('COMPLETED', 'CANCELLED')")
    suspend fun clearFinished()

    @Query("DELETE FROM download_tasks WHERE id = :taskId")
    suspend fun deleteById(taskId: String)
}

@Dao
interface SearchHistoryDao {

    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 12")
    fun observeRecentSearches(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE `query` = :query")
    suspend fun delete(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface PlayEventDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: PlayEventEntity)

    @Query("SELECT * FROM play_events ORDER BY timestamp DESC")
    fun observeAllEvents(): Flow<List<PlayEventEntity>>

    @Query("SELECT * FROM play_events WHERE timestamp >= :sinceMs ORDER BY timestamp DESC")
    fun observeEventsSince(sinceMs: Long): Flow<List<PlayEventEntity>>

    @Query("DELETE FROM play_events")
    suspend fun clearAll()
}
