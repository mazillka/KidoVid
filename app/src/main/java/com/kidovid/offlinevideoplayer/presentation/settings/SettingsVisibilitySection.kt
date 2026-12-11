package com.kidovid.offlinevideoplayer.presentation.settings

import androidx.core.net.toUri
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import java.io.File
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** How many videos the "Manage videos" list adds each time. It is not lazy, so it is shown in pages. */
private const val MANAGE_VIDEOS_PAGE_SIZE = 50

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
