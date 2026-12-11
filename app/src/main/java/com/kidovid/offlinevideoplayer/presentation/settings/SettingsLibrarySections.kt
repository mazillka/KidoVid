package com.kidovid.offlinevideoplayer.presentation.settings

import android.content.Context
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.local.CategoryUsageStats
import com.kidovid.offlinevideoplayer.data.local.VideoUsageStats
import java.io.File
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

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
