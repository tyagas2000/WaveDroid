package com.wavedroid.app.domain.lyrics

data class LrcLine(
    val timeMs: Long,
    val text: String
)

/**
 * Pure Kotlin parser for [mm:ss.xx] / [mm:ss.xxx] LRC synchronized lyrics.
 */
object LrcParser {

    private val tagRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parse(raw: String): List<LrcLine> {
        if (raw.isBlank()) return emptyList()
        val lines = mutableListOf<LrcLine>()

        raw.lineSequence().forEach { rawLine ->
            val matches = tagRegex.findAll(rawLine).toList()
            if (matches.isEmpty()) return@forEach

            val text = tagRegex.replace(rawLine, "").trim()
            if (text.isEmpty()) return@forEach

            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: return@forEach
                val seconds = match.groupValues[2].toLongOrNull() ?: return@forEach
                val fractionRaw = match.groupValues.getOrNull(3).orEmpty()
                val millis = when (fractionRaw.length) {
                    0 -> 0L
                    1 -> (fractionRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fractionRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fractionRaw.take(3).toLongOrNull() ?: 0L
                }
                val totalMs = (minutes * 60_000L) + (seconds * 1_000L) + millis
                lines.add(LrcLine(timeMs = totalMs, text = text))
            }
        }

        return lines.sortedBy { it.timeMs }
    }

    fun isSyncedLrc(raw: String?): Boolean =
        !raw.isNullOrBlank() && parse(raw).isNotEmpty()

    fun activeLineIndex(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var active = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs) {
                active = i
            } else {
                break
            }
        }
        return active
    }
}
