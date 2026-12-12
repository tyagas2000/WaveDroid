package com.wavedroid.app.player

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioCacheManagerTest {

    @Test
    fun `normalizeCacheLimitMb maps any input to supported cache buckets`() {
        assertEquals(64, AudioCacheManager.normalizeCacheLimitMb(16))
        assertEquals(64, AudioCacheManager.normalizeCacheLimitMb(64))
        assertEquals(256, AudioCacheManager.normalizeCacheLimitMb(128))
        assertEquals(256, AudioCacheManager.normalizeCacheLimitMb(256))
        assertEquals(512, AudioCacheManager.normalizeCacheLimitMb(512))
        assertEquals(1024, AudioCacheManager.normalizeCacheLimitMb(1024))
        assertEquals(1024, AudioCacheManager.normalizeCacheLimitMb(4096))
    }
}
