package com.wavedroid.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackOnlineTest {

    @Test
    fun `Track isOnline identifies http and https URIs while excluding local URIs`() {
        val onlineHttps = Track(
            id = "online_abc",
            title = "Song",
            artist = "Artist",
            contentUri = "https://www.youtube.com/watch?v=abc"
        )
        val onlineHttp = Track(
            id = "online_def",
            title = "Song 2",
            artist = "Artist",
            contentUri = "http://music.youtube.com/watch?v=def"
        )
        val localContent = Track(
            id = "local_1",
            title = "Local",
            artist = "Artist",
            contentUri = "content://media/external/audio/media/42"
        )
        val localFile = Track(
            id = "local_2",
            title = "File",
            artist = "Artist",
            contentUri = "file:///storage/emulated/0/Music/song.m4a"
        )

        assertTrue(onlineHttps.isOnline)
        assertTrue(onlineHttp.isOnline)
        assertFalse(localContent.isOnline)
        assertFalse(localFile.isOnline)
    }

    @Test
    fun `RemoteSearchResult toOnlineTrack and back to RemoteSearchResult preserves metadata`() {
        val remote = RemoteSearchResult(
            id = "dQw4w9WgXcQ",
            url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            title = "Never Gonna Give You Up",
            artist = "Rick Astley",
            durationSeconds = 213L,
            thumbnailUrl = "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg"
        )

        val onlineTrack = remote.toOnlineTrack()
        assertEquals("online_dQw4w9WgXcQ", onlineTrack.id)
        assertEquals("dQw4w9WgXcQ", onlineTrack.sourceId)
        assertEquals("ONLİNE", onlineTrack.formatLabel)
        assertEquals(213_000L, onlineTrack.durationMs)
        assertTrue(onlineTrack.isOnline)

        val convertedBack = onlineTrack.toRemoteSearchResult()
        assertEquals(remote, convertedBack)
    }

    @Test
    fun `Track toRemoteSearchResult returns null for local tracks and reconstructs fallback URL if blank`() {
        val localTrack = Track(
            id = "loc_1",
            sourceId = "dQw4w9WgXcQ",
            title = "Downloaded Song",
            artist = "Rick Astley",
            contentUri = "content://media/external/audio/media/99"
        )
        assertNull(localTrack.toRemoteSearchResult())

        val blankUrlRemote = RemoteSearchResult(
            id = "J241ajUV3wE",
            url = "",
            title = "Test",
            artist = "Artist",
            durationSeconds = 120L
        )
        val online = blankUrlRemote.toOnlineTrack()
        assertEquals("https://www.youtube.com/watch?v=J241ajUV3wE", online.contentUri)
        assertTrue(online.isOnline)
    }
}
