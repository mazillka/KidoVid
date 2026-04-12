package com.kidoplay.videoplayer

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

    @Composable
    fun ParentalLockDialog(onDismiss: () -> Unit, onUnlocked: () -> Unit) {
        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        var num1 by remember { mutableStateOf((3..8).random()) }
        var num2 by remember { mutableStateOf((4..9).random()) }
        var result by remember { mutableStateOf(num1 + num2) }
        var input by remember { mutableStateOf("") }

        fun refreshProblem() {
            num1 = (3..8).random()
            num2 = (4..9).random()
            result = num1 + num2
            input = ""
        }

        val buttonSize = if (isLandscape) 48.dp else 68.dp
        val fontSize = if (isLandscape) 18.sp else 24.sp

        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .width(if (isLandscape) 500.dp else 320.dp)
                    .padding(16.dp)
                    .wrapContentHeight()
            ) {
                Column(
                    modifier = Modifier
                        .padding(if (isLandscape) 12.dp else 20.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        stringResource(R.string.parental_gate_title),
                        fontSize = if (isLandscape) 20.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.parental_gate_subtitle),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        fontSize = 14.sp
                    )

                    if (isLandscape) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    stringResource(R.string.math_problem, num1, num2),
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .width(80.dp)
                                        .height(40.dp)
                                        .background(
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                                            RoundedCornerShape(8.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (input.isNotEmpty()) {
                                        Text(
                                            input,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.padding(start = 16.dp)) {
                                NumberPadView(
                                    onNumberClick = { if (input.length < 3) input += it },
                                    onClearClick = { input = "" },
                                    onOkClick = {
                                        if (input == result.toString()) onUnlocked()
                                        else refreshProblem()
                                    },
                                    buttonSize = buttonSize,
                                    fontSize = fontSize
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.height(24.dp))
                        Text(
                            stringResource(R.string.math_problem, num1, num2),
                            fontSize = 44.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .width(120.dp)
                                .height(56.dp)
                                .background(
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                                    RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (input.isNotEmpty()) {
                                Text(
                                    input,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.height(24.dp))

                        NumberPadView(
                            onNumberClick = { if (input.length < 3) input += it },
                            onClearClick = { input = "" },
                            onOkClick = {
                                if (input == result.toString()) onUnlocked()
                                else refreshProblem()
                            },
                            buttonSize = buttonSize,
                            fontSize = fontSize
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun NumberPadView(
        onNumberClick: (String) -> Unit,
        onClearClick: () -> Unit,
        onOkClick: () -> Unit,
        buttonSize: Dp,
        fontSize: TextUnit
    ) {
        val labelOk = stringResource(R.string.button_ok)
        val labelClear = stringResource(R.string.button_cancel_short)
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf(labelClear, "0", labelOk)
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { item ->
                        Button(
                            onClick = {
                                when (item) {
                                    labelClear -> onClearClick()
                                    labelOk -> onOkClick()
                                    else -> onNumberClick(item)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when (item) {
                                    labelOk -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    labelClear -> MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                                }
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(buttonSize),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = item,
                                fontSize = if (item == labelOk) (fontSize.value * 0.7f).sp else fontSize,
                                fontWeight = FontWeight.Bold,
                                color = when (item) {
                                    labelOk -> MaterialTheme.colorScheme.primary
                                    labelClear -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun SettingsScreen(
        onBack: () -> Unit,
        folders: Set<String>,
        onFoldersChanged: (Set<String>) -> Unit,
        onAddFolderClick: () -> Unit,
        gridColumnsPortrait: Int,
        onGridColumnsPortraitChanged: (Int) -> Unit,
        gridColumnsLandscape: Int,
        onGridColumnsLandscapeChanged: (Int) -> Unit,
        themeMode: SettingsManager.ThemeMode,
        onThemeModeChanged: (SettingsManager.ThemeMode) -> Unit,
        isPremium: Boolean,
        onPremiumChanged: (Boolean) -> Unit,
        sleepTimer: Int,
        onSleepTimerChanged: (Int) -> Unit,
        randomPreviews: Boolean,
        onRandomPreviewsChanged: (Boolean) -> Unit
    ) {
        val context = LocalContext.current
        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(
                    WindowInsets.systemBars
                        .asPaddingValues()
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.content_desc_back),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.settings_title),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                if (!isPremium) {
                    Text(
                        stringResource(R.string.section_premium_features),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    ) {
                        listOf(
                            R.string.premium_feature_unlimited_videos,
                            R.string.premium_feature_unlimited_favorites,
                            R.string.premium_feature_sleep_timer,
                            R.string.premium_feature_themes
                        ).forEach { featureId ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Done,
                                    contentDescription = null,
                                    tint = Color(0xFF4CAF50), // Green
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    stringResource(featureId),
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                        .then(
                            if (!isPremium) Modifier.clickable { onPremiumChanged(true) }
                            else Modifier
                        ),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isPremium) Color(0xFFE0E0E0) else Color(0xFFFFD700), // Grey if premium, Gold if not
                    shadowElevation = if (isPremium) 0.dp else 4.dp
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                tint = if (isPremium) Color(0xFF9E9E9E) else Color(0xFF8B4513),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                if (isPremium) stringResource(R.string.button_premium_unlocked) 
                                else stringResource(R.string.button_unlock_premium),
                                color = if (isPremium) Color(0xFF9E9E9E) else Color(0xFF8B4513),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.width(12.dp))
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                tint = if (isPremium) Color(0xFF9E9E9E) else Color(0xFF8B4513),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                Text(
                    stringResource(R.string.section_video_folders),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(12.dp))
                FolderListSimple(folders, context, onAddFolderClick) {
                    onFoldersChanged(it)
                }

                Spacer(Modifier.height(32.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                Spacer(Modifier.height(24.dp))

                Text(
                    stringResource(R.string.section_appearance),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(16.dp))

                ThemeSelectionRow(
                    themeMode,
                    onThemeModeChanged,
                    isPremium,
                    onPremiumChanged
                )
                Spacer(Modifier.height(24.dp))

                SettingsGridOption(
                    stringResource(R.string.label_columns_portrait),
                    gridColumnsPortrait,
                    onGridColumnsPortraitChanged
                )
                Spacer(Modifier.height(16.dp))
                SettingsGridOption(
                    stringResource(R.string.label_columns_landscape),
                    gridColumnsLandscape,
                    onGridColumnsLandscapeChanged
                )

                Spacer(Modifier.height(24.dp))
                RandomPreviewsOption(randomPreviews, onRandomPreviewsChanged)

                Spacer(Modifier.height(32.dp))
                PremiumFeaturesSection(
                    isPremium,
                    onPremiumChanged,
                    sleepTimer,
                    onSleepTimerChanged
                )

                Spacer(Modifier.height(32.dp))
            }
        }
    }

    @Composable
    fun RandomPreviewsOption(
        enabled: Boolean,
        onEnabledChanged: (Boolean) -> Unit
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onEnabledChanged(!enabled) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.label_random_previews),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    stringResource(R.string.subtitle_random_previews),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    fontSize = 14.sp
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onEnabledChanged
            )
        }
    }

    @Composable
    fun PremiumFeaturesSection(
        isPremium: Boolean,
        onPremiumChanged: (Boolean) -> Unit,
        sleepTimer: Int,
        onSleepTimerChanged: (Int) -> Unit
    ) {
        val context = LocalContext.current
        Column {
            Text(
                stringResource(R.string.section_premium_features),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(16.dp))

            // Sleep Timer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(!isPremium) {
                        Toast.makeText(context, R.string.premium_feature_toast, Toast.LENGTH_SHORT).show()
                        onPremiumChanged(true)
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.label_sleep_timer),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        stringResource(R.string.subtitle_sleep_timer),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        fontSize = 14.sp
                    )
                }

                if (isPremium) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (sleepTimer > 0) onSleepTimerChanged(sleepTimer - 15) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.Remove,
                                contentDescription = stringResource(R.string.content_desc_decrease),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (sleepTimer == 0) stringResource(R.string.sleep_timer_off) else stringResource(R.string.sleep_timer_minutes, sleepTimer),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            modifier = Modifier.width(50.dp),
                            textAlign = TextAlign.Center
                        )
                        IconButton(
                            onClick = { if (sleepTimer < 120) onSleepTimerChanged(sleepTimer + 15) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = stringResource(R.string.content_desc_increase),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = stringResource(R.string.content_desc_locked),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                    )
                }
            }
        }
    }

    @Composable
    fun ThemeSelectionRow(
        currentMode: SettingsManager.ThemeMode,
        onModeChanged: (SettingsManager.ThemeMode) -> Unit,
        isPremium: Boolean,
        onPremiumChanged: (Boolean) -> Unit
    ) {
        val context = LocalContext.current
        Column {
            Text(
                stringResource(R.string.label_theme),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                fontSize = 14.sp
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsManager.ThemeMode.entries.forEach { mode ->
                    val isLocked = !isPremium && mode != SettingsManager.ThemeMode.COLOR
                    val isSelected = if (isPremium) currentMode == mode else mode == SettingsManager.ThemeMode.COLOR
                    
                    val themeLabel = when(mode) {
                        SettingsManager.ThemeMode.DARK -> stringResource(R.string.theme_dark)
                        SettingsManager.ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                        SettingsManager.ThemeMode.OLED -> stringResource(R.string.theme_oled)
                        SettingsManager.ThemeMode.COLOR -> stringResource(R.string.theme_color)
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                if (isLocked) {
                                    Toast.makeText(context, R.string.premium_theme_toast, Toast.LENGTH_SHORT).show()
                                    // onPremiumChanged(true) // DO NOT auto-grant premium when clicking theme
                                } else {
                                    onModeChanged(mode)
                                }
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(
                            alpha = 0.05f
                        ),
                        border = if (isSelected) null else BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = themeLabel,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                if (isLocked) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun FolderListSimple(
        folders: Set<String>,
        context: Context,
        onAddFolderClick: () -> Unit,
        onUpdate: (Set<String>) -> Unit
    ) {
        val unknownFolderLabel = stringResource(R.string.unknown_folder)
        Column(modifier = Modifier.fillMaxWidth()) {
            folders.forEach { folderUri ->
                val folderName = remember(folderUri) {
                    if (folderUri.startsWith("content://")) {
                        DocumentFile.fromTreeUri(context, Uri.parse(folderUri))?.name
                            ?: unknownFolderLabel
                    } else {
                        File(folderUri).name
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        folderName,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 16.sp
                    )
                    IconButton(onClick = {
                        SettingsManager.removeRootFolder(context, folderUri)
                        onUpdate(SettingsManager.getRootFolders(context))
                    }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.content_desc_remove),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .clickable { onAddFolderClick() },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primary
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.button_add_folder),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }

    @Composable
    fun SettingsGridOption(label: String, value: Int, onValueChange: (Int) -> Unit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val isPortrait = label == stringResource(R.string.label_columns_portrait)
                Text(
                    stringResource(R.string.label_columns),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    if (isPortrait) stringResource(R.string.subtitle_portrait) else stringResource(R.string.subtitle_landscape),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    fontSize = 14.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { if (value > 0) onValueChange(value - 1) },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.Remove,
                        contentDescription = stringResource(R.string.content_desc_decrease),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = if (value == 0) stringResource(R.string.label_auto) else value.toString(),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    modifier = Modifier.width(44.dp),
                    textAlign = TextAlign.Center
                )
                IconButton(
                    onClick = { if (value < 10) onValueChange(value + 1) },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = stringResource(R.string.content_desc_increase),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
