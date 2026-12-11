package com.kidovid.offlinevideoplayer.presentation.settings

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.material3.TextButton
import com.kidovid.offlinevideoplayer.presentation.components.ParentPinDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.kidovid.offlinevideoplayer.BuildConfig
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.local.CategoryUsageStats
import com.kidovid.offlinevideoplayer.data.local.VideoUsageStats
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import java.io.File

/** How many videos the "Manage videos" list adds each time. It is not lazy, so it is shown in pages. */
private const val MANAGE_VIDEOS_PAGE_SIZE = 50

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onAddFolderClick: () -> Unit,
    onRemoveFolder: (String) -> Unit,
    onGridColumnsPortraitChanged: (Int) -> Unit,
    onGridColumnsLandscapeChanged: (Int) -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onSleepTimerChanged: (Int) -> Unit,
    onRandomPreviewsChanged: (Boolean) -> Unit,
    onShowPlayerArrowsChanged: (Boolean) -> Unit,
    onStickyTopBarChanged: (Boolean) -> Unit,
    onShowFavoritesChanged: (Boolean) -> Unit,
    onShowCastChanged: (Boolean) -> Unit,
    onShowLockSettingChanged: (Boolean) -> Unit,
    onAutoplayNextChanged: (Boolean) -> Unit,
    onParentPinChanged: (String?) -> Unit,
    onDailyTimeLimitChanged: (Int) -> Unit,
    onToggleFolderHidden: (String) -> Unit,
    onToggleVideoHidden: (VideoItem) -> Unit,
    onClearUsageStats: () -> Unit,
    onClearCache: () -> Unit,
    onRegenerateThumbnails: () -> Unit,
    onPickCategoryImage: (String) -> Unit,
    onClearCategoryImage: (String) -> Unit
) {
    val context = LocalContext.current
    var showPinDialog by remember { mutableStateOf(false) }

    if (showPinDialog) {
        ParentPinDialog(
            onDismiss = { showPinDialog = false },
            onPinChosen = {
                onParentPinChanged(it)
                showPinDialog = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(WindowInsets.systemBars.asPaddingValues())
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
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // 2. Video Folders
            SettingsGroup(title = stringResource(R.string.section_video_folders)) {
                VideoFoldersSection(state.folders, context, onAddFolderClick, onRemoveFolder)
            }

            // 3. Parental Controls
            SettingsGroup(title = stringResource(R.string.section_parental_controls)) {
                SettingRow(
                    label = stringResource(R.string.label_parent_pin),
                    subtitle = stringResource(R.string.subtitle_parent_pin)
                ) {
                    TextButton(onClick = { if (state.hasParentPin) onParentPinChanged(null) else showPinDialog = true }) {
                        Text(stringResource(if (state.hasParentPin) R.string.button_remove_pin else R.string.button_set_pin))
                    }
                }

                SettingRow(
                    label = stringResource(R.string.label_daily_limit),
                    subtitle = stringResource(R.string.subtitle_daily_limit)
                ) {
                    ValueStepper(
                        value = state.dailyTimeLimit,
                        onValueChange = onDailyTimeLimitChanged,
                        unit = stringResource(R.string.unit_minutes),
                        offLabel = stringResource(R.string.sleep_timer_off),
                        range = 0..480,
                        step = 15
                    )
                }

                Spacer(Modifier.height(16.dp))

                SettingRow(
                    label = stringResource(R.string.label_sleep_timer),
                    subtitle = stringResource(R.string.subtitle_sleep_timer)
                ) {
                    ValueStepper(
                        value = state.sleepTimer,
                        onValueChange = onSleepTimerChanged,
                        unit = stringResource(R.string.unit_minutes),
                        offLabel = stringResource(R.string.sleep_timer_off),
                        range = 0..120,
                        step = 15
                    )
                }
            }

            // 4. Appearance
            SettingsGroup(title = stringResource(R.string.section_appearance)) {
                ThemeSelectionRow(state.themeMode, onThemeModeChanged)
                
                Spacer(Modifier.height(24.dp))
                
                SettingRow(
                    label = stringResource(R.string.label_columns_portrait),
                    subtitle = stringResource(R.string.subtitle_portrait)
                ) {
                    ValueStepper(
                        value = state.gridColumnsPortrait,
                        onValueChange = onGridColumnsPortraitChanged,
                        range = 0..10,
                        autoLabel = stringResource(R.string.label_auto)
                    )
                }

                SettingRow(
                    label = stringResource(R.string.label_columns_landscape),
                    subtitle = stringResource(R.string.subtitle_landscape)
                ) {
                    ValueStepper(
                        value = state.gridColumnsLandscape,
                        onValueChange = onGridColumnsLandscapeChanged,
                        range = 0..10,
                        autoLabel = stringResource(R.string.label_auto)
                    )
                }

                Spacer(Modifier.height(16.dp))

                SwitchSettingRow(
                    label = stringResource(R.string.label_random_previews),
                    subtitle = stringResource(R.string.subtitle_random_previews),
                    checked = state.randomPreviews,
                    onCheckedChange = onRandomPreviewsChanged
                )

                SwitchSettingRow(
                    label = stringResource(R.string.label_player_arrows),
                    subtitle = stringResource(R.string.subtitle_player_arrows),
                    checked = state.showPlayerArrows,
                    onCheckedChange = onShowPlayerArrowsChanged
                )

                SwitchSettingRow(
                    label = stringResource(R.string.label_sticky_top_bar),
                    subtitle = stringResource(R.string.subtitle_sticky_top_bar),
                    checked = state.stickyTopBar,
                    onCheckedChange = onStickyTopBarChanged
                )

                SwitchSettingRow(
                    label = stringResource(R.string.label_show_favorites),
                    subtitle = stringResource(R.string.subtitle_show_favorites),
                    checked = state.showFavorites,
                    onCheckedChange = onShowFavoritesChanged
                )

                SwitchSettingRow(
                    label = stringResource(R.string.label_show_cast),
                    subtitle = stringResource(R.string.subtitle_show_cast),
                    checked = state.showCast,
                    onCheckedChange = onShowCastChanged
                )

                SwitchSettingRow(
                    label = stringResource(R.string.label_show_lock),
                    subtitle = stringResource(R.string.subtitle_show_lock),
                    checked = state.showLockSetting,
                    onCheckedChange = onShowLockSettingChanged
                )

                SwitchSettingRow(
                    label = stringResource(R.string.label_autoplay_next),
                    subtitle = stringResource(R.string.subtitle_autoplay_next),
                    checked = state.autoplayNext,
                    onCheckedChange = onAutoplayNextChanged
                )
            }

            // 5. Visibility
            SettingsGroup(title = stringResource(R.string.section_visibility)) {
                VisibilityManagementSection(
                    allVideos = state.allVideos,
                    hiddenFolders = state.hiddenFolders,
                    onToggleFolderHidden = onToggleFolderHidden,
                    onToggleVideoHidden = onToggleVideoHidden
                )
            }

            // 5b. Category images
            SettingsGroup(title = stringResource(R.string.section_category_images)) {
                val categoryNames = remember(state.allVideos) {
                    state.allVideos.map { it.categoryName }.filter { it.isNotBlank() }.distinct().sorted()
                }
                if (categoryNames.isEmpty()) {
                    Text(
                        stringResource(R.string.no_folders_added),
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
                categoryNames.forEach { name ->
                    val image = state.categoryImages[name]
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                        if (image != null) {
                            IconButton(onClick = { onClearCategoryImage(name) }) {
                                Icon(Icons.Default.Delete, stringResource(R.string.content_desc_remove), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                            }
                        }
                        Surface(
                            onClick = { onPickCategoryImage(name) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                stringResource(if (image == null) R.string.button_choose_image else R.string.button_change_image),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // 6. Statistics & Storage
            SettingsGroup(title = stringResource(R.string.section_statistics)) {
                UsageStatisticsSection(
                    topVideos = state.topVideos,
                    categoryStats = state.categoryStats,
                    onClearUsageStats = onClearUsageStats
                )
            }

            // 7. Cache
            SettingsGroup(title = stringResource(R.string.section_cache)) {
                StorageOptimizationOption(state.cacheSize, onClearCache)
                Spacer(Modifier.height(12.dp))
                Surface(
                    onClick = { if (!state.isRegeneratingThumbnails) onRegenerateThumbnails() },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(
                            stringResource(if (state.isRegeneratingThumbnails) R.string.label_regenerating_thumbnails else R.string.label_regenerate_thumbnails),
                            fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            stringResource(R.string.subtitle_regenerate_thumbnails),
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }
            }

            // 8. About
            Text(
                text = stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )

            Spacer(Modifier.height(48.dp))
        }
    }
}

@Composable
fun SettingsGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)
        )
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
fun SettingRow(
    label: String,
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            }
        }
        content()
    }
}

@Composable
fun SwitchSettingRow(
    label: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    SettingRow(label, subtitle) {
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.scale(0.8f))
    }
}

@Composable
fun ValueStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    step: Int = 1,
    unit: String = "",
    autoLabel: String? = null,
    offLabel: String? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            onClick = { if (value > range.first) onValueChange(value - step) },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.Remove,
                    stringResource(R.string.content_desc_decrease),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        
        val displayValue = when {
            value == 0 && offLabel != null -> offLabel
            value == 0 && autoLabel != null -> autoLabel
            else -> "$value$unit"
        }
        
        Text(
            text = displayValue,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(54.dp),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )
        
        Surface(
            onClick = { if (value < range.last) onValueChange(value + step) },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.Add,
                    stringResource(R.string.content_desc_increase),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

@Composable
fun VisibilityManagementSection(
    allVideos: List<VideoItem>,
    hiddenFolders: Set<String>,
    onToggleFolderHidden: (String) -> Unit,
    onToggleVideoHidden: (VideoItem) -> Unit
) {
    val context = LocalContext.current
    val folders = remember(allVideos) {
        allVideos.groupBy { it.folderPath }
    }

    var showAllVideos by remember { mutableStateOf(false) }
    // Not a LazyColumn (we're inside a verticalScroll), so cap what is composed at once.
    var visibleVideos by remember { mutableIntStateOf(MANAGE_VIDEOS_PAGE_SIZE) }

    Column {
        Text(
            stringResource(R.string.label_folder_visibility),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        
        if (folders.isEmpty()) {
            Text(
                stringResource(R.string.no_folders_added),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        } else {
            folders.keys.forEach { folderUri ->
                val folderName = remember(folderUri) {
                    if (folderUri.startsWith("content://")) {
                        DocumentFile.fromTreeUri(context, folderUri.toUri())?.name ?: folderUri
                    } else {
                        File(folderUri).name
                    }
                }
                val isHidden = hiddenFolders.contains(folderUri)
                
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (isHidden) Icons.Default.Lock else Icons.Default.Folder,
                            null,
                            tint = if (isHidden) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            folderName,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Switch(
                        checked = !isHidden,
                        onCheckedChange = { onToggleFolderHidden(folderUri) },
                        modifier = Modifier.scale(0.7f)
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        
        Surface(
            onClick = { showAllVideos = !showAllVideos },
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    stringResource(R.string.label_manage_videos),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Icon(
                    if (showAllVideos) Icons.Default.Remove else Icons.Default.Add,
                    null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        if (showAllVideos) {
            Spacer(Modifier.height(12.dp))
            var budget = visibleVideos
            folders.forEach { (folderUri, videos) ->
                if (budget <= 0) return@forEach
                val folderName = remember(folderUri) {
                    if (folderUri.startsWith("content://")) {
                        DocumentFile.fromTreeUri(context, folderUri.toUri())?.name ?: folderUri
                    } else {
                        File(folderUri).name
                    }
                }
                
                Text(
                    folderName,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                
                val shown = videos.take(budget)
                budget -= shown.size
                shown.forEach { video ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            video.title,
                            fontSize = 13.sp,
                            color = if (video.isHidden) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Switch(
                            checked = !video.isHidden,
                            onCheckedChange = { onToggleVideoHidden(video) },
                            modifier = Modifier.scale(0.6f)
                        )
                    }
                }
            }
            if (allVideos.size > visibleVideos) {
                Text(
                    stringResource(R.string.button_show_more),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(8.dp).clickable { visibleVideos += MANAGE_VIDEOS_PAGE_SIZE }
                )
            }
        }
    }
}

@Composable
fun UsageStatisticsSection(
    topVideos: List<VideoUsageStats>,
    categoryStats: List<CategoryUsageStats>,
    onClearUsageStats: () -> Unit
) {
    val context = LocalContext.current
    if (topVideos.isEmpty() && categoryStats.isEmpty()) {
        Text(
            stringResource(R.string.label_no_stats),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )
    } else {
        Column {
            if (categoryStats.isNotEmpty()) {
                Text(stringResource(R.string.stats_by_category), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                categoryStats.forEach { stat ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stat.categoryName, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text(formatDuration(context, stat.totalDuration), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            if (topVideos.isNotEmpty()) {
                Text(stringResource(R.string.stats_most_played), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                topVideos.forEach { stat ->
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(stat.videoTitle, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stat.categoryName, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            Text("${stat.playCount} plays • ${formatDuration(context, stat.totalDuration)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            Text(
                stringResource(R.string.label_clear_stats),
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp).clickable { onClearUsageStats() }
            )
        }
    }
}

@Composable
fun StorageOptimizationOption(
    cacheSize: Long,
    onClearCache: () -> Unit
) {
    val context = LocalContext.current
    val formattedSize = remember(cacheSize) {
        android.text.format.Formatter.formatFileSize(context, cacheSize)
    }
    
    Surface(
        onClick = onClearCache,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.label_clear_cache), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(stringResource(R.string.label_cache_usage, formattedSize), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            }
            Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun ThemeSelectionRow(
    currentMode: ThemeMode,
    onModeChanged: (ThemeMode) -> Unit
) {
    Column {
        Text(stringResource(R.string.label_theme), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeMode.entries.forEach { mode ->
                val isSelected = currentMode == mode
                
                val themeLabel = when(mode) {
                    ThemeMode.DARK -> stringResource(R.string.theme_dark)
                    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                    ThemeMode.OLED -> stringResource(R.string.theme_oled)
                    ThemeMode.COLOR -> stringResource(R.string.theme_color)
                }

                Surface(
                    onClick = { onModeChanged(mode) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text(
                            themeLabel,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VideoFoldersSection(
    folders: Set<String>,
    context: Context,
    onAddFolderClick: () -> Unit,
    onRemoveFolder: (String) -> Unit
) {
    val unknownFolderLabel = stringResource(R.string.unknown_folder)
    Column(modifier = Modifier.fillMaxWidth()) {
        folders.forEach { folderUri ->
            val folderName = remember(folderUri) {
                if (folderUri.startsWith("content://")) {
                    DocumentFile.fromTreeUri(context, folderUri.toUri())?.name ?: unknownFolderLabel
                } else {
                    File(folderUri).name
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Text(folderName, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp)
                IconButton(onClick = { onRemoveFolder(folderUri) }) {
                    Icon(Icons.Default.Delete, stringResource(R.string.content_desc_remove), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                }
            }
        }

        Surface(
            onClick = onAddFolderClick,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primary
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.button_add_folder), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

private fun formatDuration(context: Context, millis: Long): String {
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val hUnit = context.getString(R.string.unit_hours)
    val mUnit = context.getString(R.string.unit_minutes)
    return if (hours > 0) "${hours}$hUnit ${minutes}$mUnit" else "${minutes}$mUnit"
}
