package com.kidovid.offlinevideoplayer.data.manager

import android.icu.text.SimpleDateFormat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimeLimitManager internal constructor(
    private val settingsManager: SettingsManager,
    private val nowMillis: () -> Long,
    private val todayProvider: () -> String,
    dispatcher: CoroutineDispatcher
) {
    @Inject
    constructor(settingsManager: SettingsManager) : this(
        settingsManager = settingsManager,
        nowMillis = System::currentTimeMillis,
        todayProvider = {
            SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        },
        dispatcher = Dispatchers.Main
    )

    private val _isTimeLimitReached = MutableStateFlow(false)
    val isTimeLimitReached: StateFlow<Boolean> = _isTimeLimitReached.asStateFlow()

    private var startTime: Long = 0
    private var activeActivities = 0
    private var trackingJob: Job? = null

    // This is a @Singleton with no onCleared()/onDestroy() hook of its own, so the scope
    // intentionally lives for the whole process lifetime and is never cancelled here.
    // SupervisorJob (rather than a plain Job) keeps an unexpected failure in trackingJob
    // from silently taking down anything else launched on this scope in the future.
    private val scope = CoroutineScope(dispatcher + SupervisorJob())

    fun startTracking() {
        checkAndResetDailyLimit()
        if (activeActivities == 0) {
            startTime = nowMillis()
            startJob()
        }
        activeActivities++
        checkLimit()
    }

    private fun startJob() {
        trackingJob?.cancel()
        trackingJob = scope.launch {
            while (true) {
                delay(60000) // Check every minute
                checkLimit()
            }
        }
    }

    fun stopTracking() {
        activeActivities--
        if (activeActivities <= 0) {
            activeActivities = 0
            trackingJob?.cancel()
            trackingJob = null
            
            if (startTime > 0) {
                val used = nowMillis() - startTime
                val totalUsed = settingsManager.getTodayTimeUsed() + used
                settingsManager.setTodayTimeUsed(totalUsed)
                startTime = 0
            }
        }
        checkLimit()
    }

    fun checkLimit() {
        val limitMinutes = settingsManager.getDailyTimeLimit()
        if (limitMinutes <= 0) {
            _isTimeLimitReached.value = false
            return
        }

        val limitMillis = limitMinutes * 60 * 1000L
        val currentSessionUsed = if (startTime > 0) nowMillis() - startTime else 0L
        val totalUsed = settingsManager.getTodayTimeUsed() + currentSessionUsed

        _isTimeLimitReached.value = totalUsed >= limitMillis
    }

    private fun checkAndResetDailyLimit() {
        val today = todayProvider()
        val lastDate = settingsManager.getLastUsageDate()
        if (today != lastDate) {
            settingsManager.setTodayTimeUsed(0L)
            settingsManager.setLastUsageDate(today)
            _isTimeLimitReached.value = false
        }
    }
}
