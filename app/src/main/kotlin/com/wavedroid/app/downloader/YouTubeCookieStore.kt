package com.wavedroid.app.downloader

import android.content.Context
import android.webkit.CookieManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists optional YouTube session cookies in Netscape format on-device so yt-dlp
 * can authenticate requests with `--cookies` when YouTube asks for bot verification.
 */
@Singleton
class YouTubeCookieStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val cookieFile: File = File(context.filesDir, "youtube_cookies.txt")
    private val _isSignedIn = MutableStateFlow(getCookieFileIfValid() != null)
    val isSignedIn: StateFlow<Boolean> = _isSignedIn.asStateFlow()

    fun getCookieFileIfValid(): File? {
        if (!cookieFile.exists() || !cookieFile.canRead()) return null
        val content = runCatching { cookieFile.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        return cookieFile.takeIf { isValidNetscapeCookieFile(content) }
    }

    fun getRawCookieHeader(): String? {
        val file = getCookieFileIfValid() ?: return null
        val content = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        return parseNetscapeToCookieHeader(content)
    }

    fun saveFromCookieHeaders(vararg rawHeaders: String?): Boolean {
        val merged = mergeCookieHeaders(*rawHeaders)
        if (!hasAuthCookies(merged)) return false
        val formatted = formatNetscapeCookies(merged)
        cookieFile.parentFile?.mkdirs()
        cookieFile.writeText(formatted, Charsets.UTF_8)
        _isSignedIn.value = true
        return true
    }

    fun importNetscapeCookies(content: String): Boolean {
        if (!isValidNetscapeCookieFile(content)) return false
        cookieFile.parentFile?.mkdirs()
        cookieFile.writeText(content, Charsets.UTF_8)
        _isSignedIn.value = true
        return true
    }

    fun clear() {
        runCatching {
            if (cookieFile.exists()) cookieFile.delete()
        }
        runCatching {
            val manager = CookieManager.getInstance()
            manager.removeAllCookies(null)
            manager.flush()
        }
        _isSignedIn.value = false
    }

    companion object {
        val AUTH_COOKIE_NAMES = setOf(
            "SAPISID",
            "__Secure-3PAPISID",
            "LOGIN_INFO",
            "SID"
        )

        fun mergeCookieHeaders(vararg rawHeaders: String?): Map<String, String> {
            val merged = linkedMapOf<String, String>()
            for (header in rawHeaders) {
                if (header.isNullOrBlank()) continue
                header.split(';').forEach { part ->
                    val trimmed = part.trim()
                    val eqIdx = trimmed.indexOf('=')
                    if (eqIdx > 0) {
                        val name = trimmed.substring(0, eqIdx).trim()
                        val value = trimmed.substring(eqIdx + 1).trim()
                        if (name.isNotBlank() && value.isNotBlank()) {
                            merged[name] = value
                        }
                    }
                }
            }
            return merged
        }

        fun hasAuthCookies(cookies: Map<String, String>): Boolean =
            AUTH_COOKIE_NAMES.any { key -> !cookies[key].isNullOrBlank() }

        fun hasAuthCookies(rawCookieHeader: String?): Boolean =
            hasAuthCookies(mergeCookieHeaders(rawCookieHeader))

        fun formatNetscapeCookies(
            cookies: Map<String, String>,
            domain: String = ".youtube.com",
            expiresEpochSec: Long = System.currentTimeMillis() / 1000L + 180L * 24L * 3600L
        ): String {
            val sb = StringBuilder("# Netscape HTTP Cookie File\n")
            val safeDomain = sanitizeField(domain)
            cookies.forEach { (rawName, rawValue) ->
                val name = sanitizeField(rawName)
                val value = sanitizeField(rawValue)
                if (name.isNotBlank() && value.isNotBlank()) {
                    sb.append(safeDomain)
                        .append('\t')
                        .append("TRUE")
                        .append('\t')
                        .append("/")
                        .append('\t')
                        .append("TRUE")
                        .append('\t')
                        .append(expiresEpochSec)
                        .append('\t')
                        .append(name)
                        .append('\t')
                        .append(value)
                        .append('\n')
                }
            }
            return sb.toString()
        }

        fun isValidNetscapeCookieFile(content: String): Boolean {
            if (content.isBlank()) return false
            return content.lineSequence().any { rawLine ->
                val line = rawLine.trim()
                if (line.isBlank()) return@any false
                val normalized = if (line.startsWith("#HttpOnly_")) {
                    line.removePrefix("#HttpOnly_")
                } else {
                    if (line.startsWith("#")) return@any false
                    line
                }
                val cols = normalized.split('\t')
                if (cols.size < 7) return@any false
                val name = cols[5].trim()
                val value = cols[6].trim()
                name in AUTH_COOKIE_NAMES && value.isNotBlank()
            }
        }

        fun parseNetscapeToCookieHeader(content: String): String? {
            if (content.isBlank()) return null
            val pairs = mutableListOf<String>()
            content.lineSequence().forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isBlank()) return@forEach
                val normalized = if (line.startsWith("#HttpOnly_")) {
                    line.removePrefix("#HttpOnly_")
                } else {
                    if (line.startsWith("#")) return@forEach
                    line
                }
                val cols = normalized.split('\t')
                if (cols.size >= 7) {
                    val name = cols[5].trim()
                    val value = cols[6].trim()
                    if (name.isNotBlank() && value.isNotBlank()) {
                        pairs.add("$name=$value")
                    }
                }
            }
            return pairs.takeIf { it.isNotEmpty() }?.joinToString("; ")
        }

        private fun sanitizeField(raw: String): String =
            raw.replace("\t", "").replace("\r", "").replace("\n", "").trim()
    }
}
