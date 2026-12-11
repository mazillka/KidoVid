package com.kidovid.offlinevideoplayer.presentation.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ParentalLockoutTest {
    private var now = 0L
    private val lockout = ParentalLockout { now }

    @Test
    fun `first two wrong answers do not lock`() {
        repeat(2) { lockout.recordWrongAttempt() }
        assertEquals(0, lockout.secondsRemaining())
    }

    @Test
    fun `third wrong answer locks and the lock expires with time`() {
        repeat(3) { lockout.recordWrongAttempt() }
        assertEquals(15, lockout.secondsRemaining())
        now += 15_000
        assertEquals(0, lockout.secondsRemaining())
    }

    @Test
    fun `lockout doubles then caps and never overflows`() {
        repeat(40) { lockout.recordWrongAttempt() }
        assertEquals(120, lockout.secondsRemaining())
    }

    @Test
    fun `reset clears the lock`() {
        repeat(3) { lockout.recordWrongAttempt() }
        lockout.reset()
        assertEquals(0, lockout.secondsRemaining())
    }
}
