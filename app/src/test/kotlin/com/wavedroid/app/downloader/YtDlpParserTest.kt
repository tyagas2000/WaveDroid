package com.wavedroid.app.downloader

import com.wavedroid.app.domain.model.AudioFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YtDlpParserTest {

    @Test
    fun `isYouTubeUrl and isPlaylistUrl detect valid youtube links`() {
        assertTrue(YtDlpParser.isYouTubeUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertTrue(YtDlpParser.isYouTubeUrl("https://youtu.be/dQw4w9WgXcQ"))
        assertTrue(YtDlpParser.isYouTubeUrl("https://music.youtube.com/playlist?list=PL12345"))
        assertFalse(YtDlpParser.isYouTubeUrl("Daft Punk Get Lucky"))

        assertTrue(YtDlpParser.isPlaylistUrl("https://www.youtube.com/playlist?list=PL123456"))
        assertTrue(YtDlpParser.isPlaylistUrl("https://www.youtube.com/watch?v=abc&list=PL123456"))
        assertFalse(YtDlpParser.isPlaylistUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
    }

    @Test
    fun `parseFlatSearchNdjson parses multiple search entries and skips deleted videos`() {
        val ndjson = """
            {"id":"vid1","title":"Song One","channel":"Artist A","duration":215,"url":"https://www.youtube.com/watch?v=vid1"}
            {"id":"vid2","title":"[Deleted video]","uploader":"Unknown","duration":100}
            {"id":"vid3","title":"Song Two","uploader":"Artist B","duration":180,"thumbnails":[{"url":"https://i.ytimg.com/vi/vid3/hq.jpg"}]}
        """.trimIndent()

        val parsed = YtDlpParser.parseFlatSearchNdjson(ndjson)
        assertEquals(2, parsed.size)
        assertEquals("vid1", parsed[0].id)
        assertEquals("Artist A", parsed[0].artist)
        assertEquals(215L, parsed[0].durationSeconds)
        assertEquals("vid3", parsed[1].id)
        assertEquals("https://i.ytimg.com/vi/vid3/hq.jpg", parsed[1].thumbnailUrl)
    }

    @Test
    fun `parsePlaylistNdjson extracts playlist title and entries`() {
        val ndjson = """
            {"_type":"playlist","title":"Chill Vibes","entries":[{"id":"p1","title":"Track 1","channel":"Ch1","duration":200},{"id":"p2","title":"Track 2","channel":"Ch2","duration":240}]}
        """.trimIndent()

        val info = YtDlpParser.parsePlaylistNdjson(ndjson, "https://youtube.com/playlist?list=PL1")
        assertEquals("Chill Vibes", info.title)
        assertEquals(2, info.items.size)
        assertEquals("Track 1", info.items[0].title)
        assertEquals("Track 2", info.items[1].title)
    }

    @Test
    fun `parseSingleVideoFormats calculates exact and estimated sizes for M4A Opus and MP3`() {
        val singleJson = """
            {
              "id": "track99",
              "title": "Test Track",
              "artist": "Test Artist",
              "duration": 200,
              "formats": [
                {"ext":"mp4","vcodec":"avc1","acodec":"none","filesize":50000000},
                {"ext":"m4a","vcodec":"none","acodec":"mp4a.40.2","abr":128,"filesize":3250000},
                {"ext":"webm","vcodec":"none","acodec":"opus","abr":160,"filesize_approx":4100000}
              ]
            }
        """.trimIndent()

        val (track, options) = YtDlpParser.parseSingleVideoFormats(singleJson)
        assertNotNull(track)
        assertEquals("track99", track?.id)
        assertEquals(5, options.size)

        val m4a = options.first { it.format == AudioFormat.M4A }
        assertEquals(3_250_000L, m4a.estimatedBytes)

        val opus = options.first { it.format == AudioFormat.OPUS }
        assertEquals(4_100_000L, opus.estimatedBytes)

        val mp3High = options.first { it.format == AudioFormat.MP3 && it.bitrateKbps == 320 }
        // 320 * 1000 / 8 * 200 = 8_000_000 + 150_000 = 8_150_000
        assertEquals(8_150_000L, mp3High.estimatedBytes)
    }

    @Test
    fun `parseProgressLine extracts percent total bytes and speed`() {
        val line = "[download]  45.0% of 4.00MiB at 1.25MiB/s ETA 00:02"
        val parsed = YtDlpParser.parseProgressLine(line)
        assertNotNull(parsed)
        assertEquals(45.0f, parsed!!.percent, 0.01f)
        assertEquals(4L * 1024L * 1024L, parsed.totalBytes)
        assertEquals("1.25MiB/s", parsed.speedText)
        assertFalse(parsed.isConverting)

        val ffmpegLine = "[ExtractAudio] Destination: /tmp/abc.mp3"
        val converting = YtDlpParser.parseProgressLine(ffmpegLine)
        assertNotNull(converting)
        assertTrue(converting!!.isConverting)
    }
}
