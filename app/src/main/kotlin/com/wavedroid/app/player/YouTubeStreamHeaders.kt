package com.wavedroid.app.player

import java.net.URI

/**
 * Normalizes HTTP request headers for YouTube CDN stream requests so ExoPlayer
 * avoids initial un-ranged CDN throttling and uses the client User-Agent expected
 * by VISIONOS stream URLs.
 */
object YouTubeStreamHeaders {

    const val VISIONOS_USER_AGENT =
        "com.google.visionos.youtube/1.04(RealityDevice17,1; U; CPU visionOS 26_6_0 like Mac OS X; en_US)"

    const val LENGTH_UNSET = -1L

    fun buildRequestHeaders(
        url: String,
        position: Long,
        length: Long,
        existingHeaders: Map<String, String> = emptyMap()
    ): Map<String, String> {
        val host = runCatching { URI(url).host.orEmpty() }.getOrDefault("")
        if (!host.contains("googlevideo.com", ignoreCase = true)) {
            return existingHeaders.toMap()
        }

        val updated = existingHeaders.toMutableMap()

        if (url.contains("c=VISIONOS", ignoreCase = true)) {
            removeHeaderIgnoreCase(updated, "User-Agent")
            updated["User-Agent"] = VISIONOS_USER_AGENT
        }

        val isPlaybackPath = url.contains("/videoplayback", ignoreCase = true) &&
            !url.contains(".m3u8", ignoreCase = true)
        val hasRange = updated.keys.any { it.equals("Range", ignoreCase = true) }

        if (isPlaybackPath && position == 0L && length == LENGTH_UNSET && !hasRange) {
            updated["Range"] = "bytes=0-"
        }

        return updated
    }

    private fun removeHeaderIgnoreCase(headers: MutableMap<String, String>, key: String) {
        val matchingKeys = headers.keys.filter { it.equals(key, ignoreCase = true) }
        matchingKeys.forEach { headers.remove(it) }
    }
}
