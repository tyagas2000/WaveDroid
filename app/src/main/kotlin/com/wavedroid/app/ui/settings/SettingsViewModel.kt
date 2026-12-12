package com.wavedroid.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wavedroid.app.data.local.UserPreferences
import com.wavedroid.app.data.local.UserPreferencesRepository
import com.wavedroid.app.data.mediastore.AudioFolderInfo
import com.wavedroid.app.data.repository.LibraryRepository
import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.domain.model.ThemeMode
import com.wavedroid.app.downloader.FastStreamResolver
import com.wavedroid.app.downloader.YouTubeCookieStore
import com.wavedroid.app.downloader.YtDlpEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val ytDlpEngine: YtDlpEngine,
    private val libraryRepository: LibraryRepository,
    private val cookieStore: YouTubeCookieStore,
    private val fastStreamResolver: FastStreamResolver
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val isYouTubeSignedIn: StateFlow<Boolean> = cookieStore.isSignedIn

    private val _isUpdatingYtDlp = MutableStateFlow(false)
    val isUpdatingYtDlp: StateFlow<Boolean> = _isUpdatingYtDlp.asStateFlow()

    private val _isScanningAudio = MutableStateFlow(false)
    val isScanningAudio: StateFlow<Boolean> = _isScanningAudio.asStateFlow()

    private val _deviceFolders = MutableStateFlow<List<AudioFolderInfo>>(emptyList())
    val deviceFolders: StateFlow<List<AudioFolderInfo>> = _deviceFolders.asStateFlow()

    private val _isLoadingFolders = MutableStateFlow(false)
    val isLoadingFolders: StateFlow<Boolean> = _isLoadingFolders.asStateFlow()

    fun setDefaultFormat(format: AudioFormat) {
        viewModelScope.launch { preferencesRepository.setDefaultFormat(format) }
    }

    fun setDefaultBitrate(bitrate: Int) {
        viewModelScope.launch { preferencesRepository.setDefaultBitrate(bitrate) }
    }

    fun setAlwaysAskFormat(alwaysAsk: Boolean) {
        viewModelScope.launch { preferencesRepository.setAlwaysAskFormat(alwaysAsk) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setAmoledDarkMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAmoledDarkMode(enabled) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDynamicColor(enabled) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setCrossfadeSeconds(seconds) }
    }

    fun setAutoQueueEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoQueueEnabled(enabled) }
    }

    fun toggleExcludedFolder(folderName: String) {
        viewModelScope.launch {
            val current = preferencesRepository.preferencesFlow.first().excludedScanFolders.toMutableSet()
            if (folderName in current) current.remove(folderName) else current.add(folderName)
            preferencesRepository.setExcludedScanFolders(current)
        }
    }

    fun loadDeviceFolders() {
        _isLoadingFolders.value = true
        viewModelScope.launch {
            _deviceFolders.value = runCatching { libraryRepository.listDeviceAudioFolders() }.getOrDefault(emptyList())
            _isLoadingFolders.value = false
        }
    }

    fun updateYtDlp(onResult: (String) -> Unit) {
        if (_isUpdatingYtDlp.value) return
        _isUpdatingYtDlp.value = true
        viewModelScope.launch {
            val result = ytDlpEngine.updateYtDlp()
            _isUpdatingYtDlp.value = false
            onResult(result.getOrElse { it.message ?: "Güncelleme başarısız oldu" })
        }
    }

    fun scanDeviceMusic(onResult: (String) -> Unit) {
        if (_isScanningAudio.value) return
        _isScanningAudio.value = true
        viewModelScope.launch {
            val excluded = preferencesRepository.preferencesFlow.first().excludedScanFolders
            val count = runCatching { libraryRepository.scanAndImportDeviceAudio(excluded) }
                .getOrDefault(-1)
            _isScanningAudio.value = false
            val msg = when {
                count > 0 -> "$count yeni yerel şarkı kütüphaneye eklendi"
                count == 0 -> "Yeni yerel müzik bulunamadı"
                else -> "Cihaz müzikleri taranırken hata oluştu"
            }
            onResult(msg)
        }
    }

    fun exportBackup(onResult: (String) -> Unit) {
        viewModelScope.launch {
            libraryRepository.exportAllPlaylistsBackup()
                .onSuccess { path -> onResult("Yedek kaydedildi: $path") }
                .onFailure { err -> onResult(err.message ?: "Yedekleme başarısız") }
        }
    }

    fun saveYouTubeCookies(wwwCookies: String?, mobileCookies: String?): Boolean {
        val saved = cookieStore.saveFromCookieHeaders(wwwCookies, mobileCookies)
        if (saved) {
            fastStreamResolver.clearAll()
        }
        return saved
    }

    fun importYouTubeCookiesText(content: String): Boolean {
        val imported = cookieStore.importNetscapeCookies(content)
        if (imported) {
            fastStreamResolver.clearAll()
        }
        return imported
    }

    fun signOutYouTube() {
        cookieStore.clear()
        fastStreamResolver.clearAll()
    }
}
