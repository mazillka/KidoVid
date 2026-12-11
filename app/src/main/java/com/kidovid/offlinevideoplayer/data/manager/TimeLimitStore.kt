package com.kidovid.offlinevideoplayer.data.manager

/** The slice of settings the daily time limit needs, so [TimeLimitManager] can't touch anything else. */
interface TimeLimitStore {
    fun getDailyTimeLimit(): Int
    fun setDailyTimeLimit(minutes: Int)
    fun getTodayTimeUsed(): Long
    fun setTodayTimeUsed(millis: Long)
    fun getLastUsageDate(): String
    fun setLastUsageDate(date: String)

    /** Wall-clock and elapsed-realtime snapshots used to detect clock tampering. */
    fun getLastSeenWallMillis(): Long
    fun getLastSeenElapsedMillis(): Long
    fun setLastSeen(wallMillis: Long, elapsedMillis: Long)
}
