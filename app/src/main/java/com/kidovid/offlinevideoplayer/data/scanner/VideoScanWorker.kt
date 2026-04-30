package com.kidovid.offlinevideoplayer.data.scanner

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import kotlinx.coroutines.flow.collect

class VideoScanWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as com.kidovid.offlinevideoplayer.App
        val container = app.container
        val settingsManager = container.settingsManager
        val videoScanner = container.videoScanner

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
