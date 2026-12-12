package com.wavedroid.app.recognizer

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.wavedroid.app.domain.model.RemoteSearchResult
import com.wavedroid.app.downloader.NewPipeYouTubeEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.sqrt

enum class RecognitionPhase {
    IDLE,
    LISTENING,
    MATCHING,
    SUCCESS,
    NO_MATCH,
    ERROR
}

data class RecognitionUiState(
    val phase: RecognitionPhase = RecognitionPhase.IDLE,
    val amplitude: Float = 0f,
    val elapsedSeconds: Float = 0f,
    val recognizedSong: RecognizedSong? = null,
    val matchedRemote: RemoteSearchResult? = null,
    val errorMessage: String? = null,
    val history: List<RecognizedSong> = emptyList()
)

@Singleton
class SongRecognitionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val shazamApiClient: ShazamApiClient,
    private val newPipeEngine: NewPipeYouTubeEngine,
    private val json: Json
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val historyFile = File(context.filesDir, "recognized_songs.json")

    private val _uiState = MutableStateFlow(RecognitionUiState(history = loadHistory()))
    val uiState: StateFlow<RecognitionUiState> = _uiState.asStateFlow()

    private var listenJob: Job? = null

    fun startListening(languageCode: String = "tr") {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _uiState.update {
                it.copy(
                    phase = RecognitionPhase.ERROR,
                    errorMessage = "MICROPHONE_PERMISSION_REQUIRED"
                )
            }
            return
        }

        listenJob?.cancel()
        _uiState.update {
            it.copy(
                phase = RecognitionPhase.LISTENING,
                amplitude = 0f,
                elapsedSeconds = 0f,
                recognizedSong = null,
                matchedRemote = null,
                errorMessage = null
            )
        }

        listenJob = scope.launch(Dispatchers.IO) {
            runRecognitionLoop(languageCode)
        }
    }

    fun stopListening() {
        listenJob?.cancel()
        listenJob = null
        _uiState.update {
            if (it.phase == RecognitionPhase.LISTENING || it.phase == RecognitionPhase.MATCHING) {
                it.copy(phase = RecognitionPhase.IDLE, amplitude = 0f, elapsedSeconds = 0f)
            } else {
                it
            }
        }
    }

    fun reset() {
        listenJob?.cancel()
        listenJob = null
        _uiState.update {
            it.copy(
                phase = RecognitionPhase.IDLE,
                amplitude = 0f,
                elapsedSeconds = 0f,
                recognizedSong = null,
                matchedRemote = null,
                errorMessage = null
            )
        }
    }

    fun removeHistoryItem(id: String) {
        val updated = _uiState.value.history.filterNot { it.id == id }
        saveHistory(updated)
        _uiState.update { it.copy(history = updated) }
    }

    fun clearHistory() {
        saveHistory(emptyList())
        _uiState.update { it.copy(history = emptyList()) }
    }

    @SuppressLint("MissingPermission")
    private suspend fun runRecognitionLoop(languageCode: String) {
        val minBuf = AudioRecord.getMinBufferSize(
            ShazamSignatureGenerator.SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                ShazamSignatureGenerator.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        } catch (t: Throwable) {
            _uiState.update {
                it.copy(phase = RecognitionPhase.ERROR, errorMessage = t.message ?: "AudioRecord error")
            }
            return
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            _uiState.update {
                it.copy(phase = RecognitionPhase.ERROR, errorMessage = "MIC_INIT_FAILED")
            }
            return
        }

        val generator = ShazamSignatureGenerator()
        val readBuf = ShortArray(ShazamSignatureGenerator.HOP_SIZE * 8) // 1024 samples (~64ms)
        var firstAttemptDone = false
        var matched: RecognizedSong? = null
        var lastError: Throwable? = null

        try {
            record.startRecording()
            val maxSamples = ShazamSignatureGenerator.SAMPLE_RATE_HZ * 9 // max ~9s capture
            var captured = 0

            while (scope.coroutineContext.isActive && listenJob?.isActive == true && captured < maxSamples) {
                val read = record.read(readBuf, 0, readBuf.size)
                if (read <= 0) continue

                val aligned = (read / ShazamSignatureGenerator.HOP_SIZE) * ShazamSignatureGenerator.HOP_SIZE
                if (aligned > 0) {
                    generator.feedInput(readBuf, aligned)
                    captured += aligned
                }

                val rms = computeNormalizedAmplitude(readBuf, read)
                val elapsed = generator.currentDurationSeconds().toFloat()
                _uiState.update { it.copy(amplitude = rms, elapsedSeconds = elapsed) }

                if (!firstAttemptDone && elapsed >= 4.2f && generator.totalPeaks() >= 30) {
                    firstAttemptDone = true
                    _uiState.update { it.copy(phase = RecognitionPhase.MATCHING) }
                    val res = shazamApiClient.recognize(generator.buildSignature(), languageCode)
                    res.onSuccess { song -> matched = song }
                        .onFailure { err -> lastError = err }
                    if (matched != null) break
                    _uiState.update { it.copy(phase = RecognitionPhase.LISTENING) }
                }
            }

            if (matched == null && listenJob?.isActive == true && generator.totalPeaks() >= 15) {
                _uiState.update { it.copy(phase = RecognitionPhase.MATCHING, amplitude = 0f) }
                val res = shazamApiClient.recognize(generator.buildSignature(), languageCode)
                res.onSuccess { song -> matched = song }
                    .onFailure { err -> lastError = err }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            lastError = t
        } finally {
            runCatching { record.stop() }
            runCatching { record.release() }
        }

        if (listenJob?.isActive != true) return

        val song = matched
        if (song != null) {
            val query = "${song.artist} ${song.title} official audio"
            val remoteMatch = runCatching {
                newPipeEngine.search(query, limit = 3).getOrNull()?.firstOrNull()
            }.getOrNull()

            val updatedHistory = (listOf(song) + _uiState.value.history.filterNot {
                it.title.equals(song.title, ignoreCase = true) &&
                    it.artist.equals(song.artist, ignoreCase = true)
            }).take(MAX_HISTORY)
            saveHistory(updatedHistory)

            _uiState.update {
                it.copy(
                    phase = RecognitionPhase.SUCCESS,
                    amplitude = 0f,
                    recognizedSong = song,
                    matchedRemote = remoteMatch,
                    history = updatedHistory
                )
            }
        } else if (lastError != null) {
            _uiState.update {
                it.copy(
                    phase = RecognitionPhase.ERROR,
                    amplitude = 0f,
                    errorMessage = lastError?.message
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    phase = RecognitionPhase.NO_MATCH,
                    amplitude = 0f
                )
            }
        }
    }

    private fun computeNormalizedAmplitude(samples: ShortArray, count: Int): Float {
        if (count <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until count) {
            val norm = abs(samples[i].toInt()) / 32768.0
            sumSq += norm * norm
        }
        val rms = sqrt(sumSq / count)
        return (rms * 4.5).toFloat().coerceIn(0f, 1f)
    }

    private fun loadHistory(): List<RecognizedSong> {
        if (!historyFile.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<RecognizedSong>>(historyFile.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }

    private fun saveHistory(items: List<RecognizedSong>) {
        runCatching {
            historyFile.writeText(json.encodeToString(items), Charsets.UTF_8)
        }
    }

    companion object {
        private const val MAX_HISTORY = 30
    }
}
