package com.wavedroid.app.domain.recommendation

import com.wavedroid.app.domain.model.RemoteSearchResult
import com.wavedroid.app.domain.model.Track

enum class DiscoveryCategory(val label: String, val queries: List<String>) {
    FOR_YOU(
        label = "Sana Özel",
        queries = listOf(
            "top music hits 2026 official audio",
            "türkçe yeni çıkan şarkılar official audio",
            "indie pop gems discover mix audio",
            "chill evening hits official audio"
        )
    ),
    TRENDING(
        label = "Trendler",
        queries = listOf(
            "trending music 2026 official audio",
            "türkiye trend müzikler 2026 audio",
            "viral hits playlist 2026 official audio",
            "new music friday official audio"
        )
    ),
    TURKISH_POP(
        label = "Türkçe Pop",
        queries = listOf(
            "türkçe pop en iyi şarkılar official audio",
            "türkçe pop yeni hitler audio",
            "türkçe pop slow ve hareketli seçki",
            "türkçe pop klasikler official audio"
        )
    ),
    RAP(
        label = "Rap & Hip-Hop",
        queries = listOf(
            "rap hip hop hit songs official audio",
            "türkçe rap en iyi şarkılar audio",
            "modern hip hop beats & flow audio",
            "melodic rap playlist official audio"
        )
    ),
    POP(
        label = "Global Pop",
        queries = listOf(
            "pop music hits official audio",
            "global pop chart toppers audio",
            "synth pop dance hits official audio",
            "feel good pop anthems audio"
        )
    ),
    ROCK(
        label = "Rock",
        queries = listOf(
            "best rock songs official audio",
            "anadolu rock en iyi şarkılar audio",
            "türkçe alternatif rock seçkisi",
            "indie rock anthems official audio"
        )
    ),
    CHILL(
        label = "Chill & Lo-Fi",
        queries = listOf(
            "chill lofi music beats",
            "late night chill r&b vibes audio",
            "ambient study relax beats",
            "mellow indie chillout songs"
        )
    ),
    ELECTRONIC(
        label = "Elektronik",
        queries = listOf(
            "electronic dance music hits",
            "melodic techno deep house mix",
            "synthwave electronic night drive",
            "future bass electronic audio"
        )
    ),
    ACOUSTIC(
        label = "Akustik",
        queries = listOf(
            "acoustic covers chill songs",
            "türkçe akustik canlı performans",
            "unplugged acoustic sessions audio",
            "indie folk acoustic guitar songs"
        )
    );

    val query: String get() = queries.first()

    fun localizedLabel(isEnglish: Boolean): String = if (!isEnglish) label else when (this) {
        FOR_YOU -> "For You"
        TRENDING -> "Trending"
        TURKISH_POP -> "Turkish Pop"
        RAP -> "Rap & Hip-Hop"
        POP -> "Global Pop"
        ROCK -> "Rock"
        CHILL -> "Chill & Lo-Fi"
        ELECTRONIC -> "Electronic"
        ACOUSTIC -> "Acoustic"
    }
}

data class ArtistAffinity(
    val artist: String,
    val score: Int
)

data class GreetingInfo(
    val title: String,
    val subtitle: String
)

data class DiscoveryShelfQuery(
    val title: String,
    val subtitle: String,
    val query: String
)

data class ExploreVibeCard(
    val id: String,
    val title: String,
    val subtitle: String,
    val query: String,
    val colorHex: Long
)

/**
 * Pure Kotlin recommendation engine that scores user listening affinity,
 * generates time-of-day greetings/shelves, rotates queries across refreshes,
 * and diversifies results across artists.
 */
object RecommendationEngine {

    private const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L

    val exploreVibeCards: List<ExploreVibeCard> = listOf(
        ExploreVibeCard(
            id = "tr_alt",
            title = "Türkçe Alternatif",
            subtitle = "Bağımsız ve modern tınılar",
            query = "türkçe alternatif indie şarkılar official audio",
            colorHex = 0xFFD62839L
        ),
        ExploreVibeCard(
            id = "anatolian_rock",
            title = "Anadolu Rock",
            subtitle = "Efsaneler ve yeni yorumlar",
            query = "anadolu rock şarkıları official audio",
            colorHex = 0xFF9E1B32L
        ),
        ExploreVibeCard(
            id = "nostalgia_90s",
            title = "90'lar & 2000'ler",
            subtitle = "Unutulmayan Türkçe ve global klasikler",
            query = "90lar 2000ler türkçe pop unutulmaz şarkılar",
            colorHex = 0xFFB5442EL
        ),
        ExploreVibeCard(
            id = "night_lofi",
            title = "Gece Lo-Fi",
            subtitle = "Sakin ritimler ve gece atmosferi",
            query = "midnight lofi chill beats mix",
            colorHex = 0xFF6E1D34L
        ),
        ExploreVibeCard(
            id = "workout",
            title = "Antrenman",
            subtitle = "Yüksek tempo ve enerji",
            query = "high energy workout phonk electronic gym music",
            colorHex = 0xFFC93B4BL
        ),
        ExploreVibeCard(
            id = "acoustic_sessions",
            title = "Akustik Oturumlar",
            subtitle = "Sade, yalın ve canlı hissi",
            query = "akustik canlı performans şarkılar audio",
            colorHex = 0xFF8C2D41L
        )
    )

    fun exploreVibeCards(isEnglish: Boolean = false): List<ExploreVibeCard> = if (!isEnglish) {
        exploreVibeCards
    } else {
        listOf(
            ExploreVibeCard(
                id = "tr_alt",
                title = "Indie Alternative",
                subtitle = "Fresh independent & modern sounds",
                query = "indie alternative modern hits official audio",
                colorHex = 0xFFD62839L
            ),
            ExploreVibeCard(
                id = "anatolian_rock",
                title = "Classic & Anatolian Rock",
                subtitle = "Timeless legends and modern covers",
                query = "classic rock anthems official audio",
                colorHex = 0xFF9E1B32L
            ),
            ExploreVibeCard(
                id = "nostalgia_90s",
                title = "90s & 2000s",
                subtitle = "Unforgettable throwback classics",
                query = "90s 2000s pop hits throwback official audio",
                colorHex = 0xFFB5442EL
            ),
            ExploreVibeCard(
                id = "night_lofi",
                title = "Midnight Lo-Fi",
                subtitle = "Calm beats and late-night atmosphere",
                query = "midnight lofi chill beats mix",
                colorHex = 0xFF6E1D34L
            ),
            ExploreVibeCard(
                id = "workout",
                title = "Workout",
                subtitle = "High tempo & pure energy",
                query = "high energy workout phonk electronic gym music",
                colorHex = 0xFFC93B4BL
            ),
            ExploreVibeCard(
                id = "acoustic_sessions",
                title = "Acoustic Sessions",
                subtitle = "Stripped-back live & warm vocals",
                query = "acoustic unplugged live sessions official audio",
                colorHex = 0xFF8C2D41L
            )
        )
    }

    fun greetingForHour(hourOfDay: Int, isEnglish: Boolean = false): GreetingInfo = if (isEnglish) {
        when (hourOfDay) {
            in 5..11 -> GreetingInfo("Good morning", "Fresh tracks to start your day")
            in 12..16 -> GreetingInfo("Good afternoon", "Keep your daytime momentum going")
            in 17..21 -> GreetingInfo("Good evening", "Curated picks to unwind tonight")
            else -> GreetingInfo("Good night", "Calm sounds for late-night hours")
        }
    } else {
        when (hourOfDay) {
            in 5..11 -> GreetingInfo("Günaydın", "Güne enerjik bir başlangıç")
            in 12..16 -> GreetingInfo("İyi günler", "Günün temposunu yakala")
            in 17..21 -> GreetingInfo("İyi akşamlar", "Akşam keyfine özel seçkiler")
            else -> GreetingInfo("İyi geceler", "Geceye özel sakin tınılar")
        }
    }

    fun computeTopArtists(
        tracks: List<Track>,
        limit: Int = 5,
        nowMs: Long = System.currentTimeMillis()
    ): List<ArtistAffinity> {
        if (tracks.isEmpty()) return emptyList()

        val scores = linkedMapOf<String, Pair<String, Int>>()
        tracks.forEach { track ->
            val rawArtist = track.artist.trim()
            if (rawArtist.isBlank() ||
                rawArtist.equals("Bilinmeyen Sanatçı", ignoreCase = true) ||
                rawArtist.equals("<unknown>", ignoreCase = true)
            ) {
                return@forEach
            }
            val key = rawArtist.lowercase()
            val recencyBonus = if (track.lastPlayedAt != null && (nowMs - track.lastPlayedAt) <= SEVEN_DAYS_MS) 2 else 0
            val favBonus = if (track.isFavorite) 5 else 0
            val trackScore = (track.playCount.coerceAtLeast(0) * 3) + favBonus + 1 + recencyBonus

            val existing = scores[key]
            scores[key] = if (existing == null) {
                rawArtist to trackScore
            } else {
                existing.first to (existing.second + trackScore)
            }
        }

        return scores.values
            .sortedByDescending { it.second }
            .take(limit)
            .map { ArtistAffinity(artist = it.first, score = it.second) }
    }

    fun buildDiscoveryQuery(
        category: DiscoveryCategory,
        tracks: List<Track>,
        refreshSeed: Int = 0,
        nowMs: Long = System.currentTimeMillis(),
        isEnglish: Boolean = false
    ): Pair<String, String> {
        val seed = refreshSeed.coerceAtLeast(0)
        if (category == DiscoveryCategory.FOR_YOU) {
            val topArtists = computeTopArtists(tracks, limit = 3, nowMs = nowMs)
            if (topArtists.isNotEmpty()) {
                val artist = topArtists[seed % topArtists.size].artist
                val suffixes = if (isEnglish) {
                    listOf(
                        "mix songs official audio",
                        "similar tracks playlist",
                        "acoustic and top hits",
                        "radio mix official audio"
                    )
                } else {
                    listOf(
                        "mix songs official audio",
                        "benzeri şarkılar playlist",
                        "akustik ve en iyi şarkıları",
                        "radio mix official audio"
                    )
                }
                val suffix = suffixes[(seed / topArtists.size) % suffixes.size]
                val title = if (isEnglish) "For You • $artist Style" else "Sana Özel • $artist Tarzı"
                return title to "$artist $suffix"
            }
            val query = category.queries[seed % category.queries.size]
            val title = if (isEnglish) "Discover For You" else "Sana Özel Keşfet"
            return title to query
        }
        val query = category.queries[seed % category.queries.size]
        return category.localizedLabel(isEnglish) to query
    }

    fun buildTimeOfDayShelf(
        hourOfDay: Int,
        refreshSeed: Int = 0,
        isEnglish: Boolean = false
    ): DiscoveryShelfQuery {
        val seed = refreshSeed.coerceAtLeast(0)
        return when (hourOfDay) {
            in 5..11 -> {
                val queries = listOf(
                    "morning feel good indie acoustic songs",
                    "sabah enerjisi türkçe pop ve indie",
                    "upbeat morning coffee acoustic playlist"
                )
                DiscoveryShelfQuery(
                    title = if (isEnglish) "Morning Kickoff" else "Güne Başlarken",
                    subtitle = if (isEnglish) "Fresh rhythms for the morning" else "Sabah saatlerine yakışan taze ritimler",
                    query = queries[seed % queries.size]
                )
            }
            in 12..16 -> {
                val queries = listOf(
                    "upbeat pop funk drive hits official audio",
                    "gündüz enerjisi hareketli şarkılar mix",
                    "indie dance pop feel good songs"
                )
                DiscoveryShelfQuery(
                    title = if (isEnglish) "Focus & Tempo" else "Odak & Tempo",
                    subtitle = if (isEnglish) "Keep the rhythm up mid-day" else "Günün ortasında ritmi yükselt",
                    query = queries[seed % queries.size]
                )
            }
            in 17..21 -> {
                val queries = listOf(
                    "türkçe alternatif akşam dinlemelik şarkılar",
                    "sunset indie soul r&b chill vibes",
                    "evening mellow pop acoustic audio"
                )
                DiscoveryShelfQuery(
                    title = if (isEnglish) "Evening Mode" else "Akşam Modu",
                    subtitle = if (isEnglish) "Unwind after a long day" else "Günün yorgunluğunu atan seçkiler",
                    query = queries[seed % queries.size]
                )
            }
            else -> {
                val queries = listOf(
                    "late night lofi chill slow songs",
                    "gece dinlemelik sakin türkçe şarkılar",
                    "midnight ambient r&b slow jams"
                )
                DiscoveryShelfQuery(
                    title = if (isEnglish) "Late Night Selection" else "Gece Yarısı Seçkisi",
                    subtitle = if (isEnglish) "Calm tracks for quiet hours" else "Sessiz saatlere özel sakin parçalar",
                    query = queries[seed % queries.size]
                )
            }
        }
    }

    fun buildExploreNewSoundsShelf(
        selectedCategory: DiscoveryCategory,
        tracks: List<Track>,
        refreshSeed: Int = 0,
        isEnglish: Boolean = false
    ): DiscoveryShelfQuery {
        val seed = refreshSeed.coerceAtLeast(0)
        val pool = if (isEnglish) {
            listOf(
                DiscoveryShelfQuery(
                    title = "Fresh Sounds • Alt & Indie",
                    subtitle = "Explore genres beyond your daily rotation",
                    query = "modern indie alternative rock official audio"
                ),
                DiscoveryShelfQuery(
                    title = "Hidden Gems • Indie & Synth",
                    subtitle = "Independent tracks waiting to be discovered",
                    query = "hidden gem indie synth pop songs audio"
                ),
                DiscoveryShelfQuery(
                    title = "Warm Grooves • Soul & Jazz",
                    subtitle = "Warm instruments and smooth vocals",
                    query = "modern neo soul jazz chill vocals audio"
                ),
                DiscoveryShelfQuery(
                    title = "Throwback Corner • 90s & 2000s",
                    subtitle = "Rediscover timeless classics",
                    query = "90s 2000s rock pop classics official audio"
                ),
                DiscoveryShelfQuery(
                    title = "Global Rhythms • Latin & Afro",
                    subtitle = "Popular rhythms from around the world",
                    query = "afrobeats latin chill pop hits official audio"
                )
            )
        } else {
            listOf(
                DiscoveryShelfQuery(
                    title = "Yeni Sesler • Anadolu & Alternatif",
                    subtitle = "Alıştığının dışında farklı tarzlar keşfet",
                    query = "modern anadolu rock türkçe alternatif yeni nesil"
                ),
                DiscoveryShelfQuery(
                    title = "Gizli Hazineler • Indie & Synth",
                    subtitle = "Keşfedilmeyi bekleyen bağımsız parçalar",
                    query = "hidden gem indie synth pop songs audio"
                ),
                DiscoveryShelfQuery(
                    title = "Farklı Ritimler • Caz & Soul",
                    subtitle = "Sıcak enstrümanlar ve yumuşak vokaller",
                    query = "modern neo soul jazz chill vocals audio"
                ),
                DiscoveryShelfQuery(
                    title = "Nostalji Köşesi • 90'lar & 2000'ler",
                    subtitle = "Zamansız klasikleri yeniden keşfet",
                    query = "türkçe 90lar 2000ler klasik şarkılar audio"
                ),
                DiscoveryShelfQuery(
                    title = "Dünyadan Tınılar • Latin & Afro",
                    subtitle = "Farklı kültürlerden popüler ritimler",
                    query = "afrobeats latin chill pop hits official audio"
                )
            )
        }

        val localArtistsLower = tracks.map { it.artist.trim().lowercase() }.toSet()
        val filteredPool = pool.filterNot { shelf ->
            when (selectedCategory) {
                DiscoveryCategory.ROCK -> shelf.title.contains("Anadolu") || shelf.title.contains("Alt")
                DiscoveryCategory.CHILL -> shelf.title.contains("Caz") || shelf.title.contains("Jazz")
                else -> false
            } || localArtistsLower.any { artist -> artist.length > 3 && shelf.query.contains(artist) }
        }.ifEmpty { pool }

        return filteredPool[seed % filteredPool.size]
    }

    fun buildArtistMixQuery(
        tracks: List<Track>,
        refreshSeed: Int = 0,
        nowMs: Long = System.currentTimeMillis(),
        isEnglish: Boolean = false
    ): Pair<String, String>? {
        val topArtists = computeTopArtists(tracks, limit = 5, nowMs = nowMs)
        if (topArtists.isEmpty()) return null
        val seed = refreshSeed.coerceAtLeast(0)
        val chosen = if (topArtists.size >= 2) {
            topArtists[(1 + seed) % topArtists.size]
        } else {
            topArtists[0]
        }
        val variants = if (isEnglish) {
            listOf("similar songs mix", "artist radio playlist", "top tracks and similar artists")
        } else {
            listOf("benzeri şarkılar mix", "tarzı öneriler playlist", "en sevilenler ve benzerleri")
        }
        val title = if (isEnglish) "More Like ${chosen.artist}" else "${chosen.artist} Benzeri Parçalar"
        return title to "${chosen.artist} ${variants[seed % variants.size]}"
    }

    fun diversifyResults(
        candidates: List<RemoteSearchResult>,
        excludeIds: Set<String> = emptySet(),
        maxPerArtist: Int = 2,
        limit: Int = 12
    ): List<RemoteSearchResult> {
        val result = mutableListOf<RemoteSearchResult>()
        val seenIds = excludeIds.toMutableSet()
        val artistCounts = mutableMapOf<String, Int>()

        for (item in candidates) {
            if (!seenIds.add(item.id)) continue
            val artistKey = item.artist.trim().lowercase().ifBlank { item.id }
            val count = artistCounts[artistKey] ?: 0
            if (count >= maxPerArtist) continue
            artistCounts[artistKey] = count + 1
            result.add(item)
            if (result.size >= limit) break
        }
        return result
    }

    fun rankLocalRediscovery(
        tracks: List<Track>,
        limit: Int = 10,
        nowMs: Long = System.currentTimeMillis()
    ): List<Track> {
        if (tracks.isEmpty()) return emptyList()
        return tracks
            .sortedByDescending { track ->
                val favScore = if (track.isFavorite) 6 else 0
                val playScore = track.playCount * 2
                val ageBonus = track.lastPlayedAt?.let { last ->
                    if ((nowMs - last) > SEVEN_DAYS_MS) 3 else 1
                } ?: 0
                favScore + playScore + ageBonus
            }
            .take(limit)
    }

    fun pickAutoQueueTracks(
        seedTrack: Track,
        library: List<Track>,
        excludeTrackIds: Set<String>,
        limit: Int = 5
    ): List<Track> {
        if (library.isEmpty()) return emptyList()
        val seedArtist = seedTrack.artist.trim().lowercase()
        val seedAlbum = seedTrack.album.trim().lowercase()

        val scored = library
            .asSequence()
            .filter { it.id != seedTrack.id && it.id !in excludeTrackIds }
            .map { candidate ->
                val candArtist = candidate.artist.trim().lowercase()
                val candAlbum = candidate.album.trim().lowercase()
                var score = 0
                if (seedArtist.isNotBlank() && seedArtist != "bilinmeyen sanatçı" && candArtist == seedArtist) {
                    score += 10
                }
                if (seedAlbum.isNotBlank() && seedAlbum != "wavedroid" && candAlbum == seedAlbum) {
                    score += 6
                }
                if (candidate.isFavorite) score += 4
                score += candidate.playCount.coerceAtMost(5)
                candidate to score
            }
            .sortedByDescending { it.second }
            .toList()

        val selected = mutableListOf<Track>()
        val artistCounts = mutableMapOf<String, Int>()
        for ((track, _) in scored) {
            val key = track.artist.trim().lowercase().ifBlank { track.id }
            val count = artistCounts[key] ?: 0
            if (count >= 2) continue
            artistCounts[key] = count + 1
            selected.add(track)
            if (selected.size >= limit) break
        }
        return selected
    }
}
