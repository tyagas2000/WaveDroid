package com.wavedroid.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.wavedroid.app.domain.model.AppLanguage
import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.domain.model.ThemeMode
import com.wavedroid.app.ui.theme.ThemeColorGenerator
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "wavedroid_prefs")

data class UserPreferences(
    val defaultFormat: AudioFormat = AudioFormat.M4A,
    val defaultBitrate: Int = 192,
    val alwaysAskFormat: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val amoledDarkMode: Boolean = false,
    val dynamicColor: Boolean = false,
    val accentColorArgb: Long = ThemeColorGenerator.DEFAULT_ACCENT_ARGB,
    val adaptivePlayerColors: Boolean = true,
    val audioCacheLimitMb: Int = 256,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val crossfadeSeconds: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val equalizerEnabled: Boolean = false,
    val equalizerPreset: Int = 0,
    val bassBoostEnabled: Boolean = false,
    val bassBoostStrength: Int = 500,
    val virtualizerEnabled: Boolean = false,
    val virtualizerStrength: Int = 400,
    val loudnessEnabled: Boolean = false,
    val loudnessGainMb: Int = 300,
    val autoQueueEnabled: Boolean = true,
    val excludedScanFolders: Set<String> = emptySet(),
    val ytDlpVersion: String = ""
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val DEFAULT_FORMAT = stringPreferencesKey("default_format")
        val DEFAULT_BITRATE = intPreferencesKey("default_bitrate")
        val ALWAYS_ASK_FORMAT = booleanPreferencesKey("always_ask_format")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AMOLED_DARK = booleanPreferencesKey("amoled_dark")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val ACCENT_COLOR_ARGB = longPreferencesKey("accent_color_argb")
        val ADAPTIVE_PLAYER_COLORS = booleanPreferencesKey("adaptive_player_colors")
        val AUDIO_CACHE_LIMIT_MB = intPreferencesKey("audio_cache_limit_mb")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = intPreferencesKey("eq_preset")
        val BASS_ENABLED = booleanPreferencesKey("bass_enabled")
        val BASS_STRENGTH = intPreferencesKey("bass_strength")
        val VIRT_ENABLED = booleanPreferencesKey("virt_enabled")
        val VIRT_STRENGTH = intPreferencesKey("virt_strength")
        val LOUD_ENABLED = booleanPreferencesKey("loud_enabled")
        val LOUD_GAIN = intPreferencesKey("loud_gain")
        val AUTO_QUEUE = booleanPreferencesKey("auto_queue")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
        val YTDLP_VERSION = stringPreferencesKey("ytdlp_version")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            defaultFormat = AudioFormat.fromString(prefs[Keys.DEFAULT_FORMAT]),
            defaultBitrate = prefs[Keys.DEFAULT_BITRATE] ?: 192,
            alwaysAskFormat = prefs[Keys.ALWAYS_ASK_FORMAT] ?: true,
            themeMode = ThemeMode.fromString(prefs[Keys.THEME_MODE]),
            amoledDarkMode = prefs[Keys.AMOLED_DARK] ?: false,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            accentColorArgb = prefs[Keys.ACCENT_COLOR_ARGB] ?: ThemeColorGenerator.DEFAULT_ACCENT_ARGB,
            adaptivePlayerColors = prefs[Keys.ADAPTIVE_PLAYER_COLORS] ?: true,
            audioCacheLimitMb = (prefs[Keys.AUDIO_CACHE_LIMIT_MB] ?: 256).coerceIn(64, 1024),
            appLanguage = AppLanguage.fromString(prefs[Keys.APP_LANGUAGE]),
            crossfadeSeconds = prefs[Keys.CROSSFADE_SECONDS] ?: 0,
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            equalizerEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            equalizerPreset = prefs[Keys.EQ_PRESET] ?: 0,
            bassBoostEnabled = prefs[Keys.BASS_ENABLED] ?: false,
            bassBoostStrength = prefs[Keys.BASS_STRENGTH] ?: 500,
            virtualizerEnabled = prefs[Keys.VIRT_ENABLED] ?: false,
            virtualizerStrength = prefs[Keys.VIRT_STRENGTH] ?: 400,
            loudnessEnabled = prefs[Keys.LOUD_ENABLED] ?: false,
            loudnessGainMb = prefs[Keys.LOUD_GAIN] ?: 300,
            autoQueueEnabled = prefs[Keys.AUTO_QUEUE] ?: true,
            excludedScanFolders = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet(),
            ytDlpVersion = prefs[Keys.YTDLP_VERSION] ?: ""
        )
    }

    suspend fun setDefaultFormat(format: AudioFormat) {
        context.dataStore.edit { it[Keys.DEFAULT_FORMAT] = format.name }
    }

    suspend fun setDefaultBitrate(bitrate: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_BITRATE] = bitrate }
    }

    suspend fun setAlwaysAskFormat(alwaysAsk: Boolean) {
        context.dataStore.edit { it[Keys.ALWAYS_ASK_FORMAT] = alwaysAsk }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAmoledDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AMOLED_DARK] = enabled }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setAccentColorArgb(argb: Long) {
        context.dataStore.edit { it[Keys.ACCENT_COLOR_ARGB] = 0xFF000000L or (argb and 0x00FFFFFFL) }
    }

    suspend fun setAdaptivePlayerColors(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ADAPTIVE_PLAYER_COLORS] = enabled }
    }

    suspend fun setAudioCacheLimitMb(limitMb: Int) {
        val normalized = when {
            limitMb <= 64 -> 64
            limitMb <= 256 -> 256
            limitMb <= 512 -> 512
            else -> 1024
        }
        context.dataStore.edit { it[Keys.AUDIO_CACHE_LIMIT_MB] = normalized }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language.code }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 12) }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setEqualizerEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.EQ_ENABLED] = enabled }
    }

    suspend fun setEqualizerPreset(preset: Int) {
        context.dataStore.edit { it[Keys.EQ_PRESET] = preset }
    }

    suspend fun setBassBoostEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BASS_ENABLED] = enabled }
    }

    suspend fun setBassBoostStrength(strength: Int) {
        context.dataStore.edit { it[Keys.BASS_STRENGTH] = strength.coerceIn(0, 1000) }
    }

    suspend fun setVirtualizerEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIRT_ENABLED] = enabled }
    }

    suspend fun setVirtualizerStrength(strength: Int) {
        context.dataStore.edit { it[Keys.VIRT_STRENGTH] = strength.coerceIn(0, 1000) }
    }

    suspend fun setLoudnessEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOUD_ENABLED] = enabled }
    }

    suspend fun setLoudnessGainMb(gainMb: Int) {
        context.dataStore.edit { it[Keys.LOUD_GAIN] = gainMb.coerceIn(0, 1000) }
    }

    suspend fun setAutoQueueEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_QUEUE] = enabled }
    }

    suspend fun setExcludedScanFolders(folders: Set<String>) {
        context.dataStore.edit { it[Keys.EXCLUDED_FOLDERS] = folders }
    }

    suspend fun setYtDlpVersion(version: String) {
        context.dataStore.edit { it[Keys.YTDLP_VERSION] = version }
    }
}
