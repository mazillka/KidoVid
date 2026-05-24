package com.kidovid.offlinevideoplayer.presentation.settings

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.local.CategoryUsageStats
import com.kidovid.offlinevideoplayer.data.local.VideoUsageStats
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import java.io.File

@Composable
    fun SettingsScreen(
        onBack: () -> Unit,
        folders: Set<String>,
        onRemoveFolder: (String) -> Unit,
        onAddFolderClick: () -> Unit,
        gridColumnsPortrait: Int,
        onGridColumnsPortraitChanged: (Int) -> Unit,
        gridColumnsLandscape: Int,
        onGridColumnsLandscapeChanged: (Int) -> Unit,
        themeMode: ThemeMode,
        onThemeModeChanged: (ThemeMode) -> Unit,
        isPremium: Boolean,
        onPremiumChanged: (Boolean) -> Unit,
        onRestorePurchase: () -> Unit,
        sleepTimer: Int,
        onSleepTimerChanged: (Int) -> Unit,
        randomPreviews: Boolean,
        onRandomPreviewsChanged: (Boolean) -> Unit,
        showPlayerArrows: Boolean,
        onShowPlayerArrowsChanged: (Boolean) -> Unit,
        stickyTopBar: Boolean,
        onStickyTopBarChanged: (Boolean) -> Unit,
        showFavorites: Boolean,
        onShowFavoritesChanged: (Boolean) -> Unit,
        showCast: Boolean,
        onShowCastChanged: (Boolean) -> Unit,
        showLockSetting: Boolean,
        onShowLockSettingChanged: (Boolean) -> Unit,
        dailyTimeLimit: Int,
        onDailyTimeLimitChanged: (Int) -> Unit,
        hiddenFolders: Set<String>,
        onToggleFolderHidden: (String) -> Unit,
        allVideos: List<VideoItem>,
        onToggleVideoHidden: (VideoItem) -> Unit,
        topVideos: List<VideoUsageStats>,
        categoryStats: List<CategoryUsageStats>,
        onClearUsageStats: () -> Unit,
        cacheSize: Long,
        onClearCache: () -> Unit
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
                    stringResource(R.string.button_restore_purchase),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRestorePurchase() }
                        .padding(vertical = 8.dp),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))

                Text(
                    stringResource(R.string.section_video_folders),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(12.dp))
                FolderListSimple(folders, context, onAddFolderClick, onRemoveFolder)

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

                Spacer(Modifier.height(24.dp))
                ShowPlayerArrowsOption(showPlayerArrows, onShowPlayerArrowsChanged)

                Spacer(Modifier.height(24.dp))
                StickyTopBarOption(stickyTopBar, onStickyTopBarChanged)

                Spacer(Modifier.height(24.dp))
                ShowFavoritesOption(showFavorites, onShowFavoritesChanged)

                Spacer(Modifier.height(24.dp))
                ShowCastOption(showCast, onShowCastChanged)

                Spacer(Modifier.height(24.dp))
                ShowLockOption(showLockSetting, onShowLockSettingChanged)


                Spacer(Modifier.height(32.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                Spacer(Modifier.height(24.dp))

                Text(
                    stringResource(R.string.section_visibility),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(16.dp))
                
                VisibilityManagementSection(
                    allVideos = allVideos,
                    hiddenFolders = hiddenFolders,
                    onToggleFolderHidden = onToggleFolderHidden,
                    onToggleVideoHidden = onToggleVideoHidden
                )

                Spacer(Modifier.height(32.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                Spacer(Modifier.height(24.dp))

                Text(
                    stringResource(R.string.section_statistics),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(16.dp))

                UsageStatisticsSection(
                    topVideos = topVideos,
                    categoryStats = categoryStats,
                    onClearUsageStats = onClearUsageStats
                )

                Spacer(Modifier.height(32.dp))
                StorageOptimizationOption(cacheSize, onClearCache)

                Spacer(Modifier.height(32.dp))
                PremiumFeaturesSection(
                    isPremium,
                    onPremiumChanged,
                    sleepTimer,
                    onSleepTimerChanged,
                    dailyTimeLimit,
                    onDailyTimeLimitChanged
                )

                Spacer(Modifier.height(32.dp))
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
        val categories = remember(allVideos) {
            allVideos.groupBy { it.folderPath }
        }

        var showAllVideos by remember { mutableStateOf(false) }

        Column {
            Text(
                stringResource(R.string.label_folder_visibility),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            
            if (categories.isEmpty()) {
                Text(
                    stringResource(R.string.no_folders_added),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            } else {
                categories.keys.forEach { folderUri ->
                    val folderName = remember(folderUri) {
                        if (folderUri.startsWith("content://")) {
                            DocumentFile.fromTreeUri(context, Uri.parse(folderUri))?.name ?: folderUri
                        } else {
                            File(folderUri).name
                        }
                    }
                    val isHidden = hiddenFolders.contains(folderUri)
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleFolderHidden(folderUri) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (isHidden) Icons.Default.Lock else Icons.Default.Folder,
                                contentDescription = null,
                                tint = if (isHidden) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                folderName,
                                fontSize = 14.sp,
                                color = if (isHidden) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = !isHidden,
                            onCheckedChange = { onToggleFolderHidden(folderUri) },
                            modifier = Modifier.scale(0.8f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAllVideos = !showAllVideos },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        stringResource(R.string.label_manage_videos),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Icon(
                        if (showAllVideos) Icons.Default.Remove else Icons.Default.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            if (showAllVideos) {
                Spacer(Modifier.height(16.dp))
                val groupedVideos = allVideos.groupBy { it.folderPath }
                
                groupedVideos.forEach { (folderUri, videos) ->
                    val folderName = remember(folderUri) {
                        if (folderUri.startsWith("content://")) {
                            DocumentFile.fromTreeUri(context, Uri.parse(folderUri))?.name ?: folderUri
                        } else {
                            File(folderUri).name
                        }
                    }
                    
                    Text(
                        folderName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    
                    videos.forEach { video ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleVideoHidden(video) }
                                .padding(vertical = 4.dp, horizontal = 8.dp),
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
                                modifier = Modifier.scale(0.7f)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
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
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            Column {
                if (categoryStats.isNotEmpty()) {
                    Text(
                        stringResource(R.string.label_category_stats),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    categoryStats.forEach { stat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(stat.categoryName, fontSize = 14.sp)
                            Text(
                                stringResource(R.string.label_total_watch_time, formatDuration(stat.totalDuration)),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                if (topVideos.isNotEmpty()) {
                    Text(
                        stringResource(R.string.label_top_videos),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    topVideos.forEach { stat ->
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Text(
                                stat.videoTitle,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    stat.categoryName,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                                Row {
                                    Text(
                                        stringResource(R.string.label_play_count, stat.playCount),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        formatDuration(stat.totalDuration),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.label_clear_stats),
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable { onClearUsageStats() }
                        .padding(vertical = 8.dp)
                )
            }
        }
    }

    private fun formatDuration(millis: Long): String {
        val totalSeconds = millis / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        return if (hours > 0) {
            "${hours}h ${minutes}m"
        } else {
            "${minutes}m"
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
    fun ShowPlayerArrowsOption(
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
                    stringResource(R.string.label_player_arrows),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    stringResource(R.string.subtitle_player_arrows),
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
    fun StickyTopBarOption(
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
                    stringResource(R.string.label_sticky_top_bar),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    stringResource(R.string.subtitle_sticky_top_bar),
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
    fun ShowFavoritesOption(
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
                    stringResource(R.string.label_show_favorites),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    stringResource(R.string.subtitle_show_favorites),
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
    fun ShowCastOption(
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
                    stringResource(R.string.label_show_cast),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    stringResource(R.string.subtitle_show_cast),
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
    fun ShowLockOption(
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
                    stringResource(R.string.label_show_lock),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    stringResource(R.string.subtitle_show_lock),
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
    fun StorageOptimizationOption(
        cacheSize: Long,
        onClearCache: () -> Unit
    ) {
        val context = LocalContext.current
        val formattedSize = remember(cacheSize) {
            android.text.format.Formatter.formatFileSize(context, cacheSize)
        }
        Column {
            Text(
                stringResource(R.string.section_storage),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClearCache() },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.label_clear_cache),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            stringResource(R.string.label_cache_usage, formattedSize),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            fontSize = 14.sp
                        )
                    }
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    @Composable
    fun PremiumFeaturesSection(
        isPremium: Boolean,
        onPremiumChanged: (Boolean) -> Unit,
        sleepTimer: Int,
        onSleepTimerChanged: (Int) -> Unit,
        dailyTimeLimit: Int,
        onDailyTimeLimitChanged: (Int) -> Unit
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

            // Daily Time Limit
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
                        stringResource(R.string.label_daily_limit),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        stringResource(R.string.subtitle_daily_limit),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        fontSize = 14.sp
                    )
                }

                if (isPremium) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (dailyTimeLimit > 0) onDailyTimeLimitChanged(dailyTimeLimit - 15) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.Remove,
                                contentDescription = stringResource(R.string.content_desc_decrease),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (dailyTimeLimit == 0) stringResource(R.string.sleep_timer_off) else stringResource(R.string.sleep_timer_minutes, dailyTimeLimit),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            modifier = Modifier.width(50.dp),
                            textAlign = TextAlign.Center
                        )
                        IconButton(
                            onClick = { if (dailyTimeLimit < 480) onDailyTimeLimitChanged(dailyTimeLimit + 15) },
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

            Spacer(Modifier.height(24.dp))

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
        currentMode: ThemeMode,
        onModeChanged: (ThemeMode) -> Unit,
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
                ThemeMode.entries.forEach { mode ->
                    val isLocked = !isPremium && mode != ThemeMode.COLOR
                    val isSelected = if (isPremium) currentMode == mode else mode == ThemeMode.COLOR
                    
                    val themeLabel = when(mode) {
                        ThemeMode.DARK -> stringResource(R.string.theme_dark)
                        ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                        ThemeMode.OLED -> stringResource(R.string.theme_oled)
                        ThemeMode.COLOR -> stringResource(R.string.theme_color)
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
        onRemoveFolder: (String) -> Unit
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
                        onRemoveFolder(folderUri)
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
