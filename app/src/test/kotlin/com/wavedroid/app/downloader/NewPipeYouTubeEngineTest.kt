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
    fun `buildFormatOptions computes bitrates and sizes for M4A, Opus, and MP3 variants`() {
        val options = NewPipeYouTubeEngine.buildFormatOptions(
            durationSeconds = 200L,
            audioCandidates = listOf(
                NewPipeYouTubeEngine.AudioStreamCandidate(
                    url = "https://example.com/m4a",
                    isM4a = true,
                    bitrateBps = 192_000,
                    isOpus = false
                ),
                NewPipeYouTubeEngine.AudioStreamCandidate(
                    url = "https://example.com/opus",
                    isM4a = false,
                    bitrateBps = 160_000,
                    isOpus = true
                )
            )
        )

        assertEquals(5, options.size)
        val m4a = options.first { it.format == AudioFormat.M4A }
        val opus = options.first { it.format == AudioFormat.OPUS }
        val mp3320 = options.first { it.format == AudioFormat.MP3 && it.bitrateKbps == 320 }

        assertEquals(192, m4a.bitrateKbps)
        assertEquals(4_800_000L, m4a.estimatedBytes)
        assertEquals(160, opus.bitrateKbps)
        assertEquals(4_000_000L, opus.estimatedBytes)
        assertEquals(8_150_000L, mp3320.estimatedBytes)
        assertTrue(options.any { it.format == AudioFormat.MP3 && it.bitrateKbps == 128 })
    }
}
