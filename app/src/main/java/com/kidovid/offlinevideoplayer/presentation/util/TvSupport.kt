package com.kidovid.offlinevideoplayer.presentation.util

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.border
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme

private const val FOCUSED_SCALE = 1.06f
private val FOCUS_BORDER_WIDTH = 3.dp

/** True when the app runs on an Android TV, where a remote's D-pad replaces the touch screen. */
fun Context.isTelevision(): Boolean {
    val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    return uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
}

/**
 * Makes the focused control obvious for D-pad and keyboard users: a colored outline and a slight zoom.
 * Place it before `clickable`, so it observes that control's focus.
 */
fun Modifier.focusHighlight(shape: Shape): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val color = MaterialTheme.colorScheme.primary
    this
        .onFocusChanged { focused = it.isFocused || it.hasFocus }
        .scale(if (focused) FOCUSED_SCALE else 1f)
        .then(if (focused) Modifier.border(FOCUS_BORDER_WIDTH, color, shape) else Modifier)
}
