package com.kidovid.offlinevideoplayer.di

import android.content.Context
import com.kidovid.offlinevideoplayer.data.local.ProgressDao
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.manager.ProgressManager
import com.kidovid.offlinevideoplayer.data.manager.ProgressManagerImpl
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.data.manager.SettingsManagerImpl
import com.kidovid.offlinevideoplayer.data.manager.AgeSignalsManager
import com.kidovid.offlinevideoplayer.data.manager.AgeSignalsManagerImpl
import com.kidovid.offlinevideoplayer.data.scanner.VideoScanner
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideSettingsManager(@ApplicationContext context: Context): SettingsManager {
        return SettingsManagerImpl(context)
    }

    @Provides
    @Singleton
    fun provideVideoScanner(
        videoDao: VideoDao,
        settingsManager: SettingsManager
    ): VideoScanner {
        return VideoScanner(videoDao, settingsManager)
    }

    @Provides
    @Singleton
    fun provideProgressManager(videoDao: VideoDao, progressDao: ProgressDao): ProgressManager {
        return ProgressManagerImpl(videoDao, progressDao)
    }

    @Provides
    @Singleton
    fun provideAgeSignalsManager(@ApplicationContext context: Context): AgeSignalsManager {
        return AgeSignalsManagerImpl(context)
    }

    @Provides
    @Singleton
    fun provideVideoRepository(
        videoDao: VideoDao,
        progressDao: ProgressDao,
        videoScanner: VideoScanner
    ): com.kidovid.offlinevideoplayer.domain.repository.VideoRepository {
        return com.kidovid.offlinevideoplayer.data.repository.VideoRepositoryImpl(videoDao, progressDao, videoScanner)
    }
}
