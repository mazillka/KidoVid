package com.kidovid.offlinevideoplayer.presentation.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.material3.TextButton
import com.kidovid.offlinevideoplayer.presentation.components.ParentPinDialog
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kidovid.offlinevideoplayer.BuildConfig
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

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
