package com.wavedroid.app.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.wavedroid.app.data.local.UserPreferencesRepository
import com.wavedroid.app.domain.model.EqualizerBandInfo
import com.wavedroid.app.domain.model.EqualizerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EqualizerController @Inject constructor(
    private val audioSessionHolder: AudioSessionHolder,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    init {
        scope.launch {
            audioSessionHolder.audioSessionId.collect { sessionId ->
                if (sessionId > 0) {
                    attachToSession(sessionId)
                }
            }
        }
    }

    private suspend fun attachToSession(sessionId: Int) {
        releaseEffects()
        val prefs = preferencesRepository.preferencesFlow.first()

        var eqSupported = false
        var eqEnabled = false
        var eqPreset = 0
        var presetNames = emptyList<String>()
        var bands = emptyList<EqualizerBandInfo>()

        runCatching {
            val eq = Equalizer(0, sessionId)
            val bandCount = eq.numberOfBands.toInt()
            val levelRange = eq.bandLevelRange
            val minMb = levelRange[0].toInt()
            val maxMb = levelRange[1].toInt()

            presetNames = (0 until eq.numberOfPresets).map { idx ->
                eq.getPresetName(idx.toShort())
            }
            if (prefs.equalizerPreset in presetNames.indices) {
                eq.usePreset(prefs.equalizerPreset.toShort())
            }
            eq.enabled = prefs.equalizerEnabled
            equalizer = eq

            bands = (0 until bandCount).map { idx ->
                EqualizerBandInfo(
                    bandIndex = idx,
                    centerFreqHz = eq.getCenterFreq(idx.toShort()) / 1000,
                    minLevelMb = minMb,
                    maxLevelMb = maxMb,
                    currentLevelMb = eq.getBandLevel(idx.toShort()).toInt()
                )
            }
            eqSupported = true
            eqEnabled = eq.enabled
            eqPreset = prefs.equalizerPreset.coerceIn(0, (presetNames.size - 1).coerceAtLeast(0))
        }

        var bassSupported = false
        runCatching {
            val bb = BassBoost(0, sessionId)
            bb.setStrength(prefs.bassBoostStrength.coerceIn(0, 1000).toShort())
            bb.enabled = prefs.bassBoostEnabled
            bassBoost = bb
            bassSupported = true
        }

        var virtSupported = false
        @Suppress("DEPRECATION")
        runCatching {
            val virt = Virtualizer(0, sessionId)
            virt.setStrength(prefs.virtualizerStrength.coerceIn(0, 1000).toShort())
            virt.enabled = prefs.virtualizerEnabled
            virtualizer = virt
            virtSupported = true
        }

        var loudSupported = false
        runCatching {
            val loud = LoudnessEnhancer(sessionId)
            loud.setTargetGain(prefs.loudnessGainMb.coerceIn(0, 1000))
            loud.enabled = prefs.loudnessEnabled
            loudnessEnhancer = loud
            loudSupported = true
        }

        _state.value = EqualizerState(
            isSupported = eqSupported,
            enabled = eqEnabled,
            currentPreset = eqPreset,
            presets = presetNames,
            bands = bands,
            bassBoostSupported = bassSupported,
            bassBoostEnabled = prefs.bassBoostEnabled && bassSupported,
            bassBoostStrength = prefs.bassBoostStrength,
            virtualizerSupported = virtSupported,
            virtualizerEnabled = prefs.virtualizerEnabled && virtSupported,
            virtualizerStrength = prefs.virtualizerStrength,
            loudnessSupported = loudSupported,
            loudnessEnabled = prefs.loudnessEnabled && loudSupported,
            loudnessGainMb = prefs.loudnessGainMb
        )
    }

    fun setEnabled(enabled: Boolean) {
        val eq = equalizer ?: return
        runCatching {
            eq.enabled = enabled
            _state.update { it.copy(enabled = enabled) }
            scope.launch { preferencesRepository.setEqualizerEnabled(enabled) }
        }
    }

    fun selectPreset(index: Int) {
        val eq = equalizer ?: return
        runCatching {
            if (index in 0 until eq.numberOfPresets) {
                eq.usePreset(index.toShort())
                val updatedBands = _state.value.bands.map { band ->
                    band.copy(currentLevelMb = eq.getBandLevel(band.bandIndex.toShort()).toInt())
                }
                _state.update {
                    it.copy(currentPreset = index, bands = updatedBands)
                }
                scope.launch { preferencesRepository.setEqualizerPreset(index) }
            }
        }
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        val eq = equalizer ?: return
        runCatching {
            val range = eq.bandLevelRange
            val clamped = levelMb.coerceIn(range[0].toInt(), range[1].toInt())
            eq.setBandLevel(bandIndex.toShort(), clamped.toShort())
            val updatedBands = _state.value.bands.map { band ->
                if (band.bandIndex == bandIndex) band.copy(currentLevelMb = clamped) else band
            }
            _state.update { it.copy(bands = updatedBands) }
        }
    }

    fun setBassBoostEnabled(enabled: Boolean) {
        val bb = bassBoost ?: return
        runCatching {
            bb.enabled = enabled
            _state.update { it.copy(bassBoostEnabled = enabled) }
            scope.launch { preferencesRepository.setBassBoostEnabled(enabled) }
        }
    }

    fun setBassBoostStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching { bassBoost?.setStrength(clamped.toShort()) }
        _state.update { it.copy(bassBoostStrength = clamped) }
        scope.launch { preferencesRepository.setBassBoostStrength(clamped) }
    }

    @Suppress("DEPRECATION")
    fun setVirtualizerEnabled(enabled: Boolean) {
        val virt = virtualizer ?: return
        runCatching {
            virt.enabled = enabled
            _state.update { it.copy(virtualizerEnabled = enabled) }
            scope.launch { preferencesRepository.setVirtualizerEnabled(enabled) }
        }
    }

    @Suppress("DEPRECATION")
    fun setVirtualizerStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching { virtualizer?.setStrength(clamped.toShort()) }
        _state.update { it.copy(virtualizerStrength = clamped) }
        scope.launch { preferencesRepository.setVirtualizerStrength(clamped) }
    }

    fun setLoudnessEnabled(enabled: Boolean) {
        val loud = loudnessEnhancer ?: return
        runCatching {
            loud.enabled = enabled
            _state.update { it.copy(loudnessEnabled = enabled) }
            scope.launch { preferencesRepository.setLoudnessEnabled(enabled) }
        }
    }

    fun setLoudnessGain(gainMb: Int) {
        val clamped = gainMb.coerceIn(0, 1000)
        runCatching { loudnessEnhancer?.setTargetGain(clamped) }
        _state.update { it.copy(loudnessGainMb = clamped) }
        scope.launch { preferencesRepository.setLoudnessGainMb(clamped) }
    }

    private fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
    }
}
