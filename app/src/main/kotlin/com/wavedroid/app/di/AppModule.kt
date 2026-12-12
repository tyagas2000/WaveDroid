package com.wavedroid.app.di

import android.content.Context
import androidx.room.Room
import com.wavedroid.app.data.local.DownloadTaskDao
import com.wavedroid.app.data.local.PlayEventDao
import com.wavedroid.app.data.local.PlaylistDao
import com.wavedroid.app.data.local.SearchHistoryDao
import com.wavedroid.app.data.local.TrackDao
import com.wavedroid.app.data.local.WaveDroidDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .build()

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): WaveDroidDatabase =
        Room.databaseBuilder(
            context,
            WaveDroidDatabase::class.java,
            "wavedroid.db"
        )
            .addMigrations(WaveDroidDatabase.MIGRATION_1_2)
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideTrackDao(db: WaveDroidDatabase): TrackDao = db.trackDao()

    @Provides
    fun providePlaylistDao(db: WaveDroidDatabase): PlaylistDao = db.playlistDao()

    @Provides
    fun provideDownloadTaskDao(db: WaveDroidDatabase): DownloadTaskDao = db.downloadTaskDao()

    @Provides
    fun provideSearchHistoryDao(db: WaveDroidDatabase): SearchHistoryDao = db.searchHistoryDao()

    @Provides
    fun providePlayEventDao(db: WaveDroidDatabase): PlayEventDao = db.playEventDao()
}
