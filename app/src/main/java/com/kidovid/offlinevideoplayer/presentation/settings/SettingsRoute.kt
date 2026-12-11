package com.kidovid.offlinevideoplayer.presentation.settings

import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kidovid.offlinevideoplayer.R
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun SettingsRoute(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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
                Log.e("SettingsActivity", "Failed to add folder", e)
            }
        }
    }

    var pendingCategory by remember { mutableStateOf<String?>(null) }
    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val category = pendingCategory
        pendingCategory = null
        if (uri != null && category != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                viewModel.setCategoryImage(category, uri.toString())
            } catch (e: Exception) {
                Log.e("SettingsActivity", "Failed to set category image", e)
            }
        }
    }

    SettingsScreen(
        state = state,
        onBack = onBack,
        onAddFolderClick = {
            try {
                folderPickerLauncher.launch(null)
            } catch (e: Exception) {
                Log.e("SettingsActivity", "Failed to launch folder picker", e)
                Toast.makeText(context, R.string.file_picker_not_found, Toast.LENGTH_LONG).show()
            }
        },
        onRemoveFolder = { viewModel.removeFolder(it) },
        onGridColumnsPortraitChanged = { viewModel.setGridColumnsPortrait(it) },
        onGridColumnsLandscapeChanged = { viewModel.setGridColumnsLandscape(it) },
        onThemeModeChanged = { viewModel.setThemeMode(it) },
        onSleepTimerChanged = { viewModel.setSleepTimer(it) },
        onRandomPreviewsChanged = { viewModel.setRandomPreviews(it) },
        onShowPlayerArrowsChanged = { viewModel.setShowPlayerArrows(it) },
        onStickyTopBarChanged = { viewModel.setStickyTopBar(it) },
        onShowFavoritesChanged = { viewModel.setShowFavorites(it) },
        onShowCastChanged = { viewModel.setShowCast(it) },
        onShowLockSettingChanged = { viewModel.setShowLockSetting(it) },
        onAutoplayNextChanged = { viewModel.setAutoplayNext(it) },
        onParentPinChanged = { viewModel.setParentPin(it) },
        onDailyTimeLimitChanged = { viewModel.setDailyTimeLimit(it) },
        onToggleFolderHidden = { viewModel.toggleFolderHidden(it) },
        onToggleVideoHidden = { viewModel.toggleVideoHidden(it) },
        onClearUsageStats = { viewModel.clearUsageStats() },
        onClearCache = { 
            viewModel.cleanupCache()
            Toast.makeText(context, R.string.cache_cleared, Toast.LENGTH_SHORT).show()
        },
        onRegenerateThumbnails = {
            viewModel.regenerateThumbnails()
            Toast.makeText(context, R.string.regenerating_thumbnails_started, Toast.LENGTH_SHORT).show()
        },
        onPickCategoryImage = {
            pendingCategory = it
            imagePickerLauncher.launch(arrayOf("image/*"))
        },
        onClearCategoryImage = { viewModel.setCategoryImage(it, null) }
    )
}
