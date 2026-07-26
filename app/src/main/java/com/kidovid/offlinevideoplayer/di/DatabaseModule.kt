package com.kidovid.offlinevideoplayer.di

import android.content.Context
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.local.UsageDao
import com.kidovid.offlinevideoplayer.data.local.ProgressDao
import com.kidovid.offlinevideoplayer.data.local.VideoDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VideoDatabase {
        return VideoDatabase.getDatabase(context)
    }

    @Provides
    fun provideVideoDao(database: VideoDatabase): VideoDao {
        return database.videoDao()
    }

    @Provides
    fun provideUsageDao(database: VideoDatabase): UsageDao {
        return database.usageDao()
    }

    @Provides
    fun provideProgressDao(database: VideoDatabase): ProgressDao {
        return database.progressDao()
    }
}
