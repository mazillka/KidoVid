package com.kidovid.offlinevideoplayer.data.manager

import android.icu.text.SimpleDateFormat
import android.os.SystemClock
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
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

@Singleton
class TimeLimitManager internal constructor(
    private val settingsManager: SettingsManager,
    private val nowMillis: () -> Long,
    private val todayProvider: () -> String,
    dispatcher: CoroutineDispatcher,
    // Monotonic clock (survives wall-clock edits). Defaults to nowMillis so tests see no tampering.
    private val elapsedMillis: () -> Long = nowMillis
) {
    @Inject
    constructor(settingsManager: SettingsManager) : this(
        settingsManager = settingsManager,
        nowMillis = System::currentTimeMillis,
        todayProvider = {
            SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        },
        dispatcher = Dispatchers.Main,
        elapsedMillis = SystemClock::elapsedRealtime
    )

    private val _isTimeLimitReached = MutableStateFlow(false)
    val isTimeLimitReached: StateFlow<Boolean> = _isTimeLimitReached.asStateFlow()

    /** True during the last few minutes before the daily limit, so the UI can give a heads-up. */
    private val _isTimeRunningLow = MutableStateFlow(false)
    val isTimeRunningLow: StateFlow<Boolean> = _isTimeRunningLow.asStateFlow()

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
            // Monotonic clock: moving the device clock must not change time used.
            startTime = elapsedMillis()
            startJob()
        }
        activeActivities++
        checkLimit()
    }

    private fun startJob() {
        trackingJob?.cancel()
        trackingJob = scope.launch {
            while (true) {
                delay(LIMIT_CHECK_INTERVAL)
                // Save time as we go so a killed process loses at most one interval.
                checkAndResetDailyLimit()
                commitSessionTime()
                checkLimit()
            }
        }
    }

    /** Moves the running session's time into today's saved total and restarts the session. */
    private fun commitSessionTime() {
        if (startTime <= 0) return
        val now = elapsedMillis()
        settingsManager.setTodayTimeUsed(settingsManager.getTodayTimeUsed() + (now - startTime))
        startTime = now
    }

    fun stopTracking() {
        activeActivities--
        if (activeActivities <= 0) {
            activeActivities = 0
            trackingJob?.cancel()
            trackingJob = null

            commitSessionTime()
            startTime = 0
        }
        checkLimit()
    }

    fun checkLimit() {
        checkAndResetDailyLimit()
        val limitMinutes = settingsManager.getDailyTimeLimit()
        if (limitMinutes <= 0) {
            _isTimeLimitReached.value = false
            _isTimeRunningLow.value = false
            return
        }

        val limitMillis = limitMinutes.minutes.inWholeMilliseconds
        val currentSessionUsed = if (startTime > 0) elapsedMillis() - startTime else 0L
        val totalUsed = settingsManager.getTodayTimeUsed() + currentSessionUsed
        val remainingMillis = limitMillis - totalUsed

        _isTimeLimitReached.value = remainingMillis <= 0
        _isTimeRunningLow.value = remainingMillis in 1..LOW_TIME_WARNING_MILLIS
    }

    private fun checkAndResetDailyLimit() {
        val today = todayProvider()
        if (today != settingsManager.getLastUsageDate()) {
            if (!dayChangeIsTrusted()) return // looks like a clock edit: keep today's usage
            settingsManager.setTodayTimeUsed(0L)
            settingsManager.setLastUsageDate(today)
            // A session spanning midnight must not carry yesterday's time into the new day.
            if (startTime > 0) startTime = elapsedMillis()
            _isTimeLimitReached.value = false
        }
        settingsManager.setLastSeen(nowMillis(), elapsedMillis())
    }

    // The date changed. Believe it only if the wall clock advanced about as much as the
    // monotonic clock did (a real day passing), not if someone moved the clock.
    private fun dayChangeIsTrusted(): Boolean {
        val lastWall = settingsManager.getLastSeenWallMillis()
        if (lastWall == 0L) return true // first run
        val wallDelta = nowMillis() - lastWall
        if (wallDelta < 0) return false // clock moved backwards
        val elapsedDelta = elapsedMillis() - settingsManager.getLastSeenElapsedMillis()
        if (elapsedDelta < 0) return true // rebooted, can't compare
        // Escape hatch so legitimate NTP drift can't lock the limit forever.
        return elapsedDelta >= DAY_MILLIS || wallDelta - elapsedDelta <= CLOCK_TOLERANCE_MILLIS
    }

    private companion object {
        val LIMIT_CHECK_INTERVAL = 1.minutes
        val DAY_MILLIS = 1.days.inWholeMilliseconds
        val CLOCK_TOLERANCE_MILLIS = 5.minutes.inWholeMilliseconds
        val LOW_TIME_WARNING_MILLIS = 5.minutes.inWholeMilliseconds
    }
}
