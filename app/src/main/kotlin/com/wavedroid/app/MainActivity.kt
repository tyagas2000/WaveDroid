package com.wavedroid.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wavedroid.app.data.local.UserPreferences
import com.wavedroid.app.data.local.UserPreferencesRepository
import com.wavedroid.app.ui.WaveDroidApp
import com.wavedroid.app.ui.i18n.AppLocalization
import com.wavedroid.app.ui.i18n.LocalStrings
import com.wavedroid.app.ui.theme.WaveDroidTheme
import com.wavedroid.app.util.ShareIntentParser
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var preferencesRepository: UserPreferencesRepository

    private val sharedUrlFlow = MutableStateFlow<String?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        handleIncomingIntent(intent)

        setContent {
            val prefs by preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            val sharedUrl by sharedUrlFlow.collectAsStateWithLifecycle()
            val strings = AppLocalization.stringsFor(prefs.appLanguage)

            CompositionLocalProvider(LocalStrings provides strings) {
                WaveDroidTheme(
                    themeMode = prefs.themeMode,
                    amoledDarkMode = prefs.amoledDarkMode,
                    dynamicColor = prefs.dynamicColor,
                    accentColorArgb = prefs.accentColorArgb
                ) {
                    WaveDroidApp(
                        sharedUrl = sharedUrl,
                        onConsumeSharedUrl = { sharedUrlFlow.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            ShareIntentParser.extractYouTubeUrl(text)?.let { url ->
                sharedUrlFlow.value = url
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
