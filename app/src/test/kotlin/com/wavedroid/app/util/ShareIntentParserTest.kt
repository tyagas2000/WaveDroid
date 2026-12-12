package com.wavedroid.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareIntentParserTest {

    @Test
    fun `extractYouTubeUrl extracts url from youtube share text`() {
        val text = "Bu şarkıyı dinle! https://youtu.be/dQw4w9WgXcQ?si=test123"
        assertEquals(
            "https://youtu.be/dQw4w9WgXcQ?si=test123",
            ShareIntentParser.extractYouTubeUrl(text)
        )
    }

    @Test
    fun `extractYouTubeUrl supports youtube music and playlist urls`() {
        val musicText = "https://music.youtube.com/playlist?list=PLabcdef123."
        assertEquals(
            "https://music.youtube.com/playlist?list=PLabcdef123",
            ShareIntentParser.extractYouTubeUrl(musicText)
        )
    }

    @Test
    fun `extractYouTubeUrl returns null for non youtube text`() {
        assertNull(ShareIntentParser.extractYouTubeUrl("Merhaba dünya"))
        assertNull(ShareIntentParser.extractYouTubeUrl("https://open.spotify.com/track/123"))
        assertNull(ShareIntentParser.extractYouTubeUrl(null))
    }
}
