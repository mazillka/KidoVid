package com.kidovid.offlinevideoplayer.presentation.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.domain.model.VideoItem

private const val LOG_TAG = "KidsVideoPlayer"

private val videoPermission: String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_VIDEO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

/** The home screen: asks for video access and a folder, then shows the library. */
@Composable
fun HomeRoute(
    viewModel: MainViewModel,
    onShowSettings: () -> Unit,
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, videoPermission) == PackageManager.PERMISSION_GRANTED)
    }

    // Progress is saved by the player, so refresh it whenever the home screen comes back into view.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshProgress() }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let { treeUri ->
            try {
                context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                viewModel.addFolder(treeUri.toString())
            } catch (e: Exception) {
                Log.e(LOG_TAG, "Failed to add folder", e)
            }
        }
    }

    val launchFolderPicker = {
        try {
            folderPickerLauncher.launch(null)
        } catch (e: Exception) {
            Log.e(LOG_TAG, "Failed to launch folder picker", e)
            Toast.makeText(context, R.string.file_picker_not_found, Toast.LENGTH_LONG).show()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPermission = isGranted
        viewModel.setPermissionGranted(isGranted)
        launchFolderPicker()
    }

    LaunchedEffect(hasPermission) {
        viewModel.setPermissionGranted(hasPermission)
    }

    MainScreen(
        state = state,
        hasPermission = hasPermission,
        onPermissionLaunch = { permissionLauncher.launch(videoPermission) },
        onFolderPickerLaunch = { launchFolderPicker() },
        onShowSettings = onShowSettings,
        onCategorySelected = { viewModel.selectCategory(it) },
        onShowLock = { viewModel.setShowLock(it) },
        onRefresh = { viewModel.rescan() },
        onClearLoading = { viewModel.clearLoading() },
        onSplashFinished = { viewModel.onSplashFinished() },
        onPlayVideo = onPlayVideo,
        onFavoriteToggle = { viewModel.toggleFavorite(it) }
    )
}
