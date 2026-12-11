package com.kidovid.offlinevideoplayer.data.manager

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TimeLimitManagerTest {
    private val settingsManager = mockk<SettingsManager>(relaxed = true)
    private val dispatcher = StandardTestDispatcher()
    private var now = 1_000L
    private var today = "2026-08-02"
    private var persistedUsed = 0L

    @Before
    fun setUp() {
        every { settingsManager.getDailyTimeLimit() } returns 0
        every { settingsManager.getTodayTimeUsed() } answers { persistedUsed }
        every { settingsManager.setTodayTimeUsed(any()) } answers { persistedUsed = firstArg() }
        every { settingsManager.getLastUsageDate() } returns today
    }

    @Test
    fun `disabled daily limit is never reached`() {
        val manager = manager()

        manager.checkLimit()

        assertFalse(manager.isTimeLimitReached.value)
    }

    @Test
    fun `persisted usage reaching the configured limit is blocked`() {
        every { settingsManager.getDailyTimeLimit() } returns 1
        every { settingsManager.getTodayTimeUsed() } returns 60_000L
        val manager = manager()

        manager.checkLimit()

        assertTrue(manager.isTimeLimitReached.value)
    }

    @Test
    fun `starting on a new day resets persisted usage and date`() = runTest(dispatcher) {
        every { settingsManager.getLastUsageDate() } returns "2026-08-01"
        val manager = manager()

        manager.startTracking()
        manager.stopTracking()

        verify { settingsManager.setTodayTimeUsed(0L) }
        verify { settingsManager.setLastUsageDate("2026-08-02") }
    }

    @Test
    fun `nested activities persist elapsed time only after final stop`() = runTest(dispatcher) {
        val manager = manager()
        manager.startTracking()
        manager.startTracking()
        elapsed = 61_000L

        manager.stopTracking()
        verify(exactly = 0) { settingsManager.setTodayTimeUsed(any()) }

        manager.stopTracking()
        verify(exactly = 1) { settingsManager.setTodayTimeUsed(60_000L) }
    }

    @Test
    fun `periodic tracking marks the limit reached`() = runTest(dispatcher) {
        every { settingsManager.getDailyTimeLimit() } returns 1
        val manager = manager()
        manager.startTracking()
        elapsed = 61_001L

        advanceTimeBy(60_000L)
        runCurrent()

        assertTrue(manager.isTimeLimitReached.value)
        manager.stopTracking()
    }

    @Test
    fun `each tick saves the session so far`() = runTest(dispatcher) {
        every { settingsManager.getDailyTimeLimit() } returns 60
        val manager = manager()
        manager.startTracking()
        elapsed = 61_000L

        advanceTimeBy(60_000L)
        runCurrent()

        verify { settingsManager.setTodayTimeUsed(60_000L) }
        manager.stopTracking()
    }

    @Test
    fun `last five minutes before the limit flag running low`() {
        every { settingsManager.getDailyTimeLimit() } returns 10
        persistedUsed = 6 * 60_000L
        val manager = manager()

        manager.checkLimit()

        assertTrue(manager.isTimeRunningLow.value)
        assertFalse(manager.isTimeLimitReached.value)
    }

    @Test
    fun `extra stop never persists a negative session`() {
        val manager = manager()

        manager.stopTracking()

        verify(exactly = 0) { settingsManager.setTodayTimeUsed(any()) }
    }

    private var elapsed = 1_000L

    private fun manager() = TimeLimitManager(
        settingsManager = settingsManager,
        nowMillis = { now },
        todayProvider = { today },
        dispatcher = dispatcher,
        elapsedMillis = { elapsed }
    )

    private fun givenLastSeen(wall: Long, elapsedAtThatTime: Long) {
        every { settingsManager.getLastSeenWallMillis() } returns wall
        every { settingsManager.getLastSeenElapsedMillis() } returns elapsedAtThatTime
    }

    @Test
    fun `moving the clock backwards to a previous date does not reset usage`() {
        every { settingsManager.getLastUsageDate() } returns "2026-08-03"
        givenLastSeen(wall = 100_000L, elapsedAtThatTime = 100_000L)
        now = 50_000L
        elapsed = 101_000L

        manager().startTracking()

        verify(exactly = 0) { settingsManager.setTodayTimeUsed(0L) }
    }

    @Test
    fun `moving the clock forward a day without real time passing does not reset usage`() {
        every { settingsManager.getLastUsageDate() } returns "2026-08-01"
        givenLastSeen(wall = 100_000L, elapsedAtThatTime = 100_000L)
        now = 100_000L + 24 * 60 * 60 * 1000L
        elapsed = 101_000L

        manager().startTracking()

        verify(exactly = 0) { settingsManager.setTodayTimeUsed(0L) }
    }

    @Test
    fun `a real day passing resets usage`() {
        every { settingsManager.getLastUsageDate() } returns "2026-08-01"
        givenLastSeen(wall = 100_000L, elapsedAtThatTime = 100_000L)
        val oneDay = 24 * 60 * 60 * 1000L
        now = 100_000L + oneDay
        elapsed = 100_000L + oneDay

        manager().startTracking()

        verify { settingsManager.setTodayTimeUsed(0L) }
    }
}
