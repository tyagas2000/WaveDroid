package com.wavedroid.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeStreamHeadersTest {

    @Test
    fun `googlevideo playback url with VISIONOS at offset 0 injects User-Agent and open-ended Range`() {
        val url = "https://rr3---sn-4g5e6nsz.googlevideo.com/videoplayback?expire=1800000000&c=VISIONOS&itag=140"
        val headers = YouTubeStreamHeaders.buildRequestHeaders(
            url = url,
            position = 0L,
            length = YouTubeStreamHeaders.LENGTH_UNSET
        )

        assertEquals(YouTubeStreamHeaders.VISIONOS_USER_AGENT, headers["User-Agent"])
        assertEquals("bytes=0-", headers["Range"])
    }

    @Test
    fun `seeking with positive position keeps VISIONOS User-Agent but omits synthetic Range`() {
        val url = "https://rr3---sn-4g5e6nsz.googlevideo.com/videoplayback?c=VISIONOS&itag=140"
        val headers = YouTubeStreamHeaders.buildRequestHeaders(
            url = url,
            position = 65536L,
            length = YouTubeStreamHeaders.LENGTH_UNSET
        )

        assertEquals(YouTubeStreamHeaders.VISIONOS_USER_AGENT, headers["User-Agent"])
        assertFalse(headers.containsKey("Range"))
    }

    @Test
    fun `manifest m3u8 url with VISIONOS adds User-Agent and does not inject Range`() {
        val url = "https://manifest.googlevideo.com/api/manifest/hls_variant/expire/1800000000/c/VISIONOS/file/index.m3u8?c=VISIONOS"
        val headers = YouTubeStreamHeaders.buildRequestHeaders(
            url = url,
            position = 0L,
            length = YouTubeStreamHeaders.LENGTH_UNSET
        )

        assertEquals(YouTubeStreamHeaders.VISIONOS_USER_AGENT, headers["User-Agent"])
        assertFalse(headers.containsKey("Range"))
    }

    @Test
    fun `existing Range header is preserved`() {
        val url = "https://rr3---sn-4g5e6nsz.googlevideo.com/videoplayback?c=VISIONOS&itag=140"
        val headers = YouTubeStreamHeaders.buildRequestHeaders(
            url = url,
            position = 0L,
            length = YouTubeStreamHeaders.LENGTH_UNSET,
            existingHeaders = mapOf("range" to "bytes=0-4095", "X-Custom" to "1")
        )

        assertEquals(YouTubeStreamHeaders.VISIONOS_USER_AGENT, headers["User-Agent"])
        assertEquals("bytes=0-4095", headers["range"])
        assertFalse(headers.containsKey("Range"))
        assertEquals("1", headers["X-Custom"])
    }

    @Test
    fun `non-googlevideo urls are left untouched`() {
        val existing = mapOf("User-Agent" to "CustomAgent", "Authorization" to "Bearer abc")
        val headers = YouTubeStreamHeaders.buildRequestHeaders(
            url = "https://cdn.example.com/audio/track.m4a",
            position = 0L,
            length = YouTubeStreamHeaders.LENGTH_UNSET,
            existingHeaders = existing
        )

        assertEquals(existing, headers)
        assertTrue(headers.size == 2)
    }
}
