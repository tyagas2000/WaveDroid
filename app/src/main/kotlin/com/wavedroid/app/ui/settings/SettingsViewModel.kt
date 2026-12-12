package com.wavedroid.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wavedroid.app.data.local.UserPreferences
import com.wavedroid.app.data.local.UserPreferencesRepository
import com.wavedroid.app.data.mediastore.AudioFolderInfo
import com.wavedroid.app.data.remote.AppUpdateChecker
import com.wavedroid.app.data.remote.AppUpdateInfo
import com.wavedroid.app.data.repository.LibraryRepository
import com.wavedroid.app.domain.model.AppLanguage
import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.domain.model.ThemeMode
import com.wavedroid.app.downloader.FastStreamResolver
import com.wavedroid.app.downloader.YouTubeCookieStore
import com.wavedroid.app.player.AudioCacheManager
import com.wavedroid.app.ui.i18n.AppLocalization
import com.wavedroid.app.util.FormatUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val libraryRepository: LibraryRepository,
    private val cookieStore: YouTubeCookieStore,
    private val fastStreamResolver: FastStreamResolver,
    private val audioCacheManager: AudioCacheManager,
    private val appUpdateChecker: AppUpdateChecker
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val isYouTubeSignedIn: StateFlow<Boolean> = cookieStore.isSignedIn

    private val _isScanningAudio = MutableStateFlow(false)
    val isScanningAudio: StateFlow<Boolean> = _isScanningAudio.asStateFlow()

    private val _deviceFolders = MutableStateFlow<List<AudioFolderInfo>>(emptyList())
    val deviceFolders: StateFlow<List<AudioFolderInfo>> = _deviceFolders.asStateFlow()

    private val _isLoadingFolders = MutableStateFlow(false)
    val isLoadingFolders: StateFlow<Boolean> = _isLoadingFolders.asStateFlow()

    private val _cacheUsageBytes = MutableStateFlow(0L)
    val cacheUsageBytes: StateFlow<Long> = _cacheUsageBytes.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _updateDialogInfo = MutableStateFlow<AppUpdateInfo?>(null)
    val updateDialogInfo: StateFlow<AppUpdateInfo?> = _updateDialogInfo.asStateFlow()

    init {
        refreshCacheUsage()
    }

    private fun currentStrings() = AppLocalization.stringsFor(preferences.value.appLanguage)

    fun setDefaultFormat(format: AudioFormat) {
        viewModelScope.launch { preferencesRepository.setDefaultFormat(format) }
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

    fun setAccentColorArgb(argb: Long) {
        viewModelScope.launch { preferencesRepository.setAccentColorArgb(argb) }
    }

    fun setAdaptivePlayerColors(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAdaptivePlayerColors(enabled) }
    }

    fun setAudioCacheLimitMb(limitMb: Int) {
        viewModelScope.launch { preferencesRepository.setAudioCacheLimitMb(limitMb) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesRepository.setAppLanguage(language) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setCrossfadeSeconds(seconds) }
    }

    fun setAutoQueueEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoQueueEnabled(enabled) }
    }

    fun refreshCacheUsage() {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { audioCacheManager.getCacheUsageBytes() }
            _cacheUsageBytes.value = bytes
        }
    }

    fun clearAudioCache(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) { audioCacheManager.clearCache() }
            _cacheUsageBytes.value = withContext(Dispatchers.IO) { audioCacheManager.getCacheUsageBytes() }
            onResult(currentStrings().cacheClearedMsgFn(FormatUtils.formatFileSize(freed)))
        }
    }

    fun checkForUpdates(onMessage: (String) -> Unit) {
        if (_isCheckingUpdate.value) return
        _isCheckingUpdate.value = true
        viewModelScope.launch {
            appUpdateChecker.checkForUpdate()
                .onSuccess { info ->
                    if (info.isUpdateAvailable) {
                        _updateDialogInfo.value = info
                    } else {
                        onMessage(currentStrings().updateUpToDateMsg)
                    }
                }
                .onFailure { err ->
                    onMessage("${currentStrings().updateFailedMsg}: ${err.message.orEmpty()}")
                }
            _isCheckingUpdate.value = false
        }
    }

    fun dismissUpdateDialog() {
        _updateDialogInfo.value = null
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

    fun scanDeviceMusic(onResult: (String) -> Unit) {
        if (_isScanningAudio.value) return
        _isScanningAudio.value = true
        val english = currentStrings().isEnglish
        viewModelScope.launch {
            val excluded = preferencesRepository.preferencesFlow.first().excludedScanFolders
            val count = runCatching { libraryRepository.scanAndImportDeviceAudio(excluded) }
                .getOrDefault(-1)
            _isScanningAudio.value = false
            val msg = when {
                count > 0 -> if (english) "$count new local songs added to library" else "$count yeni yerel şarkı kütüphaneye eklendi"
                count == 0 -> if (english) "No new local music found" else "Yeni yerel müzik bulunamadı"
                else -> if (english) "Failed to scan device music" else "Cihaz müzikleri taranırken hata oluştu"
            }
            onResult(msg)
        }
    }

    fun exportBackup(onResult: (String) -> Unit) {
        val english = currentStrings().isEnglish
        viewModelScope.launch {
            libraryRepository.exportAllPlaylistsBackup()
                .onSuccess { path ->
                    onResult(if (english) "Backup saved: $path" else "Yedek kaydedildi: $path")
                }
                .onFailure { err ->
                    onResult(err.message ?: if (english) "Backup failed" else "Yedekleme başarısız")
                }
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
