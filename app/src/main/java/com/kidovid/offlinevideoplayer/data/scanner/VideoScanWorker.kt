package com.kidovid.offlinevideoplayer.data.scanner

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class VideoScanWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val settingsManager: SettingsManager,
    private val videoScanner: VideoScanner
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {

        val folders = settingsManager.getRootFolders()
        val isPremium = settingsManager.isPremium()

        if (folders.isEmpty()) {
            return Result.success()
        }

        return try {
            Log.d("VideoScanWorker", "Starting background scan for ${folders.size} folders")
            
            // We don't really need to collect and update UI from here,
            // but running the scan will update the database via VideoScanner's internal logic.
            videoScanner.scanCategories(applicationContext, folders, isPremium).collect { }
            
            Log.d("VideoScanWorker", "Background scan completed successfully")
            Result.success()
        } catch (e: Exception) {
            Log.e("VideoScanWorker", "Background scan failed", e)
            ListenableWorker.Result.retry()
        }
    }
}
