package com.wavedroid.app.domain.stats

import com.wavedroid.app.data.local.PlayEventEntity
import com.wavedroid.app.domain.model.Track
import java.util.Calendar
import java.util.Locale

data class DailyPlayCount(
    val dayLabel: String,
    val count: Int
)

data class ArtistStat(
    val artist: String,
    val playCount: Int
)

data class ListeningStats(
    val totalPlays: Int,
    val estimatedMinutes: Long,
    val totalTracks: Int,
    val totalLibraryBytes: Long,
    val favoriteCount: Int,
    val topArtists: List<ArtistStat>,
    val topTracks: List<Track>,
    val weeklyActivity: List<DailyPlayCount>
)

/**
 * Pure Kotlin aggregator computing WaveDroid Wrapped listening statistics.
 */
object StatsCalculator {

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun compute(
        tracks: List<Track>,
        events: List<PlayEventEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): ListeningStats {
        val totalPlays = if (events.isNotEmpty()) {
            events.size
        } else {
            tracks.sumOf { it.playCount.coerceAtLeast(0) }
        }

        val totalMs = if (events.isNotEmpty()) {
            events.sumOf { it.durationMs.coerceAtLeast(0L) }
        } else {
            tracks.sumOf { it.durationMs.coerceAtLeast(0L) * it.playCount.coerceAtLeast(0) }
        }

        val artistCounts = linkedMapOf<String, Pair<String, Int>>()
        if (events.isNotEmpty()) {
            events.forEach { ev ->
                val raw = ev.artist.trim()
                if (raw.isNotBlank() && !raw.equals("Bilinmeyen Sanatçı", ignoreCase = true)) {
                    val key = raw.lowercase()
                    val existing = artistCounts[key]
                    artistCounts[key] = if (existing == null) raw to 1 else existing.first to (existing.second + 1)
                }
            }
        } else {
            tracks.filter { it.playCount > 0 }.forEach { track ->
                val raw = track.artist.trim()
                if (raw.isNotBlank() && !raw.equals("Bilinmeyen Sanatçı", ignoreCase = true)) {
                    val key = raw.lowercase()
                    val existing = artistCounts[key]
                    artistCounts[key] = if (existing == null) {
                        raw to track.playCount
                    } else {
                        existing.first to (existing.second + track.playCount)
                    }
                }
            }
        }

        val topArtists = artistCounts.values
            .sortedByDescending { it.second }
            .take(5)
            .map { ArtistStat(artist = it.first, playCount = it.second) }

        val topTracks = tracks
            .filter { it.playCount > 0 }
            .sortedByDescending { it.playCount }
            .take(5)

        val weeklyActivity = buildWeeklyActivity(events, nowMs)

        return ListeningStats(
            totalPlays = totalPlays,
            estimatedMinutes = totalMs / 60_000L,
            totalTracks = tracks.size,
            totalLibraryBytes = tracks.sumOf { it.fileSizeBytes.coerceAtLeast(0L) },
            favoriteCount = tracks.count { it.isFavorite },
            topArtists = topArtists,
            topTracks = topTracks,
            weeklyActivity = weeklyActivity
        )
    }

    private fun buildWeeklyActivity(
        events: List<PlayEventEntity>,
        nowMs: Long
    ): List<DailyPlayCount> {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStartMs = cal.timeInMillis
        val trLocale = Locale("tr", "TR")

        return (6 downTo 0).map { daysAgo ->
            val dayStart = todayStartMs - (daysAgo * DAY_MS)
            val dayEnd = dayStart + DAY_MS
            val dayCal = Calendar.getInstance().apply { timeInMillis = dayStart }
            val label = when (daysAgo) {
                0 -> "Bugün"
                else -> dayCal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, trLocale)
                    .orEmpty()
                    .take(3)
            }
            val count = events.count { it.timestamp in dayStart until dayEnd }
            DailyPlayCount(dayLabel = label, count = count)
        }
    }
}
