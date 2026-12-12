package com.wavedroid.app.downloader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeCookieStoreTest {

    @Test
    fun `mergeCookieHeaders parses and overrides duplicates safely`() {
        val merged = YouTubeCookieStore.mergeCookieHeaders(
            "PREF=f6=400; SID=old_sid; VISITOR_INFO1_LIVE=xyz",
            "SID=new_sid; SAPISID=12345/abc; empty=; malformed_part"
        )

        assertEquals("f6=400", merged["PREF"])
        assertEquals("new_sid", merged["SID"])
        assertEquals("12345/abc", merged["SAPISID"])
        assertEquals("xyz", merged["VISITOR_INFO1_LIVE"])
        assertFalse(merged.containsKey("empty"))
        assertFalse(merged.containsKey("malformed_part"))
    }

    @Test
    fun `hasAuthCookies detects required YouTube session cookies`() {
        assertTrue(YouTubeCookieStore.hasAuthCookies("PREF=1; SAPISID=abc/def"))
        assertTrue(YouTubeCookieStore.hasAuthCookies("__Secure-3PAPISID=tok123"))
        assertTrue(YouTubeCookieStore.hasAuthCookies("LOGIN_INFO=AFmmF2swRQIhAI"))
        assertTrue(YouTubeCookieStore.hasAuthCookies(mapOf("SID" to "sid_val")))

        assertFalse(YouTubeCookieStore.hasAuthCookies("PREF=1; VISITOR_INFO1_LIVE=anon"))
        assertFalse(YouTubeCookieStore.hasAuthCookies(null as String?))
        assertFalse(YouTubeCookieStore.hasAuthCookies(""))
        assertFalse(YouTubeCookieStore.hasAuthCookies(mapOf("SID" to "   ")))
    }

    @Test
    fun `formatNetscapeCookies writes valid 7-column header and sanitizes control chars`() {
        val output = YouTubeCookieStore.formatNetscapeCookies(
            cookies = linkedMapOf(
                "SID" to "val1",
                "SAPISID" to "val2\tbad\nline"
            ),
            domain = ".youtube.com",
            expiresEpochSec = 1_900_000_000L
        )

        val lines = output.trimEnd('\n').lines()
        assertEquals("# Netscape HTTP Cookie File", lines[0])
        assertEquals(".youtube.com\tTRUE\t/\tTRUE\t1900000000\tSID\tval1", lines[1])
        assertEquals(".youtube.com\tTRUE\t/\tTRUE\t1900000000\tSAPISID\tval2badline", lines[2])
        assertTrue(YouTubeCookieStore.isValidNetscapeCookieFile(output))
    }

    @Test
    fun `isValidNetscapeCookieFile validates Netscape auth lines and rejects invalid files`() {
        val validHttpOnly = """
            # Netscape HTTP Cookie File
            #HttpOnly_.youtube.com	TRUE	/	TRUE	1900000000	LOGIN_INFO	secret_token
        """.trimIndent()
        assertTrue(YouTubeCookieStore.isValidNetscapeCookieFile(validHttpOnly))

        val missingAuthCookie = """
            # Netscape HTTP Cookie File
            .youtube.com	TRUE	/	TRUE	1900000000	PREF	tz=Europe.Istanbul
        """.trimIndent()
        assertFalse(YouTubeCookieStore.isValidNetscapeCookieFile(missingAuthCookie))

        val malformedColumns = """
            # Netscape HTTP Cookie File
            .youtube.com	TRUE	/	SID	token
        """.trimIndent()
        assertFalse(YouTubeCookieStore.isValidNetscapeCookieFile(malformedColumns))
        assertFalse(YouTubeCookieStore.isValidNetscapeCookieFile(""))
    }

    @Test
    fun `parseNetscapeToCookieHeader extracts cookie pairs including HttpOnly rows`() {
        val content = """
            # Netscape HTTP Cookie File
            .youtube.com	TRUE	/	TRUE	1900000000	PREF	f6=400
            #HttpOnly_.youtube.com	TRUE	/	TRUE	1900000000	LOGIN_INFO	tok_abc
            .youtube.com	TRUE	/	TRUE	1900000000	SAPISID	sapi_123
        """.trimIndent()

        assertEquals(
            "PREF=f6=400; LOGIN_INFO=tok_abc; SAPISID=sapi_123",
            YouTubeCookieStore.parseNetscapeToCookieHeader(content)
        )
        assertEquals(null, YouTubeCookieStore.parseNetscapeToCookieHeader("# only comment\n"))
    }
}
