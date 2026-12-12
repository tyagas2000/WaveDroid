package com.wavedroid.app.downloader

import com.wavedroid.app.domain.model.RemoteSearchResult
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchFilterEngineTest {

    private val sampleResults = listOf(
        RemoteSearchResult("1", "https://youtu.be/1", "Short Song", "A", durationSeconds = 120L, viewCount = 500L),
        RemoteSearchResult("2", "https://youtu.be/2", "Medium Popular", "B", durationSeconds = 240L, viewCount = 50_000L),
        RemoteSearchResult("3", "https://youtu.be/3", "Long Live", "C", durationSeconds = 480L, viewCount = 10_000L)
    )

    @Test
    fun `buildEffectiveQuery specializes text queries and preserves youtube urls`() {
        assertEquals("tarkan", SearchFilterEngine.buildEffectiveQuery(" tarkan ", SearchContentFilter.ALL))
        assertEquals("tarkan official audio", SearchFilterEngine.buildEffectiveQuery("tarkan", SearchContentFilter.MUSIC))
        assertEquals("tarkan live", SearchFilterEngine.buildEffectiveQuery("tarkan", SearchContentFilter.LIVE))
        assertEquals("tarkan remix", SearchFilterEngine.buildEffectiveQuery("tarkan", SearchContentFilter.REMIX))
        assertEquals("tarkan acoustic", SearchFilterEngine.buildEffectiveQuery("tarkan", SearchContentFilter.ACOUSTIC))

        val url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
        assertEquals(url, SearchFilterEngine.buildEffectiveQuery(url, SearchContentFilter.LIVE))
    }

    @Test
    fun `applyFilters filters by duration brackets`() {
        val shortOnly = SearchFilterEngine.applyFilters(
            sampleResults,
            SearchDurationFilter.SHORT,
            SearchSortOrder.RELEVANCE
        )
        assertEquals(listOf("1"), shortOnly.map { it.id })

        val standardOnly = SearchFilterEngine.applyFilters(
            sampleResults,
            SearchDurationFilter.STANDARD,
            SearchSortOrder.RELEVANCE
        )
        assertEquals(listOf("2"), standardOnly.map { it.id })

        val longOnly = SearchFilterEngine.applyFilters(
            sampleResults,
            SearchDurationFilter.LONG,
            SearchSortOrder.RELEVANCE
        )
        assertEquals(listOf("3"), longOnly.map { it.id })
    }

    @Test
    fun `applyFilters sorts by popularity shortest and longest`() {
        val mostViewed = SearchFilterEngine.applyFilters(
            sampleResults,
            SearchDurationFilter.ANY,
            SearchSortOrder.MOST_VIEWED
        )
        assertEquals(listOf("2", "3", "1"), mostViewed.map { it.id })

        val shortest = SearchFilterEngine.applyFilters(
            sampleResults,
            SearchDurationFilter.ANY,
            SearchSortOrder.SHORTEST
        )
        assertEquals(listOf("1", "2", "3"), shortest.map { it.id })

        val longest = SearchFilterEngine.applyFilters(
            sampleResults,
            SearchDurationFilter.ANY,
            SearchSortOrder.LONGEST
        )
        assertEquals(listOf("3", "2", "1"), longest.map { it.id })
    }
}
