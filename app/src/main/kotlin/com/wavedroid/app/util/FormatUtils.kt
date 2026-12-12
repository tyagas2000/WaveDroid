package com.wavedroid.app.util

import java.util.Locale

/**
 * Formatting and filename sanitization helpers used across UI and storage layers.
 */
object FormatUtils {

    fun formatDurationMs(ms: Long): String {
        if (ms <= 0L) return "0:00"
        return formatDurationSec(ms / 1000L)
    }

    fun formatDurationSec(seconds: Long): String {
        if (seconds <= 0L) return "0:00"
        val hrs = seconds / 3600L
        val mins = (seconds % 3600L) / 60L
        val secs = seconds % 60L
        return if (hrs > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%d:%02d", mins, secs)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "Bilinmiyor"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    fun formatViewCount(count: Long?): String {
        if (count == null || count <= 0L) return ""
        return when {
            count >= 1_000_000_000L -> String.format(Locale.US, "%.1f Mr", count / 1_000_000_000.0)
            count >= 1_000_000L -> String.format(Locale.US, "%.1f M", count / 1_000_000.0)
            count >= 1_000L -> String.format(Locale.US, "%.0f B", count / 1_000.0)
            else -> count.toString()
        }
    }

    fun sanitizeFileName(name: String): String {
        val cleaned = name
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(120)
        return cleaned.ifBlank { "WaveDroid_Track" }
    }
}
