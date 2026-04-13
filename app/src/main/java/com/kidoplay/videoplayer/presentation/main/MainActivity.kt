package com.kidoplay.videoplayer.presentation.main
import com.kidoplay.videoplayer.R
import com.kidoplay.videoplayer.data.local.*
import com.kidoplay.videoplayer.data.manager.*
import com.kidoplay.videoplayer.data.scanner.*
import com.kidoplay.videoplayer.domain.model.*
import com.kidoplay.videoplayer.presentation.main.*
import com.kidoplay.videoplayer.presentation.player.*
import com.kidoplay.videoplayer.presentation.settings.*
import com.kidoplay.videoplayer.presentation.components.*

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.documentfile.provider.DocumentFile
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.res.stringResource
import com.kidoplay.videoplayer.ui.theme.KidsFriendlyVideoPlayerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        window.decorView.setOnApplyWindowInsetsListener { view, insets ->
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            view.onApplyWindowInsets(insets)
        }

        setContent {
            val context = LocalContext.current
            var themeMode by remember { mutableStateOf(SettingsManager.getThemeMode(context)) }
            var folders by remember { mutableStateOf(SettingsManager.getRootFolders(context)) }
            var refreshTrigger by remember { mutableIntStateOf(0) }
            var isLoading by remember { mutableStateOf(true) }
            val categories = remember { mutableStateListOf<VideoCategory>() }
            var selectedCategory by remember { mutableStateOf<VideoCategory?>(null) }
            var shuffleTrigger by remember { mutableStateOf(0) }
            var showSettings by remember { mutableStateOf(false) }
            var showLock by remember { mutableStateOf(false) }
            var isPremium by remember { mutableStateOf(SettingsManager.isPremium(context)) }
            var randomPreviews by remember { mutableStateOf(SettingsManager.isRandomPreviewsEnabled(context)) }
            var scanProcessed by remember { mutableIntStateOf(0) }
            var scanTotal by remember { mutableIntStateOf(0) }
            var scanStatusText by remember { mutableStateOf("") }

            var sleepTimer by remember { mutableIntStateOf(SettingsManager.getSleepTimer(context)) }
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()

            LaunchedEffect(sleepTimer) {
                if (sleepTimer > 0) {
                    val totalMillis = sleepTimer * 60 * 1000L
                    val warningThreshold = 60 * 1000L // 1 minute warning

                    if (totalMillis > warningThreshold) {
                        delay(totalMillis - warningThreshold)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.sleep_timer_warning),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        delay(warningThreshold)
                    } else {
                        delay(totalMillis)
                    }
                    (context as? ComponentActivity)?.finish()
                }
            }

            val folderPickerLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocumentTree()
            ) { uri: Uri? ->
                Log.d("KidsVideoPlayer", "Folder picker result: $uri")
                uri?.let { treeUri ->
                    try {
                        context.contentResolver.takePersistableUriPermission(
                            treeUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                        SettingsManager.addRootFolder(context, treeUri.toString())
                        folders = SettingsManager.getRootFolders(context)
                        refreshTrigger++
                    } catch (e: Exception) {
                        Log.e("KidsVideoPlayer", "Failed to add folder", e)
                    }
                }
            }

            val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_VIDEO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }

            var hasPermission by remember {
                mutableStateOf(
                    ContextCompat.checkSelfPermission(
                        context,
                        permission
                    ) == PackageManager.PERMISSION_GRANTED
                )
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { isGranted ->
                hasPermission = isGranted
                // Always try to launch the folder picker, as SAF works even without broad permission
                try {
                    folderPickerLauncher.launch(null)
                } catch (e: Exception) {
                    Log.e("KidsVideoPlayer", "Failed to launch folder picker", e)
                    Toast.makeText(context, R.string.file_picker_not_found, Toast.LENGTH_LONG).show()
                }
            }

            LaunchedEffect(isPremium) {
                VideoDatabase.Companion.getDatabase(context).videoDao().observeFavoriteVideos()
                    .collect { favorites ->
                            val favoritesToDisplay =
                                if (!isPremium) favorites.take(3) else favorites
                            val favoriteFilePaths = favoritesToDisplay.map { it.filePath }.toSet()
                            val favoriteCategoryName = context.getString(R.string.category_favorite)

                            val favoriteCategory = if (favoritesToDisplay.isNotEmpty()) {
                                VideoCategory(
                                    name = favoriteCategoryName,
                                    videos = favoritesToDisplay.map { entity ->
                                        VideoItem(
                                            filePath = entity.filePath,
                                            title = entity.title,
                                            thumbnail = entity.thumbnail,
                                            lastPosition = entity.lastPosition,
                                            duration = entity.duration,
                                            previewTimestamp = entity.previewTimestamp,
                                            isFavorite = entity.isFavorite
                                        )
                                    }
                                )
                            } else null

                            // Update ALL categories to ensure star state is consistent
                            for (i in categories.indices) {
                                val cat = categories[i]
                                if (cat.name == favoriteCategoryName) continue

                                val updatedVideos = cat.videos.map { video ->
                                    val shouldBeFavorite =
                                        favoriteFilePaths.contains(video.filePath)
                                    if (video.isFavorite != shouldBeFavorite) {
                                        video.copy(isFavorite = shouldBeFavorite)
                                    } else video
                                }
                                if (updatedVideos != cat.videos) {
                                    categories[i] = cat.copy(videos = updatedVideos)
                                }
                            }

                            // Handle Favorites category position
                            val index = categories.indexOfFirst { it.name == favoriteCategoryName }
                            if (favoriteCategory == null) {
                                if (index != -1) {
                                    categories.removeAt(index)
                                    if (selectedCategory?.name == favoriteCategoryName) {
                                        selectedCategory = null
                                    }
                                }
                            } else {
                                if (index != -1) {
                                    categories[index] = favoriteCategory
                                    if (selectedCategory?.name == favoriteCategoryName) {
                                        selectedCategory = favoriteCategory
                                    }
                                } else {
                                    categories.add(0, favoriteCategory)
                                }
                            }
                        }
                }

            LaunchedEffect(hasPermission, refreshTrigger, isPremium) {
                if (folders.isEmpty()) {
                    isLoading = false
                    val favoriteCategoryName = context.getString(R.string.category_favorite)
                    categories.removeAll { it.name != favoriteCategoryName }
                    return@LaunchedEffect
                }

                isLoading = true
                scanProcessed = 0
                scanTotal = 0
                scanStatusText = ""
                
                VideoScanner.scanCategories(context, isPremium)
                    .onCompletion {
                        isLoading = false
                    }
                    .collect { update ->
                        when (update) {
                            is ScanUpdate.Progress -> {
                                scanProcessed = update.processed
                                scanTotal = update.total
                                scanStatusText = if (update.currentFolderName.isNotEmpty()) {
                                    context.getString(R.string.scanning_folder, update.currentFolderName)
                                } else ""
                            }
                            is ScanUpdate.CategoryFound -> {
                                val index = categories.indexOfFirst { it.name == update.category.name }
                                if (index != -1) {
                                    // Update existing category
                                    categories[index] = update.category
                                } else {
                                    // New category found
                                    categories.add(update.category)
                                }
                            }
                        }
                    }
            }

            splashScreen.setKeepOnScreenCondition { isLoading }

            var gridColumnsPortrait by remember {
                mutableIntStateOf(SettingsManager.getGridColumnsPortrait(context))
            }
            var gridColumnsLandscape by remember {
                mutableIntStateOf(SettingsManager.getGridColumnsLandscape(context))
            }

            val configuration = LocalConfiguration.current
            val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val currentGridColumns = if (isLandscape) gridColumnsLandscape else gridColumnsPortrait

            val currentTheme = if (isPremium) themeMode else SettingsManager.ThemeMode.COLOR
            KidsFriendlyVideoPlayerTheme(themeMode = currentTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        containerColor = MaterialTheme.colorScheme.background
                    ) { paddingValues ->
                        if (showSettings) {
                            BackHandler {
                                showSettings = false
                            }
                            SettingsScreen(
                                onBack = { showSettings = false },
                                folders = folders,
                                onFoldersChanged = {
                                    folders = it
                                    refreshTrigger++
                                },
                                onAddFolderClick = {
                                    if (hasPermission) {
                                        try {
                                            folderPickerLauncher.launch(null)
                                        } catch (e: Exception) {
                                            Log.e("KidsVideoPlayer", "Failed to launch folder picker", e)
                                            Toast.makeText(context, R.string.file_picker_not_found, Toast.LENGTH_LONG).show()
                                        }
                                    } else {
                                        permissionLauncher.launch(permission)
                                    }
                                },
                                gridColumnsPortrait = gridColumnsPortrait,
                                onGridColumnsPortraitChanged = {
                                    gridColumnsPortrait = it
                                    SettingsManager.setGridColumnsPortrait(context, it)
                                },
                                gridColumnsLandscape = gridColumnsLandscape,
                                onGridColumnsLandscapeChanged = {
                                    gridColumnsLandscape = it
                                    SettingsManager.setGridColumnsLandscape(context, it)
                                },
                                themeMode = themeMode,
                                onThemeModeChanged = {
                                    themeMode = it
                                    SettingsManager.setThemeMode(context, it)
                                },
                                isPremium = isPremium,
                                onPremiumChanged = {
                                    isPremium = it
                                    SettingsManager.setPremium(context, it)
                                },
                                sleepTimer = sleepTimer,
                                onSleepTimerChanged = {
                                    sleepTimer = it
                                    SettingsManager.setSleepTimer(context, it)
                                },
                                randomPreviews = randomPreviews,
                                onRandomPreviewsChanged = {
                                    randomPreviews = it
                                    SettingsManager.setRandomPreviewsEnabled(context, it)
                                    refreshTrigger++
                                }
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(paddingValues),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                val displayVideos by produceState(
                                    emptyList(),
                                    selectedCategory,
                                    shuffleTrigger,
                                    categories.map { it.videos.size }.sum()
                                ) {
                                    value = withContext(Dispatchers.Default) {
                                        // Copy to a snapshot list to avoid ConcurrentModificationException
                                        // while the scanner is adding items to 'categories'
                                        val snapshot = categories.toList()
                                        if (selectedCategory == null) {
                                            snapshot.flatMap { it.videos }
                                                .distinctBy { it.filePath }
                                                .shuffled()
                                        } else {
                                            selectedCategory?.videos ?: emptyList()
                                        }
                                    }
                                }

                                val gridState = rememberLazyGridState()
                                val getPlaylist: () -> List<VideoItem> =
                                    remember(displayVideos) { { displayVideos } }

                                Column(modifier = Modifier.fillMaxSize()) {
                                    KidsTopBar(
                                        categories = categories,
                                        selectedCategory = selectedCategory,
                                        onCategorySelected = {
                                            selectedCategory = it
                                            if (it == null) shuffleTrigger++
                                        },
                                        onSettingsClicked = { showLock = true }
                                    )

                                    if (folders.isEmpty() && !isLoading) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(32.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = stringResource(R.string.welcome_title),
                                                fontSize = 32.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                color = MaterialTheme.colorScheme.onBackground
                                            )
                                            Spacer(modifier = Modifier.height(16.dp))
                                            Text(
                                                text = stringResource(R.string.welcome_desc),
                                                fontSize = 18.sp,
                                                textAlign = TextAlign.Center,
                                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                                            )
                                            Spacer(modifier = Modifier.height(32.dp))
                                            Button(
                                                onClick = {
                                                    if (hasPermission) {
                                                        try {
                                                            folderPickerLauncher.launch(null)
                                                        } catch (e: Exception) {
                                                            Log.e("KidsVideoPlayer", "Failed to launch folder picker", e)
                                                            Toast.makeText(context, R.string.file_picker_not_found, Toast.LENGTH_LONG).show()
                                                        }
                                                    } else {
                                                        permissionLauncher.launch(permission)
                                                    }
                                                },
                                                modifier = Modifier.height(56.dp),
                                                shape = RoundedCornerShape(28.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary
                                                )
                                            ) {
                                                Text(
                                                    stringResource(R.string.btn_select_folder),
                                                    fontSize = 20.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 16.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        LazyVerticalGrid(
                                            state = gridState,
                                            columns = if (currentGridColumns == 0) GridCells.Adaptive(
                                                minSize = 240.dp
                                            ) else GridCells.Fixed(currentGridColumns),
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(24.dp)
                                        ) {
                                            if (categories.isEmpty() && !isLoading) {
                                                item(
                                                    span = { GridItemSpan(maxLineSpan) },
                                                    key = "empty_state"
                                                ) {
                                                    Box(
                                                        modifier = Modifier.fillMaxWidth()
                                                            .padding(top = 100.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            stringResource(R.string.no_folders_added),
                                                            style = MaterialTheme.typography.bodyLarge,
                                                            color = MaterialTheme.colorScheme.onBackground,
                                                            modifier = Modifier.clickable {
                                                                showLock = true
                                                            },
                                                            textAlign = TextAlign.Center
                                                        )
                                                    }
                                                }
                                            }

                                            items(
                                                items = displayVideos,
                                                key = { it.filePath },
                                                contentType = { "video" }
                                            ) { video ->
                                                VideoCard(
                                                    video = video,
                                                    getPlaylist = getPlaylist,
                                                    modifier = Modifier
                                                        .fillMaxWidth(),
                                                    onFavoriteLimitReached = {
                                                        Toast.makeText(
                                                            context,
                                                            R.string.premium_limit_favorites,
                                                            Toast.LENGTH_LONG
                                                        ).show()
                                                    },
                                                    onFavoriteChanged = { isFav ->
                                                        scope.launch {
                                                            snackbarHostState.currentSnackbarData?.dismiss()
                                                            snackbarHostState.showSnackbar(
                                                                if (isFav) context.getString(R.string.added_to_favorite) else context.getString(
                                                                    R.string.removed_from_favorite
                                                                ),
                                                                duration = SnackbarDuration.Short
                                                            )
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                if (showLock) {
                                    ParentalLockDialog(
                                        onDismiss = { showLock = false },
                                        onUnlocked = {
                                            showLock = false
                                            showSettings = true
                                        }
                                    )
                                }
                            }
                        }
                        
                        if (isLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.8f))
                                    .clickable(enabled = false) {}, // Block interaction
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    val progressValue = if (scanTotal > 0) scanProcessed.toFloat() / scanTotal else 0f
                                    CircularProgressIndicator(
                                        progress = { progressValue },
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(84.dp),
                                        strokeWidth = 8.dp,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    )
                                    
                                    Spacer(Modifier.height(24.dp))
                                    
                                    if (scanTotal > 0) {
                                        Text(
                                            "$scanProcessed / $scanTotal",
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }

                                    if (scanStatusText.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            scanStatusText,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 32.dp)
                                        )
                                    }

                                    // Add a "Cancel" button or just allow some interaction?
                                    // For now, let's add a button to close the overlay if it takes too long
                                    if (scanProcessed > 0) {
                                        Spacer(Modifier.height(32.dp))
                                        Button(onClick = { isLoading = false }) {
                                            Text("Show what's found so far")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

}
