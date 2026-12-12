package com.wavedroid.app

import android.app.Application
import com.wavedroid.app.downloader.NewPipeYouTubeEngine
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class WaveDroidApplication : Application() {

    @Inject lateinit var newPipeYouTubeEngine: NewPipeYouTubeEngine

    override fun onCreate() {
        super.onCreate()
        newPipeYouTubeEngine.ensureInitialized()
    }
}
