package com.wavedroid.app.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wavedroid.app.BuildConfig
import com.wavedroid.app.domain.model.AppLanguage
import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.domain.model.ThemeMode
import com.wavedroid.app.player.AudioCacheManager
import com.wavedroid.app.ui.i18n.LocalStrings
import com.wavedroid.app.ui.theme.ThemeColorGenerator
import com.wavedroid.app.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenStats: () -> Unit = {},
    onShowMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val strings = LocalStrings.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanningAudio.collectAsStateWithLifecycle()
    val deviceFolders by viewModel.deviceFolders.collectAsStateWithLifecycle()
    val isLoadingFolders by viewModel.isLoadingFolders.collectAsStateWithLifecycle()
    val isYouTubeSignedIn by viewModel.isYouTubeSignedIn.collectAsStateWithLifecycle()
    val cacheUsageBytes by viewModel.cacheUsageBytes.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val updateDialogInfo by viewModel.updateDialogInfo.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showFolderFilterDialog by remember { mutableStateOf(false) }
    var showYouTubeSignIn by remember { mutableStateOf(false) }
    var showCustomColorPicker by remember { mutableStateOf(false) }
    var pendingActionAfterPerm by remember { mutableStateOf<(() -> Unit)?>(null) }

    val initialHsl = remember(prefs.accentColorArgb) {
        ThemeColorGenerator.rgbToHsl(prefs.accentColorArgb)
    }
    var hueSlider by remember(prefs.accentColorArgb) { mutableFloatStateOf(initialHsl.first) }
    var satSlider by remember(prefs.accentColorArgb) { mutableFloatStateOf(initialHsl.second) }
    var lightSlider by remember(prefs.accentColorArgb) { mutableFloatStateOf(initialHsl.third) }
    var hexInput by remember(prefs.accentColorArgb) {
        mutableStateOf(ThemeColorGenerator.formatHexColor(prefs.accentColorArgb))
    }

    val cookiesFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull()
        if (!text.isNullOrBlank() && viewModel.importYouTubeCookiesText(text)) {
            onShowMessage(strings.ytCookiesImportedMsg)
        } else {
            onShowMessage(strings.ytCookiesInvalidMsg)
        }
    }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingActionAfterPerm?.invoke() ?: viewModel.scanDeviceMusic(onShowMessage)
        } else {
            onShowMessage(strings.noAudioPermMsg)
        }
        pendingActionAfterPerm = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settingsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back)
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // App Language Card
            item {
                SettingsCard(title = strings.languageCardTitle) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.languageCardSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            AppLanguage.SYSTEM to strings.languageSystem,
                            AppLanguage.TR to strings.languageTurkish,
                            AppLanguage.EN to strings.languageEnglish
                        ).forEach { (lang, label) ->
                            FilterChip(
                                selected = prefs.appLanguage == lang,
                                onClick = { viewModel.setAppLanguage(lang) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            // Streaming & Download Engine Card
            item {
                SettingsCard(title = strings.engineCardTitle) {
                    Text(
                        text = strings.engineCardSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Optional YouTube Account Cookies
            item {
                SettingsCard(title = strings.ytAccountTitle) {
                    Text(
                        text = if (isYouTubeSignedIn) strings.ytStatusConnected else strings.ytStatusOptional,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isYouTubeSignedIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.ytAccountDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { showYouTubeSignIn = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isYouTubeSignedIn) strings.ytRefreshSession else strings.ytSignInBtn)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { cookiesFileLauncher.launch(arrayOf("text/*", "*/*")) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.ytImportCookiesBtn)
                        }
                        if (isYouTubeSignedIn) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.signOutYouTube()
                                    onShowMessage(strings.ytSignedOutMsg)
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.ytSignOutBtn)
                            }
                        }
                    }
                }
            }

            // Default Format
            item {
                SettingsCard(title = strings.defaultFormatTitle) {
                    Text(
                        text = strings.defaultFormatSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = prefs.defaultFormat == fmt,
                                onClick = { viewModel.setDefaultFormat(fmt) },
                                label = { Text(fmt.displayName) }
                            )
                        }
                    }
                }
            }

            // Storage, Smart Cache & Local Scan
            item {
                SettingsCard(title = strings.storageLibraryTitle) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.saveFolderTitle,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = strings.saveFolderDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                audioPermission
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                viewModel.scanDeviceMusic(onShowMessage)
                            } else {
                                pendingActionAfterPerm = { viewModel.scanDeviceMusic(onShowMessage) }
                                permissionLauncher.launch(audioPermission)
                            }
                        },
                        enabled = !isScanning,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.scanningBtn)
                        } else {
                            Text(strings.scanLocalMusicBtn)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                audioPermission
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                viewModel.loadDeviceFolders()
                                showFolderFilterDialog = true
                            } else {
                                pendingActionAfterPerm = {
                                    viewModel.loadDeviceFolders()
                                    showFolderFilterDialog = true
                                }
                                permissionLauncher.launch(audioPermission)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.FolderOff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        val excludedCount = prefs.excludedScanFolders.size
                        Text(
                            if (excludedCount > 0) strings.folderFilterExcludedFn(excludedCount)
                            else strings.folderFilterBtn
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = strings.cacheSectionTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.cacheUsedFn(
                            FormatUtils.formatFileSize(cacheUsageBytes),
                            prefs.audioCacheLimitMb
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioCacheManager.SUPPORTED_LIMITS_MB.forEach { limitMb ->
                            val label = if (limitMb >= 1024) "1 GB" else "$limitMb MB"
                            FilterChip(
                                selected = prefs.audioCacheLimitMb == limitMb,
                                onClick = { viewModel.setAudioCacheLimitMb(limitMb) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { viewModel.clearAudioCache(onShowMessage) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.clearCacheBtn)
                    }
                }
            }

            // Playback & Appearance + Custom Accent Color Picker
            item {
                SettingsCard(title = strings.appearanceCardTitle) {
                    Text(
                        text = strings.themeModeLabel,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.localizedLabel(strings.isEnglish)) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.themeColorLabel,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        TextButton(onClick = { showCustomColorPicker = !showCustomColorPicker }) {
                            Icon(Icons.Rounded.ColorLens, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.customColorToggle)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThemeColorGenerator.PRESETS.forEach { preset ->
                            val selected = prefs.accentColorArgb == preset.argb
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.argb))
                                    .then(
                                        if (selected) {
                                            Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable {
                                        if (prefs.dynamicColor) viewModel.setDynamicColor(false)
                                        viewModel.setAccentColorArgb(preset.argb)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = if (strings.isEnglish) preset.nameEn else preset.nameTr,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = showCustomColorPicker) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val liveArgb = ThemeColorGenerator.hslToArgb(hueSlider, satSlider, lightSlider)

                            Text("${strings.hueLabel}: ${hueSlider.toInt()}°", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = hueSlider,
                                onValueChange = {
                                    hueSlider = it
                                    val newColor = ThemeColorGenerator.hslToArgb(hueSlider, satSlider, lightSlider)
                                    hexInput = ThemeColorGenerator.formatHexColor(newColor)
                                    if (prefs.dynamicColor) viewModel.setDynamicColor(false)
                                    viewModel.setAccentColorArgb(newColor)
                                },
                                valueRange = 0f..360f
                            )

                            Text("${strings.saturationLabel}: ${(satSlider * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = satSlider,
                                onValueChange = {
                                    satSlider = it
                                    val newColor = ThemeColorGenerator.hslToArgb(hueSlider, satSlider, lightSlider)
                                    hexInput = ThemeColorGenerator.formatHexColor(newColor)
                                    if (prefs.dynamicColor) viewModel.setDynamicColor(false)
                                    viewModel.setAccentColorArgb(newColor)
                                },
                                valueRange = 0.25f..1f
                            )

                            Text("${strings.lightnessLabel}: ${(lightSlider * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = lightSlider,
                                onValueChange = {
                                    lightSlider = it
                                    val newColor = ThemeColorGenerator.hslToArgb(hueSlider, satSlider, lightSlider)
                                    hexInput = ThemeColorGenerator.formatHexColor(newColor)
                                    if (prefs.dynamicColor) viewModel.setDynamicColor(false)
                                    viewModel.setAccentColorArgb(newColor)
                                },
                                valueRange = 0.25f..0.70f
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color(liveArgb))
                                )
                                OutlinedTextField(
                                    value = hexInput,
                                    onValueChange = { hexInput = it },
                                    label = { Text(strings.hexColorFieldLabel) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val parsed = ThemeColorGenerator.parseHexColor(hexInput)
                                        if (parsed != null) {
                                            if (prefs.dynamicColor) viewModel.setDynamicColor(false)
                                            viewModel.setAccentColorArgb(parsed)
                                        } else {
                                            onShowMessage(strings.invalidHexMsg)
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(strings.applyHexBtn)
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    viewModel.setAccentColorArgb(ThemeColorGenerator.DEFAULT_ACCENT_ARGB)
                                    hexInput = ThemeColorGenerator.formatHexColor(ThemeColorGenerator.DEFAULT_ACCENT_ARGB)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(strings.resetRedBtn)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.amoledTitle, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                strings.amoledDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.amoledDarkMode,
                            onCheckedChange = viewModel::setAmoledDarkMode
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.dynamicColorTitle, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                strings.dynamicColorDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.dynamicColor,
                            onCheckedChange = viewModel::setDynamicColor
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.adaptivePlayerTitle, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                strings.adaptivePlayerDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.adaptivePlayerColors,
                            onCheckedChange = viewModel::setAdaptivePlayerColors
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.crossfadeLabel, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = if (prefs.crossfadeSeconds == 0) strings.off else strings.secondsShortFn(prefs.crossfadeSeconds),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = prefs.crossfadeSeconds.toFloat(),
                        onValueChange = { viewModel.setCrossfadeSeconds(it.toInt()) },
                        valueRange = 0f..12f,
                        steps = 11
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.autoQueueTitle, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                strings.autoQueueDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.autoQueueEnabled,
                            onCheckedChange = viewModel::setAutoQueueEnabled
                        )
                    }
                }
            }

            // Stats & Backup
            item {
                SettingsCard(title = strings.backupStatsTitle) {
                    Button(
                        onClick = onOpenStats,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.BarChart, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.listeningStatsBtn)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { viewModel.exportBackup(onShowMessage) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.exportPlaylistsBtn)
                    }
                }
            }

            // Updates & About Card
            item {
                SettingsCard(title = strings.updatesCardTitle) {
                    Text(
                        text = strings.currentVersionFn(BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.checkForUpdates(onShowMessage) },
                        enabled = !isCheckingUpdate,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isCheckingUpdate) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.checkingUpdatesBtn)
                        } else {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.checkForUpdatesBtn)
                        }
                    }
                }
            }
        }
    }

    if (showFolderFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFolderFilterDialog = false },
            title = { Text(strings.folderFilterDialogTitle) },
            text = {
                if (isLoadingFolders) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(strings.loadingText)
                    }
                } else if (deviceFolders.isEmpty()) {
                    Text(strings.folderFilterDialogEmpty)
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                    ) {
                        items(deviceFolders, key = { it.folderName }) { folder ->
                            val included = folder.folderName !in prefs.excludedScanFolders
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.toggleExcludedFolder(folder.folderName) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = included,
                                    onCheckedChange = { viewModel.toggleExcludedFolder(folder.folderName) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder.folderName, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        strings.songsCountFn(folder.trackCount),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFolderFilterDialog = false }) {
                    Text(strings.close)
                }
            }
        )
    }

    if (showYouTubeSignIn) {
        YouTubeSignInDialog(
            onDismiss = { showYouTubeSignIn = false },
            onCookiesCaptured = { wwwCookies, mobileCookies ->
                showYouTubeSignIn = false
                if (viewModel.saveYouTubeCookies(wwwCookies, mobileCookies)) {
                    onShowMessage(strings.ytSavedMsg)
                } else {
                    onShowMessage(strings.ytCookiesInvalidMsg)
                }
            }
        )
    }

    updateDialogInfo?.let { info ->
        AlertDialog(
            onDismissRequest = viewModel::dismissUpdateDialog,
            icon = { Icon(Icons.Rounded.NewReleases, contentDescription = null) },
            title = { Text(strings.updateAvailableTitleFn(info.latestVersion)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (info.releaseNotes.isNotBlank()) {
                        Text(
                            text = info.releaseNotes.take(600),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    info.apkSizeBytes?.let { bytes ->
                        Text(
                            text = "APK: ${FormatUtils.formatFileSize(bytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                val targetUrl = info.apkDownloadUrl ?: info.releaseUrl
                Button(
                    onClick = {
                        viewModel.dismissUpdateDialog()
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (info.apkDownloadUrl != null) strings.updateDownloadApkBtn
                        else strings.updateReleasePageBtn
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissUpdateDialog) {
                    Text(strings.close)
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}
