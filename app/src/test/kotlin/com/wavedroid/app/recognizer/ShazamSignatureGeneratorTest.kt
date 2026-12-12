package com.wavedroid.app.recognizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

class ShazamSignatureGeneratorTest {

    @Test
    fun `signature generator extracts peaks and round-trips through binary CRC32 format`() {
        val generator = ShazamSignatureGenerator()
        val sampleRate = ShazamSignatureGenerator.SAMPLE_RATE_HZ
        val totalSamples = sampleRate * 5 // 5 seconds at 16 kHz
        val samples = ShortArray(totalSamples) { i ->
            val t = i.toDouble() / sampleRate.toDouble()
            // Strong multi-tone chord across multiple Shazam frequency bands (400 Hz, 900 Hz, 2100 Hz, 4100 Hz)
            val wave =
                0.35 * sin(2.0 * PI * 400.0 * t) +
                    0.30 * sin(2.0 * PI * 900.0 * t) +
                    0.25 * sin(2.0 * PI * 2100.0 * t) +
                    0.20 * sin(2.0 * PI * 4100.0 * t)
            // Modulate amplitude slightly over time so time-domain local peaks trigger cleanly
            val env = 0.55 + 0.45 * sin(2.0 * PI * 3.0 * t)
            (wave * env * 22000.0).roundToInt().coerceIn(-32767, 32767).toShort()
        }

        generator.feedInput(samples)
        val sig = generator.buildSignature()

        assertTrue("Expected peaks > 0, got ${sig.totalPeakCount}", sig.totalPeakCount > 0)
        assertEquals(sampleRate, sig.sampleRateHz)

        val binary = sig.encodeToBinary()
        assertTrue(binary.size > 56)

        val decoded = ShazamSignature.decodeFromBinary(binary)
        assertEquals(sig.sampleRateHz, decoded.sampleRateHz)
        assertEquals(sig.totalPeakCount, decoded.totalPeakCount)

        val uri = sig.encodeToUri()
        assertTrue(uri.startsWith(ShazamSignature.DATA_URI_PREFIX))
    }

    @Test
    fun `ShazamApiClient parses matched track JSON and handles empty no-match responses`() {
        val matchedJson = """
            {
              "matches": [{"id": "123"}],
              "track": {
                "key": "559123",
                "title": "Blinding Lights",
                "subtitle": "The Weeknd",
                "url": "https://www.shazam.com/track/559123",
                "images": {
                  "coverarthq": "https://is1-ssl.mzstatic.com/image/thumb/cover.jpg"
                },
                "sections": [
                  {
                    "type": "SONG",
                    "metadata": [
                      {"title": "Album", "text": "After Hours"}
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val song = ShazamApiClient.parseResponseJson(matchedJson)
        assertNotNull(song)
        assertEquals("559123", song!!.id)
        assertEquals("Blinding Lights", song.title)
        assertEquals("The Weeknd", song.artist)
        assertEquals("After Hours", song.album)
        assertEquals("https://is1-ssl.mzstatic.com/image/thumb/cover.jpg", song.coverUrl)

        val noMatchJson = """{"matches": [], "retryms": 3000}"""
        assertNull(ShazamApiClient.parseResponseJson(noMatchJson))
        assertNull(ShazamApiClient.parseResponseJson(""))
    }
}
