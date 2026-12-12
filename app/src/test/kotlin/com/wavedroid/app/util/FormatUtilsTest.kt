package com.wavedroid.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatUtilsTest {

    @Test
    fun `formatDurationMs formats minutes and hours properly`() {
        assertEquals("0:00", FormatUtils.formatDurationMs(0L))
        assertEquals("3:25", FormatUtils.formatDurationMs(205_000L))
        assertEquals("1:01:05", FormatUtils.formatDurationMs(3_665_000L))
    }

    @Test
    fun `formatFileSize formats KB MB and GB properly`() {
        assertEquals("Bilinmiyor", FormatUtils.formatFileSize(0L))
        assertEquals("500 KB", FormatUtils.formatFileSize(512_000L))
        assertEquals("4.5 MB", FormatUtils.formatFileSize((4.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun `formatViewCount formats thousands millions and billions cleanly`() {
        assertEquals("", FormatUtils.formatViewCount(null))
        assertEquals("850", FormatUtils.formatViewCount(850L))
        assertEquals("12 B", FormatUtils.formatViewCount(12_400L))
        assertEquals("3.5 M", FormatUtils.formatViewCount(3_500_000L))
        assertEquals("1.2 Mr", FormatUtils.formatViewCount(1_200_000_000L))
    }

    @Test
    fun `sanitizeFileName removes illegal filesystem characters`() {
        val cleaned = FormatUtils.sanitizeFileName("Artist / Track: *Live* <2026>?")
        assertEquals("Artist _ Track_ _Live_ _2026__", cleaned)
        assertEquals("WaveDroid_Track", FormatUtils.sanitizeFileName("   "))
    }
}
