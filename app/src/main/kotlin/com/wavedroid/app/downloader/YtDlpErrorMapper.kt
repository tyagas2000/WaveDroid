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

    fun toUserFriendlyMessage(rawError: String?, isYouTubeSignedIn: Boolean): String {
        if (isAgeRestrictedError(rawError)) {
            return "Bu parça yaş kısıtlamalı. Ayarlar → YouTube Hesabı bölümünden giriş yapmalısın."
        }
        if (isBotCheckOrAuthError(rawError)) {
            return if (isYouTubeSignedIn) {
                "YouTube oturumunun süresi dolmuş olabilir. Ayarlar → YouTube Hesabı bölümünden tekrar giriş yap."
            } else {
                "YouTube bu parça için oturum doğrulaması istiyor. Ayarlar → YouTube Hesabı bölümünden giriş yapabilirsin."
            }
        }

        val lower = rawError.orEmpty().lowercase()
        if (lower.contains("private video")) {
            return "Bu video gizli olduğu için oynatılamıyor."
        }
        if (lower.contains("video unavailable") || lower.contains("this video is not available")) {
            return "Bu video şu anda kullanılamıyor."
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

        return if (cleaned.isNotBlank()) cleaned else "Online akış başlatılamadı."
    }
}
