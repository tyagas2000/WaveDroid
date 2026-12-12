package com.wavedroid.app.domain.model

/**
 * Supported audio container/codec formats for downloading and local storage.
 */
enum class AudioFormat(
    val displayName: String,
    val extension: String,
    val mimeType: String
) {
    M4A("M4A (AAC)", "m4a", "audio/mp4"),
    OPUS("Opus", "opus", "audio/ogg"),
    MP3("MP3", "mp3", "audio/mpeg");

    companion object {
        fun fromString(value: String?): AudioFormat =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: M4A
    }
}
