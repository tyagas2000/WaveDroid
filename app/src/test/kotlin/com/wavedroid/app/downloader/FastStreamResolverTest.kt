package com.wavedroid.app.downloader

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class FastStreamResolverTest {

    @Test
    fun `extractVideoId parses watch short shorts and raw ids`() {
        assertEquals("dQw4w9WgXcQ", FastStreamResolver.extractVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", FastStreamResolver.extractVideoId("https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=RD123"))
        assertEquals("dQw4w9WgXcQ", FastStreamResolver.extractVideoId("https://youtu.be/dQw4w9WgXcQ?si=abc"))
        assertEquals("dQw4w9WgXcQ", FastStreamResolver.extractVideoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", FastStreamResolver.extractVideoId("dQw4w9WgXcQ"))
        assertNull(FastStreamResolver.extractVideoId("not a youtube video"))
    }

    @Test
    fun `computeExpiresAtMs respects url expire param with safety margin and caps at ttl`() {
        val nowMs = 1_700_000_000_000L

        val twentyMinExpireSec = (nowMs + 20L * 60_000L) / 1000L
        assertEquals(
            nowMs + 15L * 60_000L,
            FastStreamResolver.computeExpiresAtMs(
                "https://rr1.googlevideo.com/videoplayback?expire=$twentyMinExpireSec&itag=140",
                nowMs
            )
        )

        val sixHourExpireSec = (nowMs + 6L * 3600_000L) / 1000L
        assertEquals(
            nowMs + FastStreamResolver.CACHE_TTL_MS,
            FastStreamResolver.computeExpiresAtMs(
                "https://rr1.googlevideo.com/videoplayback?expire=$sixHourExpireSec&itag=140",
                nowMs
            )
        )

        val imminentExpireSec = (nowMs + 120_000L) / 1000L
        assertEquals(
            nowMs + 60_000L,
            FastStreamResolver.computeExpiresAtMs(
                "https://rr1.googlevideo.com/videoplayback?expire=$imminentExpireSec",
                nowMs
            )
        )

        assertEquals(
            nowMs + FastStreamResolver.CACHE_TTL_MS,
            FastStreamResolver.computeExpiresAtMs("https://rr1.googlevideo.com/videoplayback", nowMs)
        )
    }

    @Test
    fun `resolveStreamUrl caches NewPipe primary response and supports invalidate and clearAll`() = runTest {
        val primaryCalls = AtomicInteger(0)
        val fallbackCalls = AtomicInteger(0)
        var nowMs = 1_700_000_000_000L

        val resolver = FastStreamResolver(
            primaryResolver = {
                val n = primaryCalls.incrementAndGet()
                Result.success("https://rr1.googlevideo.com/videoplayback?call=$n&expire=${nowMs / 1000 + 3600}")
            },
            fallbackResolver = {
                fallbackCalls.incrementAndGet()
                Result.failure(AssertionError("Fallback should not be called when NewPipe succeeds"))
            },
            clockMs = { nowMs }
        )

        val first = resolver.resolveStreamUrl("https://www.youtube.com/watch?v=J241ajUV3wE")
        val second = resolver.resolveStreamUrl("J241ajUV3wE")

        assertTrue(first.isSuccess)
        assertEquals(first.getOrNull(), second.getOrNull())
        assertEquals(1, primaryCalls.get())
        assertEquals(0, fallbackCalls.get())

        resolver.invalidate("J241ajUV3wE")
        nowMs += 1_000L
        val third = resolver.resolveStreamUrl("https://www.youtube.com/watch?v=J241ajUV3wE")
        assertTrue(third.getOrNull()!!.contains("call=2"))
        assertEquals(2, primaryCalls.get())

        resolver.clearAll()
        val fourth = resolver.resolveStreamUrl("J241ajUV3wE")
        assertTrue(fourth.getOrNull()!!.contains("call=3"))
        assertEquals(3, primaryCalls.get())
    }

    @Test
    fun `concurrent resolveStreamUrl calls deduplicate into a single primary resolution`() = runTest {
        val primaryCalls = AtomicInteger(0)

        val resolver = FastStreamResolver(
            primaryResolver = {
                delay(60)
                primaryCalls.incrementAndGet()
                Result.success("https://rr1.googlevideo.com/videoplayback?dedup=1")
            },
            fallbackResolver = { Result.failure(AssertionError("Fallback should not run")) }
        )

        val results = (1..5).map {
            async { resolver.resolveStreamUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ") }
        }.awaitAll()

        assertTrue(results.all { it.getOrNull() == "https://rr1.googlevideo.com/videoplayback?dedup=1" })
        assertEquals(1, primaryCalls.get())
    }

    @Test
    fun `falls back to yt-dlp only when NewPipe primary fails and never caches failures`() = runTest {
        val primaryCalls = AtomicInteger(0)
        val fallbackCalls = AtomicInteger(0)

        val resolver = FastStreamResolver(
            primaryResolver = {
                primaryCalls.incrementAndGet()
                Result.failure(IllegalStateException("NewPipe temporary error"))
            },
            fallbackResolver = {
                val n = fallbackCalls.incrementAndGet()
                if (n == 1) Result.failure(IllegalStateException("yt-dlp failed"))
                else Result.success("https://fallback.example/stream?n=$n")
            }
        )

        val first = resolver.resolveStreamUrl("https://www.youtube.com/watch?v=kJQP7kiw5Fk")
        assertTrue(first.isFailure)

        val second = resolver.resolveStreamUrl("https://www.youtube.com/watch?v=kJQP7kiw5Fk")
        assertEquals("https://fallback.example/stream?n=2", second.getOrNull())
        assertEquals(2, primaryCalls.get())
        assertEquals(2, fallbackCalls.get())
    }
}
