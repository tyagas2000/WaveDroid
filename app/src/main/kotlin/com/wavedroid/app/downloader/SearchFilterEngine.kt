package com.wavedroid.app.downloader

import com.wavedroid.app.domain.model.RemoteSearchResult

enum class SearchContentFilter(val label: String) {
    ALL("Tümü"),
    MUSIC("Müzik"),
    LIVE("Canlı"),
    REMIX("Remix"),
    ACOUSTIC("Akustik");

    fun localizedLabel(isEnglish: Boolean): String = if (!isEnglish) label else when (this) {
        ALL -> "All"
        MUSIC -> "Music"
        LIVE -> "Live"
        REMIX -> "Remix"
        ACOUSTIC -> "Acoustic"
    }
}

enum class SearchDurationFilter(val label: String) {
    ANY("Tüm Süreler"),
    SHORT("< 3 dk"),
    STANDARD("3–6 dk"),
    LONG("> 6 dk");

    fun localizedLabel(isEnglish: Boolean): String = if (!isEnglish) label else when (this) {
        ANY -> "Any Length"
        SHORT -> "< 3 min"
        STANDARD -> "3–6 min"
        LONG -> "> 6 min"
    }
}

enum class SearchSortOrder(val label: String) {
    RELEVANCE("Alaka"),
    MOST_VIEWED("En Popüler"),
    SHORTEST("En Kısa"),
    LONGEST("En Uzun");

    fun localizedLabel(isEnglish: Boolean): String = if (!isEnglish) label else when (this) {
        RELEVANCE -> "Relevance"
        MOST_VIEWED -> "Most Popular"
        SHORTEST -> "Shortest"
        LONGEST -> "Longest"
    }
}

/**
 * Pure Kotlin helper for search query specialization, duration filtering, and sorting.
 */
object SearchFilterEngine {

    fun buildEffectiveQuery(rawQuery: String, contentFilter: SearchContentFilter): String {
        val trimmed = rawQuery.trim()
        if (trimmed.isBlank()) return ""
        if (YtDlpParser.isYouTubeUrl(trimmed)) return trimmed

        return when (contentFilter) {
            SearchContentFilter.ALL -> trimmed
            SearchContentFilter.MUSIC -> "$trimmed official audio"
            SearchContentFilter.LIVE -> "$trimmed live"
            SearchContentFilter.REMIX -> "$trimmed remix"
            SearchContentFilter.ACOUSTIC -> "$trimmed acoustic"
        }
    }

    fun applyFilters(
        results: List<RemoteSearchResult>,
        durationFilter: SearchDurationFilter,
        sortOrder: SearchSortOrder
    ): List<RemoteSearchResult> {
        val filtered = results.filter { item ->
            when (durationFilter) {
                SearchDurationFilter.ANY -> true
                SearchDurationFilter.SHORT -> item.durationSeconds in 1L..179L
                SearchDurationFilter.STANDARD -> item.durationSeconds in 180L..360L
                SearchDurationFilter.LONG -> item.durationSeconds > 360L
            }
        }

        return when (sortOrder) {
            SearchSortOrder.RELEVANCE -> filtered
            SearchSortOrder.MOST_VIEWED -> filtered.sortedByDescending { it.viewCount ?: 0L }
            SearchSortOrder.SHORTEST -> filtered.sortedBy {
                if (it.durationSeconds > 0L) it.durationSeconds else Long.MAX_VALUE
            }
            SearchSortOrder.LONGEST -> filtered.sortedByDescending { it.durationSeconds }
        }
    }
}
