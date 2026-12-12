package com.wavedroid.app.domain.recommendation

import com.wavedroid.app.domain.model.AppLanguage
import com.wavedroid.app.domain.model.RemoteSearchResult
import com.wavedroid.app.domain.model.Track
import com.wavedroid.app.ui.i18n.AppLocalization
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationEngineTest {

    private val now = 1_700_000_000_000L

    private fun sampleTrack(
        id: String,
        artist: String,
        playCount: Int = 0,
        isFavorite: Boolean = false,
        lastPlayedAt: Long? = null
    ) = Track(
        id = id,
        title = "Track $id",
        artist = artist,
        contentUri = "content://media/$id",
        playCount = playCount,
        isFavorite = isFavorite,
        lastPlayedAt = lastPlayedAt
    )

    @Test
    fun `greetingForHour maps phone hours to Turkish greetings`() {
        assertEquals("Günaydın", RecommendationEngine.greetingForHour(8).title)
        assertEquals("İyi günler", RecommendationEngine.greetingForHour(14).title)
        assertEquals("İyi akşamlar", RecommendationEngine.greetingForHour(19).title)
        assertEquals("İyi geceler", RecommendationEngine.greetingForHour(23).title)
        assertEquals("İyi geceler", RecommendationEngine.greetingForHour(2).title)
    }

    @Test
    fun `computeTopArtists scores play count favorite and recency while skipping unknown`() {
        val tracks = listOf(
            sampleTrack("1", "Bilinmeyen Sanatçı", playCount = 50, isFavorite = true),
            sampleTrack("2", "Mabel Matiz", playCount = 2, isFavorite = false),
            sampleTrack("3", "Tarkan", playCount = 5, isFavorite = true, lastPlayedAt = now - 10_000L),
            sampleTrack("4", "tarkan", playCount = 1, isFavorite = false)
        )

        val top = RecommendationEngine.computeTopArtists(tracks, limit = 3, nowMs = now)
        assertEquals(2, top.size)
        assertEquals("Tarkan", top[0].artist)
        assertEquals("Mabel Matiz", top[1].artist)
        assertTrue(top[0].score > top[1].score)
    }

    @Test
    fun `buildDiscoveryQuery uses top artist for FOR_YOU and rotates with refreshSeed`() {
        val emptySeed0 = RecommendationEngine.buildDiscoveryQuery(DiscoveryCategory.FOR_YOU, emptyList(), refreshSeed = 0, nowMs = now)
        val emptySeed1 = RecommendationEngine.buildDiscoveryQuery(DiscoveryCategory.FOR_YOU, emptyList(), refreshSeed = 1, nowMs = now)
        assertEquals("Sana Özel Keşfet", emptySeed0.first)
        assertNotEquals(emptySeed0.second, emptySeed1.second)

        val tracks = listOf(sampleTrack("1", "Sezen Aksu", playCount = 4, isFavorite = true))
        val personalized = RecommendationEngine.buildDiscoveryQuery(DiscoveryCategory.FOR_YOU, tracks, refreshSeed = 0, nowMs = now)
        assertTrue(personalized.first.contains("Sezen Aksu"))
        assertTrue(personalized.second.contains("Sezen Aksu"))

        val rock0 = RecommendationEngine.buildDiscoveryQuery(DiscoveryCategory.ROCK, tracks, refreshSeed = 0, nowMs = now)
        val rock1 = RecommendationEngine.buildDiscoveryQuery(DiscoveryCategory.ROCK, tracks, refreshSeed = 1, nowMs = now)
        assertEquals(DiscoveryCategory.ROCK.label, rock0.first)
        assertNotEquals(rock0.second, rock1.second)
    }

    @Test
    fun `buildTimeOfDayShelf adapts to time and rotates query`() {
        val morning = RecommendationEngine.buildTimeOfDayShelf(9, refreshSeed = 0)
        val afternoon = RecommendationEngine.buildTimeOfDayShelf(14, refreshSeed = 0)
        val evening = RecommendationEngine.buildTimeOfDayShelf(20, refreshSeed = 0)
        val night = RecommendationEngine.buildTimeOfDayShelf(1, refreshSeed = 0)

        assertEquals("Güne Başlarken", morning.title)
        assertEquals("Odak & Tempo", afternoon.title)
        assertEquals("Akşam Modu", evening.title)
        assertEquals("Gece Yarısı Seçkisi", night.title)
    }

    @Test
    fun `buildExploreNewSoundsShelf provides varied discovery queries`() {
        val shelf0 = RecommendationEngine.buildExploreNewSoundsShelf(DiscoveryCategory.FOR_YOU, emptyList(), refreshSeed = 0)
        val shelf1 = RecommendationEngine.buildExploreNewSoundsShelf(DiscoveryCategory.FOR_YOU, emptyList(), refreshSeed = 1)
        assertNotEquals(shelf0.title, shelf1.title)
        assertNotEquals(shelf0.query, shelf1.query)
    }

    @Test
    fun `diversifyResults excludes seen ids and caps tracks per artist`() {
        val candidates = listOf(
            RemoteSearchResult("1", "u1", "S1", "Artist A", 180),
            RemoteSearchResult("2", "u2", "S2", "Artist A", 190),
            RemoteSearchResult("3", "u3", "S3", "Artist A", 200),
            RemoteSearchResult("4", "u4", "S4", "Artist B", 210),
            RemoteSearchResult("5", "u5", "S5", "Artist C", 220)
        )
        val diversified = RecommendationEngine.diversifyResults(
            candidates = candidates,
            excludeIds = setOf("4"),
            maxPerArtist = 2,
            limit = 10
        )
        assertEquals(listOf("1", "2", "5"), diversified.map { it.id })
    }

    @Test
    fun `buildArtistMixQuery returns null when empty and second artist when available`() {
        assertNull(RecommendationEngine.buildArtistMixQuery(emptyList(), nowMs = now))

        val tracks = listOf(
            sampleTrack("1", "Artist One", playCount = 10),
            sampleTrack("2", "Artist Two", playCount = 3)
        )
        val mix = RecommendationEngine.buildArtistMixQuery(tracks, refreshSeed = 0, nowMs = now)
        assertNotNull(mix)
        assertTrue(mix!!.first.contains("Artist Two"))
    }

    @Test
    fun `rankLocalRediscovery prioritizes favorites and higher play counts`() {
        val tracks = listOf(
            sampleTrack("1", "A", playCount = 1, isFavorite = false),
            sampleTrack("2", "B", playCount = 4, isFavorite = true),
            sampleTrack("3", "C", playCount = 2, isFavorite = false)
        )
        val ranked = RecommendationEngine.rankLocalRediscovery(tracks, limit = 2, nowMs = now)
        assertEquals(2, ranked.size)
        assertEquals("2", ranked[0].id)
        assertEquals("3", ranked[1].id)
    }

    @Test
    fun `pickAutoQueueTracks prioritizes matching artist and excludes already queued`() {
        val seed = sampleTrack("seed", "Tarkan", playCount = 5)
        val library = listOf(
            seed,
            sampleTrack("queued", "Tarkan", playCount = 10),
            sampleTrack("same_artist", "Tarkan", playCount = 1),
            sampleTrack("fav_other", "Sezen Aksu", playCount = 2, isFavorite = true),
            sampleTrack("plain_other", "Other", playCount = 0, isFavorite = false)
        )
        val picked = RecommendationEngine.pickAutoQueueTracks(
            seedTrack = seed,
            library = library,
            excludeTrackIds = setOf("queued"),
            limit = 3
        )
        assertEquals(listOf("same_artist", "fav_other", "plain_other"), picked.map { it.id })
    }

    @Test
    fun `English localization and greetings work independently of system locale`() {
        assertEquals("Good morning", RecommendationEngine.greetingForHour(9, isEnglish = true).title)
        assertEquals("Good evening", RecommendationEngine.greetingForHour(19, isEnglish = true).title)
        assertEquals("Morning Kickoff", RecommendationEngine.buildTimeOfDayShelf(8, isEnglish = true).title)
        assertEquals("English", AppLocalization.stringsFor(AppLanguage.EN).languageEnglish)
        assertEquals("Home", AppLocalization.stringsFor(AppLanguage.EN).homeTab)
        assertEquals("Ana Sayfa", AppLocalization.stringsFor(AppLanguage.TR).homeTab)
        assertTrue(AppLocalization.resolveIsEnglish(AppLanguage.SYSTEM, "en"))
        assertEquals(false, AppLocalization.resolveIsEnglish(AppLanguage.SYSTEM, "tr"))
    }
}
