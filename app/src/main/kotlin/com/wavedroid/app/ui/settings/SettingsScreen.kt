package com.wavedroid.app.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wavedroid.app.domain.model.AudioFormat
import com.wavedroid.app.domain.model.ThemeMode

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenStats: () -> Unit = {},
    onShowMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isUpdating by viewModel.isUpdatingYtDlp.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanningAudio.collectAsStateWithLifecycle()
    val deviceFolders by viewModel.deviceFolders.collectAsStateWithLifecycle()
    val isLoadingFolders by viewModel.isLoadingFolders.collectAsStateWithLifecycle()
    val isYouTubeSignedIn by viewModel.isYouTubeSignedIn.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showFolderFilterDialog by remember { mutableStateOf(false) }
    var showYouTubeSignIn by remember { mutableStateOf(false) }
    var pendingActionAfterPerm by remember { mutableStateOf<(() -> Unit)?>(null) }

    val cookiesFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull()
        if (!text.isNullOrBlank() && viewModel.importYouTubeCookiesText(text)) {
            onShowMessage("YouTube cookies.txt içe aktarıldı.")
        } else {
            onShowMessage("Geçerli bir YouTube Netscape cookies.txt dosyası seçilmedi.")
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
            onShowMessage("Cihazdaki müzikleri taramak için medya okuma izni gerekli.")
        }
        pendingActionAfterPerm = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ayarlar") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // yt-dlp Engine Card
            item {
                SettingsCard(title = "yt-dlp İndirme Motoru") {
                    Text(
                        text = "Sürüm: ${prefs.ytDlpVersion.ifBlank { "Hazır" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.updateYtDlp(onShowMessage) },
                        enabled = !isUpdating,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isUpdating) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Güncelleniyor...")
                        } else {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("yt-dlp Motorunu Güncelle")
                        }
                    }
                }
            }

            // Optional YouTube Account Cookies
            item {
                SettingsCard(title = "YouTube Hesabı") {
                    Text(
                        text = if (isYouTubeSignedIn) {
                            "Durum: Bağlı"
                        } else {
                            "Durum: Bağlı değil (Opsiyonel)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isYouTubeSignedIn) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "YouTube bot doğrulaması veya yaş/oturum kısıtlaması istediğinde giriş yapabilirsin. Çerezler yalnızca cihazında tutulur.",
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
                        Text(if (isYouTubeSignedIn) "Oturumu Yenile" else "YouTube ile Giriş Yap")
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
                            Text("cookies.txt İçe Aktar")
                        }
                        if (isYouTubeSignedIn) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.signOutYouTube()
                                    onShowMessage("YouTube oturumu temizlendi.")
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Çıkış Yap")
                            }
                        }
                    }
                }
            }

            // Default Format & Quality
            item {
                SettingsCard(title = "Varsayılan İndirme Formatı") {
                    Text(
                        text = "Hızlı ekleme (+) ve toplu listelerde kullanılacak format",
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

                    if (prefs.defaultFormat == AudioFormat.MP3) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "MP3 Bitrate",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(128, 192, 320).forEach { kbps ->
                                FilterChip(
                                    selected = prefs.defaultBitrate == kbps,
                                    onClick = { viewModel.setDefaultBitrate(kbps) },
                                    label = { Text("$kbps kbps") }
                                )
                            }
                        }
                    }
                }
            }

            // Storage & Local Scan
            item {
                SettingsCard(title = "Depolama ve Yerel Kütüphane") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Kayıt Klasörü: Music/WaveDroid/",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = "İndirilen tüm müzikler genel Müzik klasöründe saklanır.",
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
                            Text("Taranıyor...")
                        } else {
                            Text("Cihazdaki Yerel Müzikleri Tara")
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
                            if (excludedCount > 0) "Klasör Filtresi ($excludedCount hariç)"
                            else "Klasör Filtresi (Hariç Tutulanlar)"
                        )
                    }
                }
            }

            // Playback & Appearance
            item {
                SettingsCard(title = "Oynatıcı ve Görünüm") {
                    Text(
                        text = "Tema Modu",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("AMOLED Saf Siyah Tema", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Koyu modda OLED ekranlar için tam siyah arka plan",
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
                            Text("Material You Dinamik Renk", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Android 12+ duvar kağıdı renklerini kullan",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.dynamicColor,
                            onCheckedChange = viewModel::setDynamicColor
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Çapraz Geçiş (Crossfade)", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = if (prefs.crossfadeSeconds == 0) "Kapalı" else "${prefs.crossfadeSeconds} sn",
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
                            Text("Akıllı Radyo (Otomatik Sıra)", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Çalma sırası bitince benzer yerel şarkıları ekle",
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
                SettingsCard(title = "İstatistik ve Yedekleme") {
                    Button(
                        onClick = onOpenStats,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.BarChart, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("WaveDroid Özet (Dinleme İstatistikleri)")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { viewModel.exportBackup(onShowMessage) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Çalma Listelerini JSON Olarak Yedekle")
                    }
                }
            }
        }
    }

    if (showFolderFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFolderFilterDialog = false },
            title = { Text("Taranacak Klasörler") },
            text = {
                if (isLoadingFolders) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Klasörler okunuyor...")
                    }
                } else if (deviceFolders.isEmpty()) {
                    Text("Cihazda ses klasörü bulunamadı.")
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
                                        "${folder.trackCount} ses dosyası",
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
                    Text("Tamam")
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
                    onShowMessage("YouTube hesabı bağlandı.")
                } else {
                    onShowMessage("YouTube oturum çerezleri kaydedilemedi.")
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
