package com.wavedroid.app.downloader

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves direct audio stream URLs rapidly via NewPipe Extractor (pure JVM)
 * with expiry-aware caching, in-flight deduplication, and bounded prefetching.
 */
@Singleton
class FastStreamResolver internal constructor(
    private val primaryResolver: suspend (String) -> Result<String>,
    private val fallbackResolver: (suspend (String) -> Result<String>)? = null,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    @Inject
    constructor(
        newPipeEngine: NewPipeYouTubeEngine
    ) : this(
        primaryResolver = { url -> newPipeEngine.extractAudioStreamUrl(url) },
        fallbackResolver = null,
        clockMs = { System.currentTimeMillis() }
    )

    private data class CachedStream(
        val url: String,
        val expiresAtMs: Long
    )

    private val cache = ConcurrentHashMap<String, CachedStream>()
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<Result<String>>>()
    private val queuedPrefetchKeys = ConcurrentHashMap.newKeySet<String>()
    private val prefetchSemaphore = Semaphore(permits = 2)
    private val resolverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun resolveStreamUrl(videoUrl: String): Result<String> {
        val key = extractVideoId(videoUrl) ?: videoUrl.trim()
        getCached(key)?.let { return Result.success(it) }

        val created = CompletableDeferred<Result<String>>()
        val existing = inFlight.putIfAbsent(key, created)
        if (existing != null) {
            return existing.await()
        }

        resolverScope.launch {
            try {
                val resolved = performResolve(videoUrl)
                resolved.onSuccess { streamUrl ->
                    putCached(key, streamUrl)
                }
                inFlight.remove(key, created)
                created.complete(resolved)
            } catch (t: Throwable) {
                inFlight.remove(key, created)
                created.complete(Result.failure(t))
            } finally {
                inFlight.remove(key, created)
            }
        }

        return created.await()
    }

    fun prefetch(videoUrl: String) {
        val key = extractVideoId(videoUrl) ?: videoUrl.trim()
        if (key.isBlank()) return
        if (getCached(key) != null) return
        if (inFlight.containsKey(key)) return
        if (!queuedPrefetchKeys.add(key)) return

        resolverScope.launch {
            try {
                prefetchSemaphore.withPermit {
                    if (getCached(key) == null) {
                        resolveStreamUrl(videoUrl)
                    }
                }
            } finally {
                queuedPrefetchKeys.remove(key)
            }
        }
    }

    fun prefetchAll(videoUrls: Collection<String>, maxCount: Int = 3) {
        if (maxCount <= 0) return
        videoUrls
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { extractVideoId(it) ?: it }
            .take(maxCount)
            .forEach { prefetch(it) }
    }

    fun invalidate(videoUrl: String) {
        val trimmed = videoUrl.trim()
        extractVideoId(trimmed)?.let { cache.remove(it) }
        cache.remove(trimmed)
    }

    fun clearAll() {
        cache.clear()
    }

    private suspend fun performResolve(videoUrl: String): Result<String> {
        val primaryResult = primaryResolver(videoUrl)
        if (primaryResult.isSuccess || fallbackResolver == null) {
            return primaryResult
        }
        if (!currentCoroutineContext().isActive) {
            return primaryResult
        }
        return fallbackResolver.invoke(videoUrl)
    }

    private fun getCached(key: String): String? {
        val entry = cache[key] ?: return null
        if (clockMs() < entry.expiresAtMs) {
            return entry.url
        }
        cache.remove(key, entry)
        return null
    }

    private fun putCached(key: String, url: String) {
        val now = clockMs()
        cache[key] = CachedStream(
            url = url,
            expiresAtMs = computeExpiresAtMs(url, now)
        )
    }

    companion object {
        internal const val CACHE_TTL_MS = 40L * 60L * 1000L
        private const val MIN_CACHE_TTL_MS = 60L * 1000L
        private const val EXPIRY_SAFETY_MARGIN_MS = 5L * 60L * 1000L

        private val watchIdRegex = Regex("""[?&]v=([a-zA-Z0-9_-]{11})""")
        private val shortUrlRegex = Regex("""youtu\.be/([a-zA-Z0-9_-]{11})""")
        private val shortsUrlRegex = Regex("""/shorts/([a-zA-Z0-9_-]{11})""")
        private val rawIdRegex = Regex("""^[a-zA-Z0-9_-]{11}$""")
        private val expireParamRegex = Regex("""(?:[?&]|/)expire[=/](\d+)""")

        fun extractVideoId(urlOrId: String): String? {
            val trimmed = urlOrId.trim()
            if (rawIdRegex.matches(trimmed)) return trimmed
            watchIdRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
            shortUrlRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
            shortsUrlRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
            return null
        }

        internal fun computeExpiresAtMs(streamUrl: String, nowMs: Long): Long {
            val expireSec = expireParamRegex.find(streamUrl)?.groupValues?.getOrNull(1)?.toLongOrNull()
            if (expireSec == null || expireSec <= 0L) {
                return nowMs + CACHE_TTL_MS
            }
            val safeExpiryMs = expireSec * 1000L - EXPIRY_SAFETY_MARGIN_MS
            return minOf(nowMs + CACHE_TTL_MS, safeExpiryMs).coerceAtLeast(nowMs + MIN_CACHE_TTL_MS)
        }
    }
}
