package com.wavedroid.app.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shares the active ExoPlayer audioSessionId across the playback service and EqualizerController.
 */
@Singleton
class AudioSessionHolder @Inject constructor() {
    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    fun updateSessionId(sessionId: Int) {
        if (sessionId > 0) {
            _audioSessionId.value = sessionId
        }
    }
}
