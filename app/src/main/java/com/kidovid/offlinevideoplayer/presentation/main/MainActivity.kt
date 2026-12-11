package com.kidovid.offlinevideoplayer.presentation.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.presentation.navigation.AppNavHost
import com.kidovid.offlinevideoplayer.presentation.player.PlaybackQueue
import com.google.android.gms.cast.framework.CastContext
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import com.kidovid.offlinevideoplayer.presentation.util.hideSystemBars
import com.kidovid.offlinevideoplayer.data.manager.TimeLimitManager
import com.kidovid.offlinevideoplayer.ui.theme.KidsFriendlyVideoPlayerTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** How long before the sleep timer ends the app warns that it is about to close. */
private val SLEEP_WARNING_LEAD_MILLIS = 1.minutes.inWholeMilliseconds

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject
    lateinit var timeLimitManager: TimeLimitManager

    @Inject
    lateinit var playbackQueue: PlaybackQueue

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Initialize CastContext to avoid a crash on first use of the player's MediaRouteButton.
        try {
            CastContext.getSharedInstance(this)
        } catch (e: Exception) {
            Log.e("MainActivity", "CastContext initialization failed", e)
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val isTimeLimitReached by timeLimitManager.isTimeLimitReached.collectAsStateWithLifecycle()

            splashScreen.setKeepOnScreenCondition { false }

            KidsFriendlyVideoPlayerTheme(themeMode = state.themeMode) {
                if (isTimeLimitReached) {
                    TimeLimitScreen()
                } else {
                    SleepTimerEffect(minutes = state.sleepTimer, onTimerEnded = { finish() })
                    AppNavHost(
                        mainViewModel = viewModel,
                        playbackQueue = playbackQueue,
                        timeLimitManager = timeLimitManager
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        timeLimitManager.startTracking()
    }

    override fun onStop() {
        super.onStop()
        timeLimitManager.stopTracking()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }
}

/** Closes the app after [minutes] of use, with a warning a minute before. Does nothing when the timer is off. */
@Composable
private fun SleepTimerEffect(minutes: Int, onTimerEnded: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val endTime = rememberSaveable(minutes) {
        if (minutes > 0) System.currentTimeMillis() + minutes.minutes.inWholeMilliseconds else 0L
    }

    LaunchedEffect(endTime) {
        if (endTime <= 0L) return@LaunchedEffect
        val remaining = endTime - System.currentTimeMillis()
        if (remaining > SLEEP_WARNING_LEAD_MILLIS) {
            delay(remaining - SLEEP_WARNING_LEAD_MILLIS)
            Toast.makeText(context, resources.getString(R.string.sleep_timer_warning), Toast.LENGTH_LONG).show()
            delay(SLEEP_WARNING_LEAD_MILLIS)
        } else if (remaining > 0L) {
            delay(remaining)
        }
        onTimerEnded()
    }
}
