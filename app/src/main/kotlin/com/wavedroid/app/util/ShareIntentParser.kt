package com.wavedroid.app.util

/**
 * Extracts YouTube / YouTube Music URLs from shared plain-text payloads.
 */
object ShareIntentParser {

    private val urlPattern = Regex(
        """https?://(?:www\.|m\.|music\.)?(?:youtube\.com|youtu\.be)/[^\s"'<>]+""",
        RegexOption.IGNORE_CASE
    )

    fun extractYouTubeUrl(sharedText: String?): String? {
        if (sharedText.isNullOrBlank()) return null
        val match = urlPattern.find(sharedText) ?: return null
        return match.value.trimEnd('.', ',', ')', ']', ';')
    }
}
