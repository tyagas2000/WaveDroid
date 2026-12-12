package com.wavedroid.app.downloader

import com.wavedroid.app.player.YouTubeStreamHeaders
import kotlinx.coroutines.runBlocking
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * Live end-to-end verification using real NewPipe Extractor (v0.27.1) + OkHttp
 * for YouTube search, stream URL extraction, and googlevideo CDN chunk delivery.
 * Skipped during standard offline unit test runs unless -DrunLiveYouTubeTests=true is passed.
 */
class FastStreamResolverLiveTest {

    @Test
    fun `live NewPipe Extractor search and audio stream extraction across real music videos`() = runBlocking {
        Assume.assumeTrue(
            "Skipping live network test (pass -DrunLiveYouTubeTests=true to enable)",
            java.lang.Boolean.getBoolean("runLiveYouTubeTests")
        )

        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .build()

        val newPipeEngine = NewPipeYouTubeEngine(NewPipeOkHttpDownloader(okHttpClient))
        newPipeEngine.ensureInitialized()

        val resolver = FastStreamResolver(
            primaryResolver = { url -> newPipeEngine.extractAudioStreamUrl(url) },
            fallbackResolver = { videoUrl ->
                Result.failure(AssertionError("yt-dlp fallback was invoked for $videoUrl; NewPipe primary must succeed"))
            }
        )

        // 1. Live YouTube Search via NewPipe Extractor
        val searchStartNs = System.nanoTime()
        val searchRes = newPipeEngine.search("lofi hip hop", limit = 10)
        val searchMs = (System.nanoTime() - searchStartNs) / 1_000_000L
        assertTrue("Live NewPipe search failed: ${searchRes.exceptionOrNull()}", searchRes.isSuccess)
        val items = searchRes.getOrThrow()
        assertTrue("Expected non-empty search results", items.isNotEmpty())
        assertTrue("Search titles blank", items.all { it.title.isNotBlank() && it.url.startsWith("http") })
        println("LIVE_NEWPIPE_SEARCH | count=${items.size} | latency=${searchMs}ms | sample='${items.first().title}'")

        // 2. Live Audio Stream Extraction + googlevideo CDN Verification
        val videoUrls = listOf(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://www.youtube.com/watch?v=kJQP7kiw5Fk"
        )

        for (videoUrl in videoUrls) {
            val coldStartNs = System.nanoTime()
            val resolved = resolver.resolveStreamUrl(videoUrl)
            val coldMs = (System.nanoTime() - coldStartNs) / 1_000_000L
            assertTrue("NewPipe extraction failed for $videoUrl: ${resolved.exceptionOrNull()}", resolved.isSuccess)
            val streamUrl = resolved.getOrThrow()
            assertTrue("Cold latency ${coldMs}ms unexpectedly high for $videoUrl", coldMs < 5_000L)

            val warmStartNs = System.nanoTime()
            val warmResolved = resolver.resolveStreamUrl(videoUrl)
            val warmMs = (System.nanoTime() - warmStartNs) / 1_000_000L
            assertEquals(streamUrl, warmResolved.getOrThrow())
            assertTrue("Warm cache hit ${warmMs}ms exceeded 20ms", warmMs < 20L)

            val headers = YouTubeStreamHeaders.buildRequestHeaders(
                url = streamUrl,
                position = 0L,
                length = YouTubeStreamHeaders.LENGTH_UNSET
            )

            val reqBuilder = Request.Builder().url(streamUrl).get()
            headers.forEach { (k, v) -> reqBuilder.header(k, v) }

            val cdnStartNs = System.nanoTime()
            okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val cdnMs = (System.nanoTime() - cdnStartNs) / 1_000_000L
                if (resp.code !in listOf(200, 206)) {
                    println("DEBUG_403 url=$videoUrl streamUrl=${streamUrl.take(180)} reqHeaders=$headers respCode=${resp.code}")
                }
                assertTrue("Unexpected HTTP ${resp.code} from CDN for $videoUrl", resp.code in listOf(200, 206))
                val body = resp.body!!
                val bytes = ByteArray(65_536)
                var totalRead = 0
                body.byteStream().use { input ->
                    while (totalRead < bytes.size) {
                        val n = input.read(bytes, totalRead, bytes.size - totalRead)
                        if (n <= 0) break
                        totalRead += n
                    }
                }
                assertTrue("Expected at least 16KB chunk from CDN, got $totalRead", totalRead >= 16_384)
                println(
                    "LIVE_NEWPIPE_STREAM | url=$videoUrl | cold=${coldMs}ms | warm=${warmMs}ms | " +
                        "cdnFirstChunk=${cdnMs}ms (HTTP ${resp.code}, ${totalRead}B)"
                )
            }
        }
    }
}
