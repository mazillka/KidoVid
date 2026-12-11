package com.kidovid.offlinevideoplayer.presentation.player

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteKeysTest {
    private val log = mutableListOf<String>()
    private val actions = RemoteActions(
        togglePlayPause = { log += "toggle" },
        play = { log += "play" },
        pause = { log += "pause" },
        seekBy = { log += "seek $it" },
        next = { log += "next" },
        previous = { log += "previous" },
        showControls = { log += "show" }
    )

    @Test
    fun `media keys work with the controls visible or hidden`() {
        assertTrue(handleRemoteKey(Key.MediaPlayPause, overlayVisible = true, actions = actions))
        assertTrue(handleRemoteKey(Key.MediaNext, overlayVisible = false, actions = actions))
        assertTrue(handleRemoteKey(Key.MediaRewind, overlayVisible = true, actions = actions))

        assertEquals(listOf("toggle", "next", "seek -10000"), log)
    }

    @Test
    fun `arrows seek and center shows the controls while they are hidden`() {
        handleRemoteKey(Key.DirectionRight, overlayVisible = false, actions = actions)
        handleRemoteKey(Key.DirectionLeft, overlayVisible = false, actions = actions)
        handleRemoteKey(Key.DirectionCenter, overlayVisible = false, actions = actions)

        assertEquals(listOf("seek 10000", "seek -10000", "show"), log)
    }

    @Test
    fun `arrows and center are left to focus navigation while the controls are visible`() {
        assertFalse(handleRemoteKey(Key.DirectionRight, overlayVisible = true, actions = actions))
        assertFalse(handleRemoteKey(Key.DirectionCenter, overlayVisible = true, actions = actions))

        assertTrue(log.isEmpty())
    }

    @Test
    fun `unrelated keys are ignored`() {
        assertFalse(handleRemoteKey(Key.A, overlayVisible = false, actions = actions))
    }
}
