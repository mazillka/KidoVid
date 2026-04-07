package com.asy.kids_friendly_video_player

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
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.documentfile.provider.DocumentFile
import coil.Coil
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.asy.kids_friendly_video_player.ui.theme.KidsFriendlyVideoPlayerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.onCompletion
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
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        window.decorView.setOnApplyWindowInsetsListener { view, insets ->
            val windowInsetsController = WindowCompat.getInsetsController(window, view)
            windowInsetsController.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            view.onApplyWindowInsets(insets)
        }

        // Initialize Global ImageLoader
        val imageLoader = ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            // Reduced parallelism for low-end devices like SM-T220
            .decoderDispatcher(Dispatchers.IO.limitedParallelism(2))
            .fetcherDispatcher(Dispatchers.IO.limitedParallelism(3))
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.10) // Lower memory footprint
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "video_previews"))
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            .build()
        Coil.setImageLoader(imageLoader)

        setContent {
            var themeMode by remember { mutableStateOf(SettingsManager.getThemeMode(this)) }

            KidsFriendlyVideoPlayerTheme(themeMode = themeMode) {
                val context = LocalContext.current
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val categories = remember { mutableStateListOf<VideoCategory>() }
                    var selectedCategory by remember { mutableStateOf<VideoCategory?>(null) }
                    var isLoading by remember { mutableStateOf(true) }
                    var hasPermission by remember { mutableStateOf(false) }
                    var shuffleTrigger by remember { mutableStateOf(0) }
                    var showSettings by remember { mutableStateOf(false) }
                    var showLock by remember { mutableStateOf(false) }
                    var refreshTrigger by remember { mutableIntStateOf(0) }

                    var gridColumnsPortrait by remember {
                        mutableIntStateOf(
                            SettingsManager.getGridColumnsPortrait(
                                context
                            )
                        )
                    }
                    var gridColumnsLandscape by remember {
                        mutableIntStateOf(
                            SettingsManager.getGridColumnsLandscape(
                                context
                            )
                        )
                    }

                    val configuration = LocalConfiguration.current
                    val isLandscape =
                        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                    val currentGridColumns =
                        if (isLandscape) gridColumnsLandscape else gridColumnsPortrait

                    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Manifest.permission.READ_MEDIA_VIDEO
                    } else {
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    }

                    val launcher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()
                    ) { isGranted ->
                        hasPermission = isGranted
                        if (!isGranted) {
                            isLoading = false
                        }
                    }

                    LaunchedEffect(Unit) {
                        if (ContextCompat.checkSelfPermission(
                                context,
                                permission
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            hasPermission = true
                        } else {
                            launcher.launch(permission)
                        }
                    }

                    LaunchedEffect(hasPermission, refreshTrigger) {
                        if (hasPermission) {
                            isLoading = true
                            categories.clear()
                            selectedCategory = null
                            VideoScanner.scanCategories(context)
                                .onCompletion {
                                    isLoading = false
                                }
                                .collect { category ->
                                    categories.add(category)
                                }
                        }
                    }

                    splashScreen.setKeepOnScreenCondition { isLoading }

                    if (!isLoading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val displayVideos by produceState(
                                emptyList<VideoItem>(),
                                selectedCategory,
                                shuffleTrigger,
                                categories.size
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
                                    if (categories.isEmpty()) {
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
                                                    "No folders added. Go to settings to add video folders.",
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
                                                .fillMaxWidth()
                                        )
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

                            if (showSettings) {
                                FolderSettingsDialog(
                                    onDismiss = { showSettings = false },
                                    onFoldersChanged = { refreshTrigger++ },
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
                                    }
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
fun ParentalLockDialog(onDismiss: () -> Unit, onUnlocked: () -> Unit) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    
    val num1 = remember { (3..8).random() }
    val num2 = remember { (4..9).random() }
    val result = num1 * num2
    var input by remember { mutableStateOf("") }
    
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
                    "Parental Gate", 
                    fontSize = if (isLandscape) 20.sp else 24.sp, 
                    fontWeight = FontWeight.Bold, 
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Solve to enter settings",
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
                                "$num1 × $num2 = ?", 
                                fontSize = 32.sp, 
                                fontWeight = FontWeight.ExtraBold, 
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .width(80.dp)
                                    .height(40.dp)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f), RoundedCornerShape(8.dp)),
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
                                    else input = ""
                                },
                                buttonSize = buttonSize,
                                fontSize = fontSize
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(24.dp))
                    Text(
                        "$num1 × $num2 = ?", 
                        fontSize = 44.sp, 
                        fontWeight = FontWeight.ExtraBold, 
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(56.dp)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f), RoundedCornerShape(12.dp)),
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
                            else input = ""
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
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("C", "0", "OK")
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item ->
                    Button(
                        onClick = { 
                            when (item) {
                                "C" -> onClearClick()
                                "OK" -> onOkClick()
                                else -> onNumberClick(item)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when(item) {
                                "OK" -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                "C" -> MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                            }
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(buttonSize),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(
                            text = item, 
                            fontSize = if (item == "OK") (fontSize.value * 0.7f).sp else fontSize, 
                            fontWeight = FontWeight.Bold,
                            color = when(item) {
                                "OK" -> MaterialTheme.colorScheme.primary
                                "C" -> MaterialTheme.colorScheme.error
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
fun FolderSettingsDialog(
    onDismiss: () -> Unit,
    onFoldersChanged: () -> Unit,
    gridColumnsPortrait: Int,
    onGridColumnsPortraitChanged: (Int) -> Unit,
    gridColumnsLandscape: Int,
    onGridColumnsLandscapeChanged: (Int) -> Unit,
    themeMode: SettingsManager.ThemeMode,
    onThemeModeChanged: (SettingsManager.ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    var folders by remember { mutableStateOf(SettingsManager.getRootFolders(context)) }
    
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        uri?.let { treeUri ->
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri, 
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                SettingsManager.addRootFolder(context, treeUri.toString())
                folders = SettingsManager.getRootFolders(context)
                onFoldersChanged()
            } catch (e: Exception) {
                Log.e("KidsVideoPlayer", "Failed to add folder", e)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(if (isLandscape) 0.85f else 0.9f)
                .fillMaxHeight(if (isLandscape) 0.85f else 0.85f)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(if (isLandscape) 20.dp else 24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Settings", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Surface(
                        modifier = Modifier.clickable { onDismiss() },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                    ) {
                        Text(
                            "Done", 
                            color = MaterialTheme.colorScheme.onSurface, 
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                        )
                    }
                }
                
                Spacer(Modifier.height(if (isLandscape) 16.dp else 24.dp))
                
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(), 
                        horizontalArrangement = Arrangement.spacedBy(32.dp)
                    ) {
                        Column(modifier = Modifier.weight(1.2f)) {
                            Text("Video Folders", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(12.dp))
                            FolderListSimple(folders, context, launcher) {
                                folders = it
                                onFoldersChanged()
                            }
                        }
                        
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Appearance", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(16.dp))
                            ThemeSelectionRow(themeMode, onThemeModeChanged)
                            Spacer(Modifier.height(24.dp))
                            SettingsGridOption("Columns (Portrait)", gridColumnsPortrait, onGridColumnsPortraitChanged)
                            Spacer(Modifier.height(16.dp))
                            SettingsGridOption("Columns (Landscape)", gridColumnsLandscape, onGridColumnsLandscapeChanged)
                        }
                    }
                } else {
                    Column {
                        Text("Video Folders", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(12.dp))
                        FolderListSimple(folders, context, launcher) {
                            folders = it
                            onFoldersChanged()
                        }
                        
                        Spacer(Modifier.height(32.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                        Spacer(Modifier.height(24.dp))
                        
                        Text("Appearance", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(16.dp))

                        ThemeSelectionRow(themeMode, onThemeModeChanged)
                        Spacer(Modifier.height(24.dp))

                        SettingsGridOption("Columns (Portrait)", gridColumnsPortrait, onGridColumnsPortraitChanged)
                        Spacer(Modifier.height(16.dp))
                        SettingsGridOption("Columns (Landscape)", gridColumnsLandscape, onGridColumnsLandscapeChanged)
                        
                        Spacer(Modifier.height(32.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onDismiss() },
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Done", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ThemeSelectionRow(
    currentMode: SettingsManager.ThemeMode,
    onModeChanged: (SettingsManager.ThemeMode) -> Unit
) {
    Column {
        Text("Theme", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsManager.ThemeMode.values().forEach { mode ->
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onModeChanged(mode) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (currentMode == mode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                    border = if (currentMode == mode) null else BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.name,
                            color = if (currentMode == mode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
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
    launcher: ActivityResultLauncher<Uri?>,
    onUpdate: (Set<String>) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        folders.forEach { folderUri ->
            val folderName = remember(folderUri) {
                if (folderUri.startsWith("content://")) {
                    DocumentFile.fromTreeUri(context, Uri.parse(folderUri))?.name ?: "Unknown Folder"
                } else {
                    File(folderUri).name
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(24.dp))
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
                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(22.dp))
                }
            }
        }
        
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .clickable { launcher.launch(null) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primary
        ) {
            Row(
                modifier = Modifier.padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(8.dp))
                Text("Add Folder", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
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
            val parts = label.split(" (")
            if (parts.size == 2) {
                Text(parts[0], color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text("(${parts[1]}", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), fontSize = 14.sp)
            } else {
                Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { if (value > 0) onValueChange(value - 1) },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease", tint = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                text = if (value == 0) "Auto" else value.toString(),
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
                Icon(Icons.Default.Add, contentDescription = "Increase", tint = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
