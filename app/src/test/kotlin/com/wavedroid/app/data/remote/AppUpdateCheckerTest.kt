package com.wavedroid.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun `isNewerVersion compares semantic version tags accurately`() {
        assertTrue(AppUpdateChecker.isNewerVersion("v1.1.0", "1.0.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("v2.0.0", "1.9.9"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.1.1", "v1.1.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("v1.1.0", "1.1.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("v1.0.0", "1.1.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("invalid", "1.0.0"))
    }

    @Test
    fun `parseReleaseJson extracts release tag notes and APK asset url`() {
        val sampleJson = """
            {
              "tag_name": "v1.2.0",
              "html_url": "https://github.com/tyagas2000/WaveDroid/releases/tag/v1.2.0",
              "body": "Added Shazam recognition and custom themes.",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 120,
                  "browser_download_url": "https://github.com/tyagas2000/WaveDroid/releases/download/v1.2.0/checksums.txt"
                },
                {
                  "name": "WaveDroid-v1.2.0.apk",
                  "size": 4100000,
                  "browser_download_url": "https://github.com/tyagas2000/WaveDroid/releases/download/v1.2.0/WaveDroid-v1.2.0.apk"
                }
              ]
            }
        """.trimIndent()

        val info = AppUpdateChecker.parseReleaseJson(sampleJson, "1.1.0")
        assertTrue(info.isUpdateAvailable)
        assertEquals("1.2.0", info.latestVersion)
        assertEquals("1.1.0", info.currentVersion)
        assertNotNull(info.apkDownloadUrl)
        assertTrue(info.apkDownloadUrl!!.endsWith("WaveDroid-v1.2.0.apk"))
        assertEquals(4100000L, info.apkSizeBytes)
    }
}
