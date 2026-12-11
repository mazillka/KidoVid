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
import com.kidovid.offlinevideoplayer.presentation.settings.SettingsActivity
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

/** How long the animated splash screen stays visible. */

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject
    lateinit var timeLimitManager: TimeLimitManager

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()

        setContent {
            val context = LocalContext.current
            val resources = LocalResources.current
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val isTimeLimitReached by timeLimitManager.isTimeLimitReached.collectAsStateWithLifecycle()

            val currentTheme = state.themeMode
            
            KidsFriendlyVideoPlayerTheme(themeMode = currentTheme) {
                if (isTimeLimitReached) {
                    TimeLimitScreen()
                } else {
                    var hasPermission by remember {
                        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Manifest.permission.READ_MEDIA_VIDEO
                        } else {
                            Manifest.permission.READ_EXTERNAL_STORAGE
                        }
                        androidx.compose.runtime.mutableStateOf(
                            ContextCompat.checkSelfPermission(
                                context,
                                permission
                            ) == PackageManager.PERMISSION_GRANTED
                        )
                    }

                    val sleepTimerEndTime = androidx.compose.runtime.saveable.rememberSaveable(state.sleepTimer) {
                        if (state.sleepTimer > 0)
                            System.currentTimeMillis() + state.sleepTimer.minutes.inWholeMilliseconds
                        else 0L
                    }

                    LaunchedEffect(sleepTimerEndTime) {
                        if (sleepTimerEndTime > 0L) {
                            val remaining = sleepTimerEndTime - System.currentTimeMillis()
                            if (remaining <= 0L) {
                                finish()
                                return@LaunchedEffect
                            }

                            val warningThreshold = SLEEP_WARNING_LEAD_MILLIS
                            if (remaining > warningThreshold) {
                                delay(remaining - warningThreshold)
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(
                                        context,
                                        resources.getString(R.string.sleep_timer_warning),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                                delay(warningThreshold)
                            } else {
                                delay(remaining)
                            }
                            finish()
                        }
                    }

                    val folderPickerLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.OpenDocumentTree()
                    ) { uri: Uri? ->
                        uri?.let { treeUri ->
                            try {
                                context.contentResolver.takePersistableUriPermission(
                                    treeUri,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                                )
                                viewModel.addFolder(treeUri.toString())
                            } catch (e: Exception) {
                                Log.e("KidsVideoPlayer", "Failed to add folder", e)
                            }
                        }
                    }

                    val permissionLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()
                    ) { isGranted ->
                        hasPermission = isGranted
                        viewModel.setPermissionGranted(isGranted)
                        try {
                            folderPickerLauncher.launch(null)
                        } catch (e: Exception) {
                            Log.e("KidsVideoPlayer", "Failed to launch folder picker", e)
                            Toast.makeText(context, R.string.file_picker_not_found, Toast.LENGTH_LONG)
                                .show()
                        }
                    }

                    LaunchedEffect(hasPermission) {
                        viewModel.setPermissionGranted(hasPermission)
                    }

                    splashScreen.setKeepOnScreenCondition { false }

                    MainScreen(
                        state = state,
                        hasPermission = hasPermission,
                        onPermissionLaunch = {
                            val permission =
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    Manifest.permission.READ_MEDIA_VIDEO
                                } else {
                                    Manifest.permission.READ_EXTERNAL_STORAGE
                                }
                            permissionLauncher.launch(permission)
                        },
                        onFolderPickerLaunch = {
                            try {
                                folderPickerLauncher.launch(null)
                            } catch (e: Exception) {
                                Log.e("KidsVideoPlayer", "Failed to launch folder picker", e)
                                Toast.makeText(
                                    context,
                                    R.string.file_picker_not_found,
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        onShowSettings = {
                            startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
                        },
                        onCategorySelected = { viewModel.selectCategory(it) },
                        onShowLock = { viewModel.setShowLock(it) },
                        onRefresh = { viewModel.rescan() },
                        onClearLoading = { viewModel.clearLoading() },
                        onSplashFinished = { viewModel.onSplashFinished() },
                        onFavoriteToggle = { viewModel.toggleFavorite(it) }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSettings()
        viewModel.refreshProgress()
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
