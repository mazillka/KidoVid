package com.kidovid.offlinevideoplayer.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kidovid.offlinevideoplayer.data.manager.TimeLimitManager
import com.kidovid.offlinevideoplayer.presentation.main.HomeRoute
import com.kidovid.offlinevideoplayer.presentation.main.MainViewModel
import com.kidovid.offlinevideoplayer.presentation.player.PlaybackQueue
import com.kidovid.offlinevideoplayer.presentation.player.VideoPlayerRoute
import com.kidovid.offlinevideoplayer.presentation.settings.SettingsRoute
import com.kidovid.offlinevideoplayer.ui.theme.KidsFriendlyVideoPlayerTheme
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode

private object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val PLAYER = "player"
}

/** The app's three screens. The back button, and each screen's own close action, return to the previous one. */
@Composable
fun AppNavHost(
    mainViewModel: MainViewModel,
    playbackQueue: PlaybackQueue,
    timeLimitManager: TimeLimitManager
) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeRoute(
                viewModel = mainViewModel,
                onShowSettings = { navController.navigate(Routes.SETTINGS) },
                onPlayVideo = { video, playlist ->
                    playbackQueue.set(video, playlist)
                    navController.navigate(Routes.PLAYER)
                }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsRoute(onBack = { navController.popBackStack() })
        }
        composable(Routes.PLAYER) {
            // The player is always dark so it never lights up a dark room.
            KidsFriendlyVideoPlayerTheme(themeMode = ThemeMode.OLED) {
                VideoPlayerRoute(
                    onClose = { navController.popBackStack() },
                    timeLimitManager = timeLimitManager
                )
            }
        }
    }
}
