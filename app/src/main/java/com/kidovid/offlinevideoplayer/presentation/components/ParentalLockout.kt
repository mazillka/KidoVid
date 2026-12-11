package com.kidovid.offlinevideoplayer.presentation.components

import android.os.SystemClock

private const val FREE_ATTEMPTS = 3
private const val BASE_LOCKOUT_SECONDS = 15
private const val MAX_LOCKOUT_SECONDS = 120
private const val MAX_DOUBLINGS = 3
private const val MILLIS_PER_SECOND = 1000L

/**
 * Escalating lockout after repeated wrong parental-gate answers.
 *
 * Lives outside the dialog so closing and reopening the dialog does not hand a child a fresh
 * set of guesses. Uses the monotonic clock so changing the device clock does not skip it.
 */
class ParentalLockout(private val elapsedMillis: () -> Long = SystemClock::elapsedRealtime) {
    private var wrongAttempts = 0
    private var lockedUntilMillis = 0L

    fun secondsRemaining(): Int {
        val remainingMillis = lockedUntilMillis - elapsedMillis()
        return if (remainingMillis <= 0) 0 else ((remainingMillis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND).toInt()
    }

    fun recordWrongAttempt() {
        wrongAttempts++
        if (wrongAttempts < FREE_ATTEMPTS) return
        // Cap the shift so many wrong attempts can't overflow the Int back to a short lockout.
        val doublings = (wrongAttempts - FREE_ATTEMPTS).coerceAtMost(MAX_DOUBLINGS)
        val seconds = (BASE_LOCKOUT_SECONDS shl doublings).coerceAtMost(MAX_LOCKOUT_SECONDS)
        lockedUntilMillis = elapsedMillis() + seconds * MILLIS_PER_SECOND
    }

    fun reset() {
        wrongAttempts = 0
        lockedUntilMillis = 0L
    }
}

/** Process-wide instance shared by every parental gate dialog. */
val SharedParentalLockout = ParentalLockout()
