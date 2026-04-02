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
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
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
                    var isLoading by remember { mutableStateOf(false) }
                    var hasPermission by remember { mutableStateOf(false) }
                    var shuffleTrigger by remember { mutableStateOf(0) }
                    var showSettings by remember { mutableStateOf(false) }
                    var showLock by remember { mutableStateOf(false) }
                    var refreshTrigger by remember { mutableStateOf(0) }
                    
                    var gridColumnsPortrait by remember { mutableIntStateOf(SettingsManager.getGridColumnsPortrait(context)) }
                    var gridColumnsLandscape by remember { mutableIntStateOf(SettingsManager.getGridColumnsLandscape(context)) }
                    var horizontalScroll by remember { mutableStateOf(SettingsManager.isHorizontalScroll(context)) }
                    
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
                            categories.clear()
                            selectedCategory = null
                            VideoScanner.scanCategories(context)
                                .onStart { isLoading = true }
                                .onCompletion { isLoading = false }
                                .collect { category ->
                                    categories.add(category)
                                }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        if (isLoading && categories.isEmpty()) {
                            CircularProgressIndicator(color = KidsBlue, modifier = Modifier.align(Alignment.Center))
                        } else {
                            // Optimize displayVideos calculation
                            val displayVideos = remember(selectedCategory, categories.size, shuffleTrigger) {
                                if (selectedCategory == null) {
                                    // Use a simpler approach while loading to avoid heavy computations
                                    val allVideos = categories.flatMap { it.videos }
                                    if (isLoading) allVideos else allVideos.shuffled()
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

                                if (horizontalScroll) {
                                    LazyHorizontalGrid(
                                        state = gridState,
                                        rows = if (currentGridColumns == 0) GridCells.Adaptive(minSize = 240.dp) else GridCells.Fixed(currentGridColumns),
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer { clip = true },
                                        contentPadding = PaddingValues(16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(24.dp)
                                    ) {
                                        if (categories.isEmpty() && !isLoading) {
                                            item(span = { GridItemSpan(maxLineSpan) }, key = "empty_state") {
                                                Box(
                                                    modifier = Modifier.fillMaxHeight().width(300.dp),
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
                                            val itemWidth = if (isLandscape) 320.dp else 260.dp
                                            VideoCard(
                                                video = video, 
                                                getPlaylist = { displayVideos },
                                                modifier = Modifier.width(itemWidth)
                                            )
                                        }

                                        if (isLoading && categories.isNotEmpty()) {
                                            item(span = { GridItemSpan(maxLineSpan) }, key = "loading_more") {
                                                Box(
                                                    modifier = Modifier.fillMaxHeight().padding(16.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    CircularProgressIndicator(color = KidsBlue)
                                                }
                                            }
                                        }
                                    }
                                } else {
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
                                        if (categories.isEmpty() && !isLoading) {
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

                                        if (isLoading && categories.isNotEmpty()) {
                                            item(span = { GridItemSpan(maxLineSpan) }, key = "loading_more") {
                                                Box(
                                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    CircularProgressIndicator(color = KidsBlue)
                                                }
                                            }
                                        }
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
                                horizontalScroll = horizontalScroll,
                                onHorizontalScrollChanged = {
                                    horizontalScroll = it
                                    SettingsManager.setHorizontalScroll(context, it)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ParentalLockDialog(onDismiss: () -> Unit, onUnlocked: () -> Unit) {
    val targetString = remember { (1..3).map { (0..9).random() }.joinToString("") }
    var input by remember { mutableStateOf("") }
    
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = DarkCardBackground,
            modifier = Modifier.width(220.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Parental Lock", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Enter numbers to access settings:",
                    textAlign = TextAlign.Center,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(targetString, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = KidsBlue, letterSpacing = 8.sp)
                Spacer(Modifier.height(16.dp))
                
                // Simple number pad
                val numbers = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.height(240.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(numbers) { num ->
                        Button(
                            onClick = { 
                                input += num
                                if (input == targetString) onUnlocked()
                                else if (input.length >= 3) input = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.05f)),
                            shape = CircleShape,
                            modifier = Modifier.size(52.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(num, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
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
    horizontalScroll: Boolean,
    onHorizontalScrollChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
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
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text("Settings", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(24.dp))
                
                Text("Video Folders", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = KidsBlue)
                Spacer(Modifier.height(12.dp))
                
                androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.weight(1f)) {
                    items(folders.toList()) { folderUri ->
                        val folderName = remember(folderUri) {
                            DocumentFile.fromTreeUri(context, android.net.Uri.parse(folderUri))?.name ?: "Unknown Folder"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = KidsYellow)
                            Spacer(Modifier.width(12.dp))
                            Text(folderName, modifier = Modifier.weight(1f), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = {
                                SettingsManager.removeRootFolder(context, folderUri)
                                folders = SettingsManager.getRootFolders(context)
                                onFoldersChanged()
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove", tint = KidsRed)
                            }
                        }
                    }
                    item {
                        Button(
                            onClick = { launcher.launch(null) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = KidsGreen)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Add Video Folder")
                        }
                    }
                }
                
                Divider(modifier = Modifier.padding(vertical = 16.dp), color = Color.White.copy(alpha = 0.1f))
                
                Text("Appearance", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = KidsBlue)
                Spacer(Modifier.height(16.dp))

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Horizontal Scroll", color = Color.White, modifier = Modifier.weight(1f))
                    Switch(
                        checked = horizontalScroll,
                        onCheckedChange = onHorizontalScrollChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = KidsBlue,
                            checkedTrackColor = KidsBlue.copy(alpha = 0.5f)
                        )
                    )
                }

                Spacer(Modifier.height(12.dp))
                
                SettingsGridOption(if (horizontalScroll) "Rows (Portrait)" else "Columns (Portrait)", gridColumnsPortrait, onGridColumnsPortraitChanged)
                Spacer(Modifier.height(12.dp))
                SettingsGridOption(if (horizontalScroll) "Rows (Landscape)" else "Columns (Landscape)", gridColumnsLandscape, onGridColumnsLandscapeChanged)
                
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
