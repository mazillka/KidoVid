package com.kidovid.offlinevideoplayer.presentation.player

import androidx.compose.ui.input.key.Key

/** How far the left and right arrows jump while the controls are hidden. */
const val REMOTE_SEEK_STEP_MS = 10_000L

/** What a TV remote can ask the player to do. */
class RemoteActions(
    val togglePlayPause: () -> Unit,
    val play: () -> Unit,
    val pause: () -> Unit,
    val seekBy: (Long) -> Unit,
    val next: () -> Unit,
    val previous: () -> Unit,
    val showControls: () -> Unit
)

/**
 * Maps a remote-control key press to a player action. Media keys always work; the arrows and the
 * center button only act while the controls are hidden, so they can still move focus between buttons.
 * Returns true when the key was used.
 */
fun handleRemoteKey(key: Key, overlayVisible: Boolean, actions: RemoteActions): Boolean {
    val handled = when (key) {
        Key.MediaPlayPause -> actions.togglePlayPause()
        Key.MediaPlay -> actions.play()
        Key.MediaPause -> actions.pause()
        Key.MediaNext -> actions.next()
        Key.MediaPrevious -> actions.previous()
        Key.MediaFastForward -> actions.seekBy(REMOTE_SEEK_STEP_MS)
        Key.MediaRewind -> actions.seekBy(-REMOTE_SEEK_STEP_MS)
        else -> return handleControlHiddenKey(key, overlayVisible, actions)
    }
    return handled == Unit
}

private fun handleControlHiddenKey(key: Key, overlayVisible: Boolean, actions: RemoteActions): Boolean {
    if (overlayVisible) return false
    return when (key) {
        Key.DirectionLeft -> true.also { actions.seekBy(-REMOTE_SEEK_STEP_MS) }
        Key.DirectionRight -> true.also { actions.seekBy(REMOTE_SEEK_STEP_MS) }
        Key.DirectionCenter, Key.Enter, Key.DirectionUp, Key.DirectionDown -> true.also { actions.showControls() }
        else -> false
    }
}
