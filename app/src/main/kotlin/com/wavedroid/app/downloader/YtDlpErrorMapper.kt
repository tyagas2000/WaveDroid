package com.wavedroid.app.downloader

/**
 * Translates verbose yt-dlp / Innertube errors into concise Turkish UI messages
 * without exposing raw CLI flags or GitHub wiki links to the user.
 */
object YtDlpErrorMapper {

    fun isBotCheckOrAuthError(rawError: String?): Boolean {
        if (isAgeRestrictedError(rawError)) return false
        val lower = rawError.orEmpty().lowercase()
        return lower.contains("sign in to confirm") ||
            lower.contains("not a bot") ||
            lower.contains("cookies-from-browser") ||
            lower.contains("use --cookies") ||
            lower.contains("login_required")
    }

    fun isAgeRestrictedError(rawError: String?): Boolean {
        val lower = rawError.orEmpty().lowercase()
        return lower.contains("confirm your age") || lower.contains("age-restricted")
    }

    fun toUserFriendlyMessage(
        rawError: String?,
        isYouTubeSignedIn: Boolean,
        isEnglish: Boolean = false
    ): String {
        if (isAgeRestrictedError(rawError)) {
            return if (isEnglish) {
                "This track is age-restricted. Please sign in under Settings → YouTube Account."
            } else {
                "Bu parça yaş kısıtlamalı. Ayarlar → YouTube Hesabı bölümünden giriş yapmalısın."
            }
        }
        if (isBotCheckOrAuthError(rawError)) {
            return if (isYouTubeSignedIn) {
                if (isEnglish) {
                    "Your YouTube session may have expired. Please sign in again under Settings → YouTube Account."
                } else {
                    "YouTube oturumunun süresi dolmuş olabilir. Ayarlar → YouTube Hesabı bölümünden tekrar giriş yap."
                }
            } else {
                if (isEnglish) {
                    "YouTube requires sign-in verification for this track. Open Settings → YouTube Account to sign in."
                } else {
                    "YouTube bu parça için oturum doğrulaması istiyor. Ayarlar → YouTube Hesabı bölümünden giriş yapabilirsin."
                }
            }
        }

        val lower = rawError.orEmpty().lowercase()
        if (lower.contains("private video")) {
            return if (isEnglish) "This video is private and cannot be played." else "Bu video gizli olduğu için oynatılamıyor."
        }
        if (lower.contains("video unavailable") || lower.contains("this video is not available")) {
            return if (isEnglish) "This video is currently unavailable." else "Bu video şu anda kullanılamıyor."
        }

        val cleaned = rawError.orEmpty()
            .replace(Regex("""ERROR:\s*(\[youtube]\s*[a-zA-Z0-9_-]+:\s*)?""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""Use --cookies[^.]*\.?""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""Also see\s+https?://\S+.*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""See\s+https?://\S+.*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""https?://\S+"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trimEnd('.', ' ')

        return if (cleaned.isNotBlank()) cleaned else {
            if (isEnglish) "Could not start online stream." else "Online akış başlatılamadı."
        }
    }
}
