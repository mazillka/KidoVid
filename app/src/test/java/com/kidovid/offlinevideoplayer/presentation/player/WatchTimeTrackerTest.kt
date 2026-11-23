package com.kidovid.offlinevideoplayer.presentation.player

import org.junit.Assert.assertEquals
import org.junit.Test

class WatchTimeTrackerTest {
    private var now = 0L
    private val tracker = WatchTimeTracker { now }

    @Test
    fun `paused time is not counted`() {
        tracker.onPlayingChanged(true)
        now = 5_000
        tracker.onPlayingChanged(false)
        now = 60_000

        assertEquals(5_000L, tracker.takeWatchedMs())
    }

    @Test
    fun `playing time since the last take is included and the measurement restarts`() {
        tracker.onPlayingChanged(true)
        now = 3_000
        assertEquals(3_000L, tracker.takeWatchedMs())

        now = 7_000
        assertEquals(4_000L, tracker.takeWatchedMs())
    }

    @Test
    fun `repeated playing notifications do not restart the clock`() {
        tracker.onPlayingChanged(true)
        now = 2_000
        tracker.onPlayingChanged(true)
        now = 4_000

        assertEquals(4_000L, tracker.takeWatchedMs())
    }

    @Test
    fun `nothing is counted when never playing`() {
        now = 10_000
        assertEquals(0L, tracker.takeWatchedMs())
    }
}
