package com.wavedroid.app

import android.app.Application
import com.wavedroid.app.downloader.NewPipeYouTubeEngine
import com.wavedroid.app.downloader.YtDlpEngine
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class WaveDroidApplication : Application() {

    @Inject lateinit var ytDlpEngine: YtDlpEngine
    @Inject lateinit var newPipeYouTubeEngine: NewPipeYouTubeEngine

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        newPipeYouTubeEngine.ensureInitialized()
        appScope.launch {
            ytDlpEngine.ensureInitialized()
        }
    }
}
