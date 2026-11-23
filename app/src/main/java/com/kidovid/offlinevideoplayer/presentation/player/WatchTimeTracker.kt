package com.kidovid.offlinevideoplayer.presentation.player

/**
 * Measures time a video was actually playing (paused or buffering time is excluded),
 * so usage statistics reflect watching rather than time spent on the player screen.
 */
class WatchTimeTracker(private val nowMillis: () -> Long = System::currentTimeMillis) {
    private var accumulatedMs = 0L
    private var playingSinceMs: Long? = null

    fun onPlayingChanged(isPlaying: Boolean) {
        val now = nowMillis()
        val since = playingSinceMs
        when {
            isPlaying && since == null -> playingSinceMs = now
            !isPlaying && since != null -> {
                accumulatedMs += now - since
                playingSinceMs = null
            }
        }
    }

    /** Returns the playing time gathered since the last call and starts a new measurement. */
    fun takeWatchedMs(): Long {
        val now = nowMillis()
        val since = playingSinceMs
        val total = accumulatedMs + if (since != null) now - since else 0L
        accumulatedMs = 0L
        if (since != null) playingSinceMs = now
        return total
    }
}
