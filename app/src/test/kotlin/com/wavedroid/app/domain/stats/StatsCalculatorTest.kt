package com.wavedroid.app.domain.stats

import com.wavedroid.app.data.local.PlayEventEntity
import com.wavedroid.app.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class StatsCalculatorTest {

    @Test
    fun `compute aggregates totals top artists top tracks and 7 day counts`() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 11, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val oneDayMs = 24L * 60L * 60L * 1000L

        val tracks = listOf(
            Track("t1", title = "Song 1", artist = "Tarkan", durationMs = 180_000L, contentUri = "u1", fileSizeBytes = 3_000_000L, isFavorite = true, playCount = 5),
            Track("t2", title = "Song 2", artist = "Mabel Matiz", durationMs = 240_000L, contentUri = "u2", fileSizeBytes = 4_000_000L, isFavorite = false, playCount = 2)
        )
        val events = listOf(
            PlayEventEntity(1L, "t1", "Tarkan", 180_000L, now - 1_000L),
            PlayEventEntity(2L, "t1", "Tarkan", 180_000L, now - 2_000L),
            PlayEventEntity(3L, "t2", "Mabel Matiz", 240_000L, now - oneDayMs)
        )

        val stats = StatsCalculator.compute(tracks, events, nowMs = now)
        assertEquals(3, stats.totalPlays)
        assertEquals(10L, stats.estimatedMinutes) // (180+180+240)s = 600s = 10 min
        assertEquals(2, stats.totalTracks)
        assertEquals(7_000_000L, stats.totalLibraryBytes)
        assertEquals(1, stats.favoriteCount)
        assertEquals("Tarkan", stats.topArtists[0].artist)
        assertEquals(2, stats.topArtists[0].playCount)
        assertEquals("t1", stats.topTracks[0].id)
        assertEquals(7, stats.weeklyActivity.size)
        assertEquals(2, stats.weeklyActivity[6].count) // today
        assertEquals(1, stats.weeklyActivity[5].count) // yesterday
    }
}
