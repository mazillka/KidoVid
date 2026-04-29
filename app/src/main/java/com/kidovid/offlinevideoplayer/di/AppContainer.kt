package com.kidovid.offlinevideoplayer.di

import android.content.Context
import com.kidovid.offlinevideoplayer.data.local.VideoDatabase
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.data.manager.SettingsManagerImpl
import com.kidovid.offlinevideoplayer.data.manager.ProgressManager
import com.kidovid.offlinevideoplayer.data.manager.ProgressManagerImpl
import com.kidovid.offlinevideoplayer.data.scanner.VideoScanner

interface AppContainer {
    val videoDatabase: VideoDatabase
    val videoDao: VideoDao
    val settingsManager: SettingsManager
    val videoScanner: VideoScanner
    val progressManager: ProgressManager
}

class DefaultAppContainer(private val context: Context) : AppContainer {
    override val videoDatabase: VideoDatabase by lazy {
        VideoDatabase.getDatabase(context)
    }

    override val videoDao: VideoDao by lazy {
        videoDatabase.videoDao()
    }

    override val settingsManager: SettingsManager by lazy {
        SettingsManagerImpl(context)
    }

    override val videoScanner: VideoScanner by lazy {
        VideoScanner(videoDao, settingsManager)
    }

    override val progressManager: ProgressManager by lazy {
        ProgressManagerImpl(videoDao)
    }
}
