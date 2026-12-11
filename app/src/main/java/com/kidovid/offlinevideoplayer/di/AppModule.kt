package com.kidovid.offlinevideoplayer.di

import com.kidovid.offlinevideoplayer.data.manager.AgeSignalsManager
import com.kidovid.offlinevideoplayer.data.manager.AgeSignalsManagerImpl
import com.kidovid.offlinevideoplayer.data.manager.ProgressManager
import com.kidovid.offlinevideoplayer.data.manager.ProgressManagerImpl
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.data.manager.SettingsManagerImpl
import com.kidovid.offlinevideoplayer.data.manager.TimeLimitStore
import com.kidovid.offlinevideoplayer.data.repository.VideoRepositoryImpl
import com.kidovid.offlinevideoplayer.domain.repository.VideoRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds each interface to its implementation; the implementations declare their own dependencies. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    abstract fun bindSettingsManager(impl: SettingsManagerImpl): SettingsManager

    @Binds
    abstract fun bindTimeLimitStore(impl: SettingsManagerImpl): TimeLimitStore

    @Binds
    abstract fun bindProgressManager(impl: ProgressManagerImpl): ProgressManager

    @Binds
    abstract fun bindAgeSignalsManager(impl: AgeSignalsManagerImpl): AgeSignalsManager

    @Binds
    abstract fun bindVideoRepository(impl: VideoRepositoryImpl): VideoRepository
}
