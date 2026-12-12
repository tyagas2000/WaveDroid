package com.wavedroid.app.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.wavedroid.app.data.local.UserPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages a single shared Media3 [SimpleCache] instance across the app so playback
 * survives transient service restarts and respects the user's configured cache ceiling.
 */
@OptIn(UnstableApi::class)
@Singleton
class AudioCacheManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val cacheDir = File(context.cacheDir, CACHE_DIR_NAME)
    private val lock = Any()

    @Volatile
    private var simpleCache: SimpleCache? = null

    fun getOrCreateCache(): SimpleCache {
        simpleCache?.let { return it }
        synchronized(lock) {
            simpleCache?.let { return it }
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val limitMb = runCatching {
                runBlocking { preferencesRepository.preferencesFlow.first().audioCacheLimitMb }
            }.getOrDefault(DEFAULT_CACHE_LIMIT_MB)
            val maxBytes = normalizeCacheLimitMb(limitMb).toLong() * 1024L * 1024L
            return SimpleCache(
                cacheDir,
                LeastRecentlyUsedCacheEvictor(maxBytes),
                StandaloneDatabaseProvider(context)
            ).also { simpleCache = it }
        }
    }

    fun getCacheUsageBytes(): Long {
        simpleCache?.let { cache ->
            return runCatching { cache.cacheSpace }.getOrElse { directorySize(cacheDir) }
        }
        return directorySize(cacheDir)
    }

    fun clearCache(): Long {
        val before = getCacheUsageBytes()
        synchronized(lock) {
            val active = simpleCache
            if (active != null) {
                runCatching {
                    active.keys.toList().forEach { key ->
                        active.removeResource(key)
                    }
                }
            } else if (cacheDir.exists()) {
                cacheDir.listFiles()?.forEach { file ->
                    if (!file.name.endsWith(".db") && !file.name.contains("exo_internal")) {
                        file.deleteRecursively()
                    }
                }
            }
        }
        return before
    }

    fun release() {
        synchronized(lock) {
            runCatching { simpleCache?.release() }
            simpleCache = null
        }
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    companion object {
        const val CACHE_DIR_NAME = "media_stream_cache"
        const val DEFAULT_CACHE_LIMIT_MB = 256
        val SUPPORTED_LIMITS_MB = listOf(64, 256, 512, 1024)

        fun normalizeCacheLimitMb(requestedMb: Int): Int = when {
            requestedMb <= 64 -> 64
            requestedMb <= 256 -> 256
            requestedMb <= 512 -> 512
            else -> 1024
        }
    }
}
