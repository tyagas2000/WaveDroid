package com.wavedroid.app.domain.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun `parse extracts sorted timestamps and multi-timestamp lines`() {
        val raw = """
            [ti:Test Song]
            [00:15.50]Second line
            [00:05.00][00:45.250]Repeated chorus
        """.trimIndent()

        val parsed = LrcParser.parse(raw)
        assertEquals(3, parsed.size)
        assertEquals(5_000L, parsed[0].timeMs)
        assertEquals("Repeated chorus", parsed[0].text)
        assertEquals(15_500L, parsed[1].timeMs)
        assertEquals("Second line", parsed[1].text)
        assertEquals(45_250L, parsed[2].timeMs)
        assertEquals("Repeated chorus", parsed[2].text)
    }

    @Test
    fun `isSyncedLrc detects valid lrc vs plain lyrics`() {
        assertTrue(LrcParser.isSyncedLrc("[00:10.00]Hello world"))
        assertFalse(LrcParser.isSyncedLrc("Just plain lyrics without timestamps"))
        assertFalse(LrcParser.isSyncedLrc(null))
    }

    @Test
    fun `activeLineIndex tracks playback position accurately`() {
        val lines = listOf(
            LrcLine(5_000L, "Line 1"),
            LrcLine(12_000L, "Line 2"),
            LrcLine(25_000L, "Line 3")
        )
        assertEquals(-1, LrcParser.activeLineIndex(lines, 2_000L))
        assertEquals(0, LrcParser.activeLineIndex(lines, 5_000L))
        assertEquals(0, LrcParser.activeLineIndex(lines, 11_999L))
        assertEquals(1, LrcParser.activeLineIndex(lines, 15_000L))
        assertEquals(2, LrcParser.activeLineIndex(lines, 30_000L))
    }
}
