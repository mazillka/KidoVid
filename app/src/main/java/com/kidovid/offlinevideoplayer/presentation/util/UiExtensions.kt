package com.kidovid.offlinevideoplayer.presentation.util

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.WindowManager
import android.widget.Toast
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.kidovid.offlinevideoplayer.R

/**
 * Hides the status/navigation bars for an immersive full-screen experience, keeping them
 * revealable with an edge swipe. Shared by [MainActivity][com.kidovid.offlinevideoplayer.presentation.main.MainActivity]
 * and [VideoPlayerActivity][com.kidovid.offlinevideoplayer.presentation.player.VideoPlayerActivity].
 */
fun Activity.hideSystemBars() {
    val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
    windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        window.attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }
}

/** Shown wherever a non-premium user hits the free-tier favorites cap. */
fun Context.showFavoriteLimitReachedToast() {
    Toast.makeText(this, R.string.premium_limit_favorites, Toast.LENGTH_LONG).show()
}
