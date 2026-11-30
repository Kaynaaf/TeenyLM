package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.BenchmarkResultEntity
import com.example.data.local.LocalModelEntity
import com.example.runtime.ActiveEngineState
import com.example.runtime.DeviceReadinessInspector
import com.example.runtime.DeviceReadinessProfile
import com.example.runtime.StorageBreakdown
import com.example.ui.components.ModelDiskExplorerSection
import com.example.ui.viewmodel.ModelDashboardViewModel
import com.example.ui.viewmodel.ModelSortOrder
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelDashboardScreen(
    viewModel: ModelDashboardViewModel,
    snackbarHostState: SnackbarHostState
) {
    val models by viewModel.models.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val linkedFolders by viewModel.linkedFolders.collectAsStateWithLifecycle()
    val diskEntries by viewModel.diskEntries.collectAsStateWithLifecycle()
    val storage by viewModel.storageBreakdown.collectAsStateWithLifecycle()
    val deviceProfile by viewModel.deviceProfile.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val tuning by viewModel.tuningConfig.collectAsStateWithLifecycle()
    val isCheckingUpdates by viewModel.isCheckingUpdates.collectAsStateWithLifecycle()
    val updateSummary by viewModel.lastUpdateSummary.collectAsStateWithLifecycle()
    val runningBenchmarkId by viewModel.runningBenchmarkModelId.collectAsStateWithLifecycle()
    val benchmarks by viewModel.benchmarks.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingLowRamModel by viewModel.pendingLowRamWarningModel.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Library, 1=Disk Explorer, 2=Benchmarks
    var libraryFilter by remember { mutableStateOf("ALL") }
    var modelPendingDelete by remember { mutableStateOf<LocalModelEntity?>(null) }
    var showAddCustomRepoDialog by remember { mutableStateOf(false) }

    val fileImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importSafFile(it) }
    }

    val folderLinkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let { viewModel.linkSafFolder(it) }
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val filteredAndSortedModels = remember(models, libraryFilter, sortOrder) {
        val filtered = when (libraryFilter) {
            "UNDER_512" -> models.filter { it.estimatedRamMb <= 512 }
            "UNDER_1024" -> models.filter { it.estimatedRamMb <= 1024 }
            "READY" -> models.filter { it.status == "READY" }
            "ARCHIVED" -> models.filter { it.status == "ARCHIVED" }
            else -> models
        }
        when (sortOrder) {
            ModelSortOrder.LOWEST_RAM -> filtered.sortedBy { it.estimatedRamMb }
            ModelSortOrder.HIGHEST_RAM -> filtered.sortedByDescending { it.estimatedRamMb }
            ModelSortOrder.SMALLEST_SIZE -> filtered.sortedBy { it.fileSizeBytes }
            ModelSortOrder.NAME -> filtered.sortedBy { it.displayName.lowercase(Locale.US) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sleek 56dp Top Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Models",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${deviceProfile.availableRamMb} MB free RAM · ${deviceProfile.primaryAbi}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { showAddCustomRepoDialog = true },
                        modifier = Modifier.testTag("add_hf_repo_button")
                    ) {
                        Icon(
                            Icons.Rounded.AddLink,
                            contentDescription = "Add HuggingFace repository",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    FilledTonalButton(
                        onClick = { viewModel.checkForRemoteUpdates() },
                        enabled = !isCheckingUpdates,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("check_updates_button")
                    ) {
                        if (isCheckingUpdates) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_check_updates), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StorageAndDeviceCard(
                    profile = deviceProfile,
                    storage = storage,
                    reclaimedSessionBytes = tuning.reclaimedBytesSession,
                    onImportClick = { fileImportLauncher.launch(arrayOf("*/*")) }
                )
            }

            if (updateSummary != null) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (updateSummary!!.updatesFound > 0) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Update, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = updateSummary!!.details,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                val tabs = listOf("Library", "Disk Explorer", "Benchmarks")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { idx, title ->
                        SegmentedButton(
                            selected = selectedTab == idx,
                            onClick = {
                                selectedTab = idx
                                if (idx == 1) viewModel.refreshStorageAndDiskExplorer()
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                            modifier = Modifier.testTag("dashboard_tab_${title.lowercase().replace(" ", "_")}")
                        ) {
                            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // RAM Sort Row
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item {
                                    Text(
                                        text = "Sort:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(end = 2.dp)
                                    )
                                }
                                items(ModelSortOrder.entries) { order ->
                                    FilterChip(
                                        selected = sortOrder == order,
                                        onClick = { viewModel.setSortOrder(order) },
                                        label = { Text(order.label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("sort_${order.name.lowercase()}")
                                    )
                                }
                            }

                            // RAM Tier & Status Filter Row
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "ALL" to "All (${models.size})",
                                    "UNDER_512" to "≤ 512 MB RAM",
                                    "UNDER_1024" to "≤ 1 GB RAM",
                                    "READY" to "Ready (${models.count { it.status == "READY" }})",
                                    "ARCHIVED" to "Archived (${models.count { it.status == "ARCHIVED" }})"
                                ).forEach { (key, label) ->
                                    FilterChip(
                                        selected = libraryFilter == key,
                                        onClick = { libraryFilter = key },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("filter_${key.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    items(filteredAndSortedModels, key = { it.id }) { model ->
                        val isActive = (engineState as? ActiveEngineState.Ready)?.model?.id == model.id
                        val isLoading = (engineState as? ActiveEngineState.Initializing)?.modelName == model.displayName
                        ModelCatalogCard(
                            model = model,
                            isActive = isActive,
                            isLoading = isLoading,
                            isBenchmarking = runningBenchmarkId == model.id,
                            onDownloadOrUpdate = { viewModel.downloadOrUpdateModel(model) },
                            onLoad = { viewModel.requestLoadModel(model) },
                            onUnload = { viewModel.unloadActiveModel() },
                            onArchive = { viewModel.archiveModel(model) },
                            onRestore = { viewModel.restoreArchivedModel(model) },
                            onBenchmark = { viewModel.runBenchmark(model) },
                            onDelete = { modelPendingDelete = model }
                        )
                    }
                }

                1 -> {
                    item {
                        ModelDiskExplorerSection(
                            entries = diskEntries,
                            linkedFolders = linkedFolders,
                            onImportFileClick = { fileImportLauncher.launch(arrayOf("*/*")) },
                            onLinkFolderClick = { folderLinkLauncher.launch(null) },
                            onUnlinkFolder = { viewModel.unlinkFolder(it) },
                            onRegisterEntry = { viewModel.registerDiskEntry(it) },
                            onDeleteEntry = { viewModel.deleteRawDiskEntry(it) },
                            onRefreshDisk = { viewModel.refreshStorageAndDiskExplorer() }
                        )
                    }
                }

                2 -> {
                    if (benchmarks.isEmpty()) {
                        item {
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
                                        Icons.Rounded.Speed,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text("No Benchmarks Recorded Yet", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Load any ready model in Library and tap Benchmark to measure TTFT, decode speed, and native RAM usage.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(benchmarks, key = { it.id }) { bench ->
                            BenchmarkResultCard(
                                result = bench,
                                onDelete = { viewModel.deleteBenchmark(bench.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddCustomRepoDialog) {
        AddCustomHfRepoDialog(
            onDismiss = { showAddCustomRepoDialog = false },
            onAddAndDownload = { repoId, name, estRam ->
                viewModel.addAndDownloadCustomHfRepo(repoId, name, estRam)
                showAddCustomRepoDialog = false
            }
        )
    }

    pendingLowRamModel?.let { warnModel ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissLowRamWarning() },
            icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null) },
            title = { Text("High RAM Footprint") },
            text = {
                Text(
                    "${warnModel.displayName} estimates ~${warnModel.estimatedRamMb} MB RAM, while ${deviceProfile.deviceLabel} currently has ${deviceProfile.availableRamMb} MB free RAM. Low-RAM Safe Mode will cap context at 1024 tokens."
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.loadModelConfirmed(warnModel) }) {
                    Text("Load Anyway")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissLowRamWarning() }) {
                    Text("Cancel")
                }
            }
        )
    }

    modelPendingDelete?.let { delModel ->
        AlertDialog(
            onDismissRequest = { modelPendingDelete = null },
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
            title = { Text("Delete Model Weights?") },
            text = {
                val sizeLabel = DeviceReadinessInspector.formatBytes(
                    if (delModel.status == "ARCHIVED") delModel.archivedSizeBytes else delModel.fileSizeBytes
                )
                Text("This will permanently remove local files for ${delModel.displayName} (~$sizeLabel) from disk and reclaim storage.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        viewModel.deleteModel(delModel)
                        modelPendingDelete = null
                    }
                ) {
                    Text("Delete & Reclaim")
                }
            },
            dismissButton = {
                TextButton(onClick = { modelPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StorageAndDeviceCard(
    profile: DeviceReadinessProfile,
    storage: StorageBreakdown,
    reclaimedSessionBytes: Long,
    onImportClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                MaterialTheme.shapes.large
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Storage & Memory", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onImportClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import File")
                }
            }

            val total = (storage.activeWeightsBytes + storage.archivedWeightsBytes + storage.freeDeviceBytes)
                .coerceAtLeast(1L).toFloat()
            val activeFraction = (storage.activeWeightsBytes / total).coerceIn(0.02f, 0.9f)
            val archiveFraction = (storage.archivedWeightsBytes / total).coerceIn(0f, 0.9f)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (storage.activeWeightsBytes > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(activeFraction)
                            .height(8.dp)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
                if (storage.archivedWeightsBytes > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(archiveFraction)
                            .height(8.dp)
                            .background(MaterialTheme.colorScheme.tertiary)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Active: ${DeviceReadinessInspector.formatBytes(storage.activeWeightsBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Archived: ${DeviceReadinessInspector.formatBytes(storage.archivedWeightsBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Text(
                    text = "Free: ${DeviceReadinessInspector.formatBytes(storage.freeDeviceBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (reclaimedSessionBytes > 0L) {
                    Text(
                        text = "Reclaimed: ${DeviceReadinessInspector.formatBytes(reclaimedSessionBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(
                        text = "${profile.deviceLabel} · ${profile.availableRamMb}/${profile.totalRamMb} MB RAM",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelCatalogCard(
    model: LocalModelEntity,
    isActive: Boolean,
    isLoading: Boolean,
    isBenchmarking: Boolean,
    onDownloadOrUpdate: () -> Unit,
    onLoad: () -> Unit,
    onUnload: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onBenchmark: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                },
                shape = MaterialTheme.shapes.large
            )
            .testTag("model_card_${model.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = model.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = buildString {
                            append("${model.paramCountLabel} · ${model.quantization}")
                            if (model.fileSizeBytes > 0L) {
                                append(" · ${DeviceReadinessInspector.formatBytes(model.fileSizeBytes)}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    Text(
                        text = "~${model.estimatedRamMb} MB RAM",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isActive) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = model.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(
                    onClick = {},
                    label = {
                        Text(
                            text = when {
                                isActive -> "ACTIVE"
                                model.hasUpdateAvailable -> "UPDATE"
                                else -> model.status
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
                AssistChip(onClick = {}, label = { Text(model.category, style = MaterialTheme.typography.labelSmall) })
                if (model.supportsVision) {
                    AssistChip(onClick = {}, label = { Text("Vision", style = MaterialTheme.typography.labelSmall) })
                }
                if (model.supportsTools) {
                    AssistChip(onClick = {}, label = { Text("Tool Calling", style = MaterialTheme.typography.labelSmall) })
                }
            }

            AnimatedVisibility(visible = model.status == "DOWNLOADING") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { model.downloadProgress.coerceIn(0.05f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Downloading weights… ${(model.downloadProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (model.status) {
                    "REMOTE", "ERROR" -> {
                        Button(
                            onClick = onDownloadOrUpdate,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("download_model_${model.id}")
                        ) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (model.status == "ERROR") "Retry Download" else "Download")
                        }
                    }

                    "ARCHIVED" -> {
                        Button(
                            onClick = onRestore,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("restore_model_${model.id}")
                        ) {
                            Icon(Icons.Rounded.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore")
                        }
                        OutlinedButton(
                            onClick = onDelete,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    "READY" -> {
                        if (isActive) {
                            FilledTonalButton(
                                onClick = onUnload,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Unload RAM")
                            }
                        } else {
                            Button(
                                onClick = onLoad,
                                enabled = !isLoading,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("load_model_${model.id}")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text("Load")
                            }
                        }

                        if (model.hasUpdateAvailable) {
                            FilledTonalButton(
                                onClick = onDownloadOrUpdate,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Rounded.Update, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Update")
                            }
                        }

                        if (model.category != "STT") {
                            FilledTonalButton(
                                onClick = onBenchmark,
                                enabled = !isBenchmarking,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("benchmark_model_${model.id}")
                            ) {
                                if (isBenchmarking) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text("Benchmark")
                            }
                        }

                        OutlinedButton(
                            onClick = onArchive,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("archive_model_${model.id}")
                        ) {
                            Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Archive")
                        }

                        OutlinedButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("delete_model_${model.id}")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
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
}

@Composable
private fun AddCustomHfRepoDialog(
    onDismiss: () -> Unit,
    onAddAndDownload: (String, String, Int) -> Unit
) {
    var repoId by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var estRamText by remember { mutableStateOf("512") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add HuggingFace Model") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Enter a HuggingFace repository ID (e.g. Cactus-Compute/Qwen3-0.6B) to stream weights directly into local storage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = repoId,
                    onValueChange = { repoId = it },
                    label = { Text("Repository ID (owner/repo)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_hf_repo_input")
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = estRamText,
                    onValueChange = { estRamText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Estimated RAM (MB)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = repoId.contains('/'),
                onClick = {
                    val ram = estRamText.toIntOrNull() ?: 512
                    onAddAndDownload(repoId, displayName, ram)
                },
                modifier = Modifier.testTag("confirm_add_hf_repo_button")
            ) {
                Text("Download")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun BenchmarkResultCard(
    result: BenchmarkResultEntity,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                MaterialTheme.shapes.medium
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(result.modelName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        result.promptProfile,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete benchmark")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = "Decode",
                    value = String.format(Locale.US, "%.1f tok/s", result.tokensPerSec),
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "TTFT",
                    value = "${result.ttftMs} ms",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Peak Heap",
                    value = "${result.peakRamMb} MB",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}
