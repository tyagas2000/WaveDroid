package com.wavedroid.app.downloader

import com.wavedroid.app.domain.model.AudioFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewPipeYouTubeEngineTest {

    @Test
    fun `pickBestAudioStreamUrl prefers highest bitrate m4a, then opus, hls, and progressive video`() {
        val candidates = listOf(
            NewPipeYouTubeEngine.AudioStreamCandidate(
                url = "https://rr1.googlevideo.com/audio_opus_160",
                isM4a = false,
                bitrateBps = 160_000,
                isOpus = true
            ),
            NewPipeYouTubeEngine.AudioStreamCandidate(
                url = "https://rr1.googlevideo.com/audio_m4a_128",
                isM4a = true,
                bitrateBps = 128_000,
                isOpus = false
            ),
            NewPipeYouTubeEngine.AudioStreamCandidate(
                url = "https://rr1.googlevideo.com/audio_m4a_256",
                isM4a = true,
                bitrateBps = 256_000,
                isOpus = false
            )
        )

        assertEquals(
            "https://rr1.googlevideo.com/audio_m4a_256",
            NewPipeYouTubeEngine.pickBestAudioStreamUrl(candidates, "https://hls.example/m.m3u8", "https://vid.example/v.mp4")
        )

        val opusOnly = listOf(candidates[0])
        assertEquals(
            "https://rr1.googlevideo.com/audio_opus_160",
            NewPipeYouTubeEngine.pickBestAudioStreamUrl(opusOnly, null, null)
        )

        assertEquals(
            "https://hls.example/m.m3u8",
            NewPipeYouTubeEngine.pickBestAudioStreamUrl(emptyList(), "https://hls.example/m.m3u8", "https://vid.example/v.mp4")
        )

        assertEquals(
            "https://vid.example/v.mp4",
            NewPipeYouTubeEngine.pickBestAudioStreamUrl(emptyList(), null, "https://vid.example/v.mp4")
        )

        assertNull(NewPipeYouTubeEngine.pickBestAudioStreamUrl(emptyList(), null, null))
    }

    @Test
    fun `pickBestThumbnailUrl chooses highest resolution http image`() {
        val thumbs = listOf(
            "ftp://invalid.example/small.jpg" to 9999,
            "https://i.ytimg.com/vi/abc/hqdefault.jpg" to 480,
            "https://i.ytimg.com/vi/abc/maxresdefault.jpg" to 1280
        )
        assertEquals(
            "https://i.ytimg.com/vi/abc/maxresdefault.jpg",
            NewPipeYouTubeEngine.pickBestThumbnailUrl(thumbs)
        )
        assertNull(NewPipeYouTubeEngine.pickBestThumbnailUrl(emptyList()))
    }

    @Test
    fun `buildFormatOptions computes bitrates and sizes for M4A and Opus variants`() {
        val options = NewPipeYouTubeEngine.buildFormatOptions(
            durationSeconds = 200L,
            audioCandidates = listOf(
                NewPipeYouTubeEngine.AudioStreamCandidate(
                    url = "https://example.com/m4a",
                    isM4a = true,
                    bitrateBps = 192_000,
                    isOpus = false,
                    contentLengthBytes = 4_950_000L
                ),
                NewPipeYouTubeEngine.AudioStreamCandidate(
                    url = "https://example.com/opus",
                    isM4a = false,
                    bitrateBps = 160_000,
                    isOpus = true
                )
            )
        )

        assertEquals(2, options.size)
        val m4a = options.first { it.format == AudioFormat.M4A }
        val opus = options.first { it.format == AudioFormat.OPUS }

        assertEquals(192, m4a.bitrateKbps)
        assertEquals(4_950_000L, m4a.estimatedBytes)
        assertEquals(160, opus.bitrateKbps)
        assertEquals(4_000_000L, opus.estimatedBytes)
        assertTrue(!m4a.requiresTranscode && !opus.requiresTranscode)
    }

    @Test
    fun `pickDownloadStream selects requested codec and falls back cleanly`() {
        val candidates = listOf(
            NewPipeYouTubeEngine.AudioStreamCandidate(
                url = "https://rr1.googlevideo.com/m4a_128",
                isM4a = true,
                bitrateBps = 128_000,
                isOpus = false,
                contentLengthBytes = 3_100_000L,
                extension = "m4a",
                mimeType = "audio/mp4"
            ),
            NewPipeYouTubeEngine.AudioStreamCandidate(
                url = "https://rr1.googlevideo.com/opus_160",
                isM4a = false,
                bitrateBps = 160_000,
                isOpus = true,
                contentLengthBytes = 3_800_000L,
                extension = "webm",
                mimeType = "audio/webm"
            )
        )

        val pickedM4a = NewPipeYouTubeEngine.pickDownloadStream(candidates, AudioFormat.M4A)
        assertEquals("https://rr1.googlevideo.com/m4a_128", pickedM4a?.url)
        assertEquals("m4a", pickedM4a?.extension)
        assertEquals(3_100_000L, pickedM4a?.contentLengthBytes)

        val pickedOpus = NewPipeYouTubeEngine.pickDownloadStream(candidates, AudioFormat.OPUS)
        assertEquals("https://rr1.googlevideo.com/opus_160", pickedOpus?.url)
        assertEquals("webm", pickedOpus?.extension)
        assertEquals(160, pickedOpus?.bitrateKbps)

        val fallbackOnlyM4a = NewPipeYouTubeEngine.pickDownloadStream(listOf(candidates[0]), AudioFormat.OPUS)
        assertEquals("https://rr1.googlevideo.com/m4a_128", fallbackOnlyM4a?.url)
    }
}
