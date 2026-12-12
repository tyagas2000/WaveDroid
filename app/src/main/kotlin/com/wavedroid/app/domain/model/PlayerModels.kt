package com.wavedroid.app.domain.model

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

data class EqualizerBandInfo(
    val bandIndex: Int,
    val centerFreqHz: Int,
    val minLevelMb: Int,
    val maxLevelMb: Int,
    val currentLevelMb: Int
)

data class EqualizerState(
    val isSupported: Boolean = false,
    val enabled: Boolean = false,
    val currentPreset: Int = 0,
    val presets: List<String> = emptyList(),
    val bands: List<EqualizerBandInfo> = emptyList(),
    val bassBoostSupported: Boolean = false,
    val bassBoostEnabled: Boolean = false,
    val bassBoostStrength: Int = 500,
    val virtualizerSupported: Boolean = false,
    val virtualizerEnabled: Boolean = false,
    val virtualizerStrength: Int = 400,
    val loudnessSupported: Boolean = false,
    val loudnessEnabled: Boolean = false,
    val loudnessGainMb: Int = 300
)

data class PlayerUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentQueueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingMs: Long? = null,
    val sleepTimerEndOfTrack: Boolean = false,
    val autoQueueEnabled: Boolean = true,
    val contextLabel: String = "Kütüphane",
    val isPreviewMode: Boolean = false,
    val previewRemoteTrack: RemoteSearchResult? = null,
    val previewLoadingId: String? = null,
    val errorMessage: String? = null
)
