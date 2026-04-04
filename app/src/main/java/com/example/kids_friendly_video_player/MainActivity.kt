package com.example.kids_friendly_video_player

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.kids_friendly_video_player.ui.theme.*
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Initialize Global ImageLoader with persistent Disk Cache
        val imageLoader = ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15) // Slightly less memory to avoid pressure
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "video_previews"))
                    .maxSizeBytes(512 * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
        Coil.setImageLoader(imageLoader)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        setContent {
            KidsfriendlyvideoplayerTheme {
                val context = LocalContext.current
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = DarkBackground
                ) {
                    val categories = remember { mutableStateListOf<VideoCategory>() }
                    var selectedCategory by remember { mutableStateOf<VideoCategory?>(null) }
                    var isLoading by remember { mutableStateOf(true) }
                    var hasPermission by remember { mutableStateOf(false) }
                    var shuffleTrigger by remember { mutableStateOf(0) }
                    var showSettings by remember { mutableStateOf(false) }
                    var showLock by remember { mutableStateOf(false) }
                    var refreshTrigger by remember { mutableStateOf(0) }
                    
                    var gridColumnsPortrait by remember { mutableIntStateOf(SettingsManager.getGridColumnsPortrait(context)) }
                    var gridColumnsLandscape by remember { mutableIntStateOf(SettingsManager.getGridColumnsLandscape(context)) }
                    
                    val configuration = LocalConfiguration.current
                    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                    val currentGridColumns = if (isLandscape) gridColumnsLandscape else gridColumnsPortrait
                    
                    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Manifest.permission.READ_MEDIA_VIDEO
                    } else {
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    }

                    val launcher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()
                    ) { isGranted ->
                        if (isGranted) {
                            hasPermission = true
                        } else {
                            hasPermission = false
                            isLoading = false
                            Toast.makeText(context, "Permission required to show videos", Toast.LENGTH_LONG).show()
                        }
                    }

                    LaunchedEffect(Unit) {
                        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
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

                    // Keep splash screen visible until loading is done
                    splashScreen.setKeepOnScreenCondition { isLoading }

                    if (!isLoading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            // Optimize displayVideos calculation
                            val displayVideos = remember(selectedCategory, categories.size, shuffleTrigger) {
                                if (selectedCategory == null) {
                                    val allVideos = categories.flatMap { it.videos }
                                    allVideos.shuffled()
                                } else {
                                    selectedCategory?.videos ?: emptyList()
                                }
                            }

                            val gridState = rememberLazyGridState()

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
                                    columns = if (currentGridColumns == 0) GridCells.Adaptive(minSize = 240.dp) else GridCells.Fixed(currentGridColumns),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { clip = true },
                                    contentPadding = PaddingValues(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(24.dp)
                                ) {
                                    if (categories.isEmpty()) {
                                        item(span = { GridItemSpan(maxLineSpan) }, key = "empty_state") {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().padding(top = 100.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    "No folders added. Go to settings to add video folders.",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = Color.White,
                                                    modifier = Modifier.clickable { showLock = true },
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
                                        VideoCard(video, { displayVideos }, modifier = Modifier.fillMaxWidth())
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
            color = DarkCardBackground,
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
                    fontSize = if (isLandscape) 18.sp else 22.sp, 
                    fontWeight = FontWeight.Bold, 
                    color = Color.White
                )
                
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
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
                                color = KidsBlue
                            )
                            if (input.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Answer: $input", 
                                    color = Color.White, 
                                    fontSize = 18.sp, 
                                    fontWeight = FontWeight.Bold
                                )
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
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Solve to enter settings",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "$num1 × $num2 = ?", 
                        fontSize = 40.sp, 
                        fontWeight = FontWeight.ExtraBold, 
                        color = KidsBlue
                    )
                    Spacer(Modifier.height(20.dp))
                    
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
                    
                    if (input.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Answer: $input", 
                            color = Color.White, 
                            fontSize = 20.sp, 
                            fontWeight = FontWeight.Bold
                        )
                    }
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
    buttonSize: androidx.compose.ui.unit.Dp,
    fontSize: androidx.compose.ui.unit.TextUnit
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
                                "OK" -> KidsGreen.copy(alpha = 0.2f)
                                "C" -> KidsRed.copy(alpha = 0.2f)
                                else -> Color.White.copy(alpha = 0.05f)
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
                                "OK" -> KidsGreen
                                "C" -> KidsRed
                                else -> Color.White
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
    onGridColumnsLandscapeChanged: (Int) -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    var folders by remember { mutableStateOf(SettingsManager.getRootFolders(context)) }
    
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        uri?.let { treeUri ->
            context.contentResolver.takePersistableUriPermission(treeUri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            SettingsManager.addRootFolder(context, treeUri.toString())
            folders = SettingsManager.getRootFolders(context)
            onFoldersChanged()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = DarkCardBackground,
            modifier = Modifier
                .fillMaxWidth(if (isLandscape) 0.95f else 0.9f)
                .fillMaxHeight(if (isLandscape) 0.85f else 0.9f)
        ) {
            Column(modifier = Modifier.padding(if (isLandscape) 20.dp else 24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Settings", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    if (isLandscape) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = KidsBlue),
                            contentPadding = PaddingValues(horizontal = 24.dp)
                        ) {
                            Text("Close")
                        }
                    }
                }
                Spacer(Modifier.height(if (isLandscape) 12.dp else 24.dp))
                
                if (isLandscape) {
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        // Left side: Folders
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Video Folders", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = KidsBlue)
                            Spacer(Modifier.height(8.dp))
                            FolderList(folders, context, launcher, { folders = it; onFoldersChanged() })
                        }
                        
                        // Right side: Appearance
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Appearance", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = KidsBlue)
                            Spacer(Modifier.height(16.dp))
                            SettingsGridOption("Columns (Portrait)", gridColumnsPortrait, onGridColumnsPortraitChanged)
                            Spacer(Modifier.height(12.dp))
                            SettingsGridOption("Columns (Landscape)", gridColumnsLandscape, onGridColumnsLandscapeChanged)
                        }
                    }
                } else {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Video Folders", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = KidsBlue)
                        Spacer(Modifier.height(12.dp))
                        
                        Box(modifier = Modifier.weight(0.6f)) {
                            FolderList(folders, context, launcher, { folders = it; onFoldersChanged() })
                        }
                        
                        Divider(modifier = Modifier.padding(vertical = 16.dp), color = Color.White.copy(alpha = 0.1f))
                        
                        Text("Appearance", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = KidsBlue)
                        Spacer(Modifier.height(16.dp))

                        SettingsGridOption("Columns (Portrait)", gridColumnsPortrait, onGridColumnsPortraitChanged)
                        Spacer(Modifier.height(12.dp))
                        SettingsGridOption("Columns (Landscape)", gridColumnsLandscape, onGridColumnsLandscapeChanged)
                    }
                    
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = KidsBlue)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
fun FolderList(
    folders: Set<String>, 
    context: Context, 
    launcher: androidx.activity.result.ActivityResultLauncher<Uri?>,
    onUpdate: (Set<String>) -> Unit
) {
    androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(folders.toList()) { folderUri ->
            val folderName = remember(folderUri) {
                DocumentFile.fromTreeUri(context, android.net.Uri.parse(folderUri))?.name ?: "Unknown Folder"
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Folder, contentDescription = null, tint = KidsYellow, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text(folderName, modifier = Modifier.weight(1f), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                IconButton(onClick = {
                    SettingsManager.removeRootFolder(context, folderUri)
                    onUpdate(SettingsManager.getRootFolders(context))
                }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = KidsRed, modifier = Modifier.size(20.dp))
                }
            }
        }
        item {
            Button(
                onClick = { launcher.launch(null) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = KidsGreen),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add Folder", fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun SettingsGridOption(label: String, value: Int, onValueChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), color = Color.White)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (value > 0) onValueChange(value - 1) }) {
                Icon(Icons.Default.Remove, contentDescription = null, tint = Color.White)
            }
            Text(if (value == 0) "Auto" else value.toString(), color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.width(40.dp), textAlign = TextAlign.Center)
            IconButton(onClick = { if (value < 10) onValueChange(value + 1) }) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
            }
        }
    }
}
