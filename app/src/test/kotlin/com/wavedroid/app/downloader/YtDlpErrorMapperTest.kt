package com.wavedroid.app.downloader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YtDlpErrorMapperTest {

    @Test
    fun `isBotCheckOrAuthError matches exact AW1JMxCU_fU error reported by user`() {
        val raw = "ERROR: [youtube] AW1JMxCU_fU: Sign in to confirm you’re not a bot. This helps protect our community. Use --cookies-from-browser or --cookies for the authentication. See https://github.com/yt-dlp/yt-dlp/wiki/FAQ#how-do-i-pass-cookies-to-yt-dlp for how to manually pass cookies. Also see https://github.com/yt-dlp/yt-dlp/wiki/Extractors#exporting-youtube-cookies for tips on effectively exporting YouTube cookies"

        assertTrue(YtDlpErrorMapper.isBotCheckOrAuthError(raw))
        assertTrue(YtDlpErrorMapper.isBotCheckOrAuthError("Playability status: LOGIN_REQUIRED"))
        assertFalse(YtDlpErrorMapper.isBotCheckOrAuthError("Network timeout while connecting"))
    }

    @Test
    fun `toUserFriendlyMessage distinguishes signed-out and signed-in bot checks`() {
        val raw = "ERROR: [youtube] AW1JMxCU_fU: Sign in to confirm you're not a bot. Use --cookies"

        val signedOutMsg = YtDlpErrorMapper.toUserFriendlyMessage(raw, isYouTubeSignedIn = false)
        assertTrue(signedOutMsg.contains("YouTube Hesabı"))
        assertTrue(signedOutMsg.contains("giriş yapabilirsin"))

        val signedInMsg = YtDlpErrorMapper.toUserFriendlyMessage(raw, isYouTubeSignedIn = true)
        assertTrue(signedInMsg.contains("YouTube Hesabı"))
        assertTrue(signedInMsg.contains("süresi dolmuş"))
    }

    @Test
    fun `toUserFriendlyMessage handles age-restricted, private, unavailable, and strips urls`() {
        val ageMsg = YtDlpErrorMapper.toUserFriendlyMessage(
            "Sign in to confirm your age. This video may be inappropriate",
            isYouTubeSignedIn = false
        )
        assertTrue(ageMsg.contains("yaş kısıtlamalı"))
        assertTrue(ageMsg.contains("YouTube Hesabı"))

        assertEquals(
            "Bu video gizli olduğu için oynatılamıyor.",
            YtDlpErrorMapper.toUserFriendlyMessage("ERROR: [youtube] xyz: Private video", isYouTubeSignedIn = false)
        )
        assertEquals(
            "Bu video şu anda kullanılamıyor.",
            YtDlpErrorMapper.toUserFriendlyMessage("ERROR: [youtube] xyz: Video unavailable", isYouTubeSignedIn = false)
        )

        val cleaned = YtDlpErrorMapper.toUserFriendlyMessage(
            "ERROR: [youtube] abc123: Upstream connection reset. See https://github.com/yt-dlp/yt-dlp/wiki/FAQ",
            isYouTubeSignedIn = false
        )
        assertEquals("Upstream connection reset", cleaned)
        assertFalse(cleaned.contains("https://"))

        assertEquals(
            "Online akış başlatılamadı.",
            YtDlpErrorMapper.toUserFriendlyMessage(null, isYouTubeSignedIn = false)
        )
    }
}
