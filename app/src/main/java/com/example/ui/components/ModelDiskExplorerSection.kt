package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.LinkedFolderEntity
import com.example.runtime.DeviceReadinessInspector
import com.example.runtime.DiskLocationType
import com.example.runtime.LocalDiskEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelDiskExplorerSection(
    entries: List<LocalDiskEntry>,
    linkedFolders: List<LinkedFolderEntity>,
    onImportFileClick: () -> Unit,
    onLinkFolderClick: () -> Unit,
    onUnlinkFolder: (String) -> Unit,
    onRegisterEntry: (LocalDiskEntry) -> Unit,
    onDeleteEntry: (LocalDiskEntry) -> Unit,
    onRefreshDisk: () -> Unit
) {
    var locationFilter by remember { mutableStateOf<DiskLocationType?>(null) }

    val filtered = remember(entries, locationFilter) {
        if (locationFilter == null) entries else entries.filter { it.locationType == locationFilter }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Quick SAF & Refresh controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onImportFileClick,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("explorer_import_file_button")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import File", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton(
                onClick = onLinkFolderClick,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("explorer_link_folder_button")
            ) {
                Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Link Folder", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Location filter chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = locationFilter == null,
                onClick = { locationFilter = null },
                label = { Text("All (${entries.size})") }
            )
            FilterChip(
                selected = locationFilter == DiskLocationType.APP_MODELS,
                onClick = { locationFilter = DiskLocationType.APP_MODELS },
                label = { Text("App Models") }
            )
            FilterChip(
                selected = locationFilter == DiskLocationType.APP_ARCHIVE,
                onClick = { locationFilter = DiskLocationType.APP_ARCHIVE },
                label = { Text("Cold Archive") }
            )
            FilterChip(
                selected = locationFilter == DiskLocationType.EXTERNAL_SAF,
                onClick = { locationFilter = DiskLocationType.EXTERNAL_SAF },
                label = { Text("External Disk") }
            )
        }

        // Linked SAF folders strip
        if (linkedFolders.isNotEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Linked Storage Folders (SAF)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    linkedFolders.forEach { folder ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = folder.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onUnlinkFolder(folder.uri) }) {
                                Icon(
                                    Icons.Rounded.LinkOff,
                                    contentDescription = "Unlink ${folder.displayName}"
                                )
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "No weight files in this folder yet",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Download a Cactus model from Catalog, import a .gguf/.bin file, or link a local folder on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onRefreshDisk) {
                        Text("Rescan Local Storage")
                    }
                }
            }
        } else {
            filtered.forEach { entry ->
                DiskEntryCard(
                    entry = entry,
                    onRegisterEntry = { onRegisterEntry(entry) },
                    onDeleteEntry = { onDeleteEntry(entry) }
                )
            }
        }
    }
}

@Composable
private fun DiskEntryCard(
    entry: LocalDiskEntry,
    onRegisterEntry: () -> Unit,
    onDeleteEntry: () -> Unit
) {
    val formattedDate = remember(entry.lastModified) {
        if (entry.lastModified <= 0L) "Unknown" else {
            SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(entry.lastModified))
        }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("disk_entry_${entry.name}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (entry.isArchive) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (entry.isArchive) Icons.Rounded.Archive else Icons.Rounded.InsertDriveFile,
                            contentDescription = null,
                            tint = if (entry.isArchive) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${DeviceReadinessInspector.formatBytes(entry.sizeBytes)} · $formattedDate",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AssistChip(
                    onClick = {},
                    label = { Text(entry.formatTag, style = MaterialTheme.typography.labelSmall) }
                )
            }

            Text(
                text = entry.pathOrUri,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (entry.linkedModelId == null && !entry.isArchive) {
                    FilledTonalButton(
                        onClick = onRegisterEntry,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import to Library")
                    }
                }
                if (entry.locationType != DiskLocationType.EXTERNAL_SAF) {
                    OutlinedButton(
                        onClick = onDeleteEntry,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete ${entry.name}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
