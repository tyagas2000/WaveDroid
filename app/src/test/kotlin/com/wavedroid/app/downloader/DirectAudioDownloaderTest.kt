package com.wavedroid.app.downloader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectAudioDownloaderTest {

    @Test
    fun `parseContentRangeTotal extracts total length and rejects wildcards`() {
        assertEquals(
            5_242_880L,
            DirectAudioDownloader.parseContentRangeTotal("bytes 0-1048575/5242880")
        )
        assertEquals(
            12_345_678L,
            DirectAudioDownloader.parseContentRangeTotal("BYTES 1048576-2097151/12345678")
        )
        assertNull(DirectAudioDownloader.parseContentRangeTotal("bytes 0-100/*"))
        assertNull(DirectAudioDownloader.parseContentRangeTotal("bytes 0-100/0"))
        assertNull(DirectAudioDownloader.parseContentRangeTotal(null))
        assertNull(DirectAudioDownloader.parseContentRangeTotal(""))
    }

    @Test
    fun `formatSpeedText formats positive speeds and hides zero`() {
        assertEquals("", DirectAudioDownloader.formatSpeedText(0L))
        assertEquals("", DirectAudioDownloader.formatSpeedText(-50L))
        val kbps = DirectAudioDownloader.formatSpeedText(512_000L)
        assertTrue(kbps.endsWith("/s"))
        val mbps = DirectAudioDownloader.formatSpeedText(2_500_000L)
        assertTrue(mbps.endsWith("/s"))
    }
}
