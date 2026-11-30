package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.SaguaroApplication
import com.example.data.local.BenchmarkResultEntity
import com.example.data.local.InferenceTuningConfig
import com.example.data.local.LinkedFolderEntity
import com.example.data.local.LocalModelEntity
import com.example.runtime.ActiveEngineState
import com.example.runtime.DeviceReadinessInspector
import com.example.runtime.DeviceReadinessProfile
import com.example.runtime.LocalDiskEntry
import com.example.runtime.StorageBreakdown
import com.example.runtime.UpdateCheckSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

enum class ModelSortOrder(val label: String) {
    LOWEST_RAM("Lowest RAM First"),
    HIGHEST_RAM("Highest RAM First"),
    SMALLEST_SIZE("Smallest Disk Size"),
    NAME("Name A–Z")
}

class ModelDashboardViewModel(private val app: SaguaroApplication) : ViewModel() {

    private val modelDao = app.database.localModelDao()
    private val folderDao = app.database.linkedFolderDao()
    private val benchmarkDao = app.database.benchmarkDao()
    private val tuningRepo = app.tuningRepository

    val models: StateFlow<List<LocalModelEntity>> = modelDao.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val linkedFolders: StateFlow<List<LinkedFolderEntity>> = folderDao.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val benchmarks: StateFlow<List<BenchmarkResultEntity>> = benchmarkDao.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val tuningConfig: StateFlow<InferenceTuningConfig> = tuningRepo.tuningFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = InferenceTuningConfig()
    )

    val engineState: StateFlow<ActiveEngineState> = app.engineManager.engineState

    private val _sortOrder = MutableStateFlow(ModelSortOrder.LOWEST_RAM)
    val sortOrder: StateFlow<ModelSortOrder> = _sortOrder.asStateFlow()

    private val _deviceProfile = MutableStateFlow(DeviceReadinessInspector.inspect(app))
    val deviceProfile: StateFlow<DeviceReadinessProfile> = _deviceProfile.asStateFlow()

    private val _diskEntries = MutableStateFlow<List<LocalDiskEntry>>(emptyList())
    val diskEntries: StateFlow<List<LocalDiskEntry>> = _diskEntries.asStateFlow()

    private val _storageBreakdown = MutableStateFlow(StorageBreakdown(0L, 0L, 0L, 0L))
    val storageBreakdown: StateFlow<StorageBreakdown> = _storageBreakdown.asStateFlow()

    private val _isCheckingUpdates = MutableStateFlow(false)
    val isCheckingUpdates: StateFlow<Boolean> = _isCheckingUpdates.asStateFlow()

    private val _lastUpdateSummary = MutableStateFlow<UpdateCheckSummary?>(null)
    val lastUpdateSummary: StateFlow<UpdateCheckSummary?> = _lastUpdateSummary.asStateFlow()

    private val _runningBenchmarkModelId = MutableStateFlow<String?>(null)
    val runningBenchmarkModelId: StateFlow<String?> = _runningBenchmarkModelId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _pendingLowRamWarningModel = MutableStateFlow<LocalModelEntity?>(null)
    val pendingLowRamWarningModel: StateFlow<LocalModelEntity?> = _pendingLowRamWarningModel.asStateFlow()

    init {
        refreshStorageAndDiskExplorer()
        syncLiveCactusCatalogSilently()
    }

    fun setSortOrder(order: ModelSortOrder) {
        _sortOrder.value = order
    }

    fun refreshStorageAndDiskExplorer() {
        viewModelScope.launch {
            _deviceProfile.value = DeviceReadinessInspector.inspect(app)
            val allModels = modelDao.getAllOnce()
            val folders = folderDao.getAllOnce()
            val entries = app.storageManager.scanDiskEntries(allModels, folders)
            _diskEntries.value = entries
            _storageBreakdown.value = app.storageManager.computeStorageBreakdown(entries)
        }
    }

    private fun syncLiveCactusCatalogSilently() {
        viewModelScope.launch {
            syncLiveCactusCatalog()
        }
    }

    private suspend fun syncLiveCactusCatalog() {
        val catalog = app.engineManager.fetchLiveCatalog().getOrNull() ?: return
        val (lmModels, voiceModels) = catalog
        val existing = modelDao.getAllOnce()

        for (remote in lmModels) {
            val normRemote = remote.slug.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
            val match = existing.firstOrNull {
                it.slug.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "") == normRemote ||
                    it.id.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "") == normRemote
            }
            val sizeBytes = remote.sizeMb.toLong() * 1024L * 1024L
            val estRam = (remote.sizeMb * 1.45f).toInt().coerceAtLeast(140)
            if (match != null) {
                val diskExists = File(app.storageManager.modelsDir, remote.slug).let {
                    it.exists() && DeviceReadinessInspector.directorySize(it) > 1024L
                }
                modelDao.update(
                    match.copy(
                        slug = remote.slug,
                        downloadUrl = remote.downloadUrl,
                        fileSizeBytes = if (match.status == "READY") match.fileSizeBytes else sizeBytes.coerceAtLeast(match.fileSizeBytes),
                        supportsVision = remote.supportsVision || match.supportsVision,
                        supportsTools = remote.supportsToolCalling || match.supportsTools,
                        status = if (diskExists && match.status != "ARCHIVED") "READY" else match.status
                    )
                )
            } else {
                val diskDir = File(app.storageManager.modelsDir, remote.slug)
                val isReady = remote.isDownloaded || (diskDir.exists() && DeviceReadinessInspector.directorySize(diskDir) > 1024L)
                modelDao.upsert(
                    LocalModelEntity(
                        id = remote.slug,
                        displayName = remote.name.ifBlank { remote.slug },
                        slug = remote.slug,
                        hfRepoId = "",
                        description = "Live Cactus Compute edge model (${remote.quantization}-bit).",
                        sourceType = "HUGGINGFACE",
                        category = if (remote.supportsVision) "VISION" else "LLM",
                        localPath = if (isReady) diskDir.absolutePath else null,
                        downloadUrl = remote.downloadUrl,
                        fileSizeBytes = sizeBytes,
                        quantization = "${remote.quantization}-bit",
                        paramCountLabel = "${remote.sizeMb} MB",
                        estimatedRamMb = estRam,
                        supportsVision = remote.supportsVision,
                        supportsTools = remote.supportsToolCalling,
                        isLowRamSafe = estRam <= 1100,
                        status = if (isReady) "READY" else "REMOTE",
                        downloadProgress = if (isReady) 1f else 0f
                    )
                )
            }
        }

        for (voice in voiceModels) {
            val normVoice = voice.slug.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
            val match = existing.firstOrNull {
                it.category == "STT" &&
                    (it.slug.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "") == normVoice ||
                        it.slug.contains("whist", true) || it.slug.contains("whisper", true))
            }
            if (match != null && match.downloadUrl.isNullOrBlank()) {
                modelDao.update(
                    match.copy(
                        slug = voice.slug,
                        downloadUrl = voice.downloadUrl
                    )
                )
            }
        }
    }

    fun checkForRemoteUpdates() {
        if (_isCheckingUpdates.value) return
        viewModelScope.launch {
            _isCheckingUpdates.value = true
            syncLiveCactusCatalog()
            val currentModels = modelDao.getAllOnce()
            val (updated, summary) = app.storageManager.checkHuggingFaceUpdates(currentModels)
            updated.forEach { modelDao.update(it) }
            _lastUpdateSummary.value = summary
            _statusBanner.value = summary.details
            _isCheckingUpdates.value = false
        }
    }

    fun downloadOrUpdateModel(model: LocalModelEntity) {
        viewModelScope.launch {
            modelDao.update(model.copy(status = "DOWNLOADING", downloadProgress = 0.05f))
            val res = app.engineManager.downloadModel(model, app.storageManager) { progress ->
                val latest = modelDao.getById(model.id) ?: model
                modelDao.update(latest.copy(status = "DOWNLOADING", downloadProgress = progress))
            }
            res.onSuccess { effectiveSlug ->
                val downloadedDir = File(app.storageManager.modelsDir, effectiveSlug)
                val actualSize = DeviceReadinessInspector.directorySize(downloadedDir)
                val latest = modelDao.getById(model.id) ?: model
                modelDao.update(
                    latest.copy(
                        slug = effectiveSlug,
                        status = "READY",
                        localPath = if (downloadedDir.exists()) downloadedDir.absolutePath else latest.localPath,
                        fileSizeBytes = if (actualSize > 0L) actualSize else latest.fileSizeBytes,
                        downloadProgress = 1f,
                        installedSha = latest.remoteSha ?: latest.installedSha,
                        hasUpdateAvailable = false
                    )
                )
                _statusBanner.value = "${model.displayName} downloaded and ready locally."
                refreshStorageAndDiskExplorer()
            }.onFailure { err ->
                val latest = modelDao.getById(model.id) ?: model
                modelDao.update(latest.copy(status = "ERROR", downloadProgress = 0f))
                _statusBanner.value = "Download failed for ${model.displayName}: ${err.message}"
            }
        }
    }

    fun addAndDownloadCustomHfRepo(
        repoId: String,
        displayName: String,
        estimatedRamMb: Int
    ) {
        val cleanRepo = repoId.trim().removePrefix("https://huggingface.co/").trim('/')
        if (!cleanRepo.contains('/')) {
            _statusBanner.value = "Enter a valid HuggingFace repo like owner/model-name"
            return
        }
        val repoName = cleanRepo.substringAfterLast('/')
        val slug = repoName.lowercase(Locale.US).replace(Regex("[^a-z0-9._-]"), "-")
        val title = displayName.trim().ifBlank { repoName }
        val newModel = LocalModelEntity(
            id = "hf_$slug",
            displayName = title,
            slug = slug,
            hfRepoId = cleanRepo,
            description = "Custom HuggingFace repository ($cleanRepo).",
            sourceType = "HUGGINGFACE",
            category = if (title.contains("vision", true) || title.contains("vlm", true)) "VISION" else "LLM",
            fileSizeBytes = 0L,
            quantization = "Hub",
            paramCountLabel = "Custom",
            estimatedRamMb = estimatedRamMb.coerceIn(128, 8192),
            supportsVision = title.contains("vision", true),
            supportsTools = true,
            isLowRamSafe = estimatedRamMb <= 1024,
            status = "REMOTE"
        )
        viewModelScope.launch {
            modelDao.upsert(newModel)
            downloadOrUpdateModel(newModel)
        }
    }

    fun requestLoadModel(model: LocalModelEntity) {
        val profile = DeviceReadinessInspector.inspect(app)
        _deviceProfile.value = profile
        if (model.estimatedRamMb > profile.recommendedMaxModelRamMb) {
            _pendingLowRamWarningModel.value = model
        } else {
            loadModelConfirmed(model)
        }
    }

    fun dismissLowRamWarning() {
        _pendingLowRamWarningModel.value = null
    }

    fun loadModelConfirmed(model: LocalModelEntity) {
        _pendingLowRamWarningModel.value = null
        viewModelScope.launch {
            val res = app.engineManager.loadModel(model, tuningConfig.value, _deviceProfile.value)
            res.onSuccess {
                tuningRepo.updateTuning { it.copy(activeModelId = model.id) }
                modelDao.update(model.copy(lastUsedAt = System.currentTimeMillis()))
                _statusBanner.value = "Loaded ${model.displayName} into local memory."
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Failed to load ${model.displayName}"
            }
        }
    }

    fun unloadActiveModel() {
        viewModelScope.launch {
            app.engineManager.unloadCurrentModel()
            _statusBanner.value = "Model unloaded from RAM."
            refreshStorageAndDiskExplorer()
        }
    }

    fun archiveModel(model: LocalModelEntity) {
        viewModelScope.launch {
            if ((engineState.value as? ActiveEngineState.Ready)?.model?.id == model.id) {
                app.engineManager.unloadCurrentModel()
            }
            val result = app.storageManager.archiveModel(model)
            result.onSuccess { (archivedModel, reclaimedBytes) ->
                modelDao.update(archivedModel)
                tuningRepo.addReclaimedBytes(reclaimedBytes)
                val reclaimedText = DeviceReadinessInspector.formatBytes(reclaimedBytes)
                _statusBanner.value = "Archived ${model.displayName} · Reclaimed $reclaimedText"
                refreshStorageAndDiskExplorer()
            }.onFailure { err ->
                _statusBanner.value = "Archive failed: ${err.message}"
            }
        }
    }

    fun restoreArchivedModel(model: LocalModelEntity) {
        viewModelScope.launch {
            val result = app.storageManager.restoreArchivedModel(model)
            result.onSuccess { restored ->
                modelDao.update(restored)
                _statusBanner.value = "Restored ${model.displayName} from archive."
                refreshStorageAndDiskExplorer()
            }.onFailure { err ->
                _statusBanner.value = "Restore failed: ${err.message}"
            }
        }
    }

    fun deleteModel(model: LocalModelEntity) {
        viewModelScope.launch {
            if ((engineState.value as? ActiveEngineState.Ready)?.model?.id == model.id) {
                app.engineManager.unloadCurrentModel()
            }
            val reclaimed = app.storageManager.deleteModelFiles(model)
            if (model.sourceType == "LOCAL_IMPORT" || model.id.startsWith("hf_")) {
                modelDao.deleteById(model.id)
            } else {
                modelDao.update(
                    model.copy(
                        status = "REMOTE",
                        localPath = null,
                        archivePath = null,
                        archivedSizeBytes = 0L,
                        downloadProgress = 0f,
                        hasUpdateAvailable = false
                    )
                )
            }
            tuningRepo.addReclaimedBytes(reclaimed)
            _statusBanner.value = "Deleted ${model.displayName} · Reclaimed ${DeviceReadinessInspector.formatBytes(reclaimed)}"
            refreshStorageAndDiskExplorer()
        }
    }

    fun importSafFile(uri: Uri) {
        viewModelScope.launch {
            val res = app.storageManager.importLocalModelFile(uri)
            res.onSuccess { imported ->
                modelDao.upsert(imported)
                _statusBanner.value = "Imported ${imported.displayName} (${DeviceReadinessInspector.formatBytes(imported.fileSizeBytes)})"
                refreshStorageAndDiskExplorer()
            }.onFailure { err ->
                _statusBanner.value = "Import failed: ${err.message}"
            }
        }
    }

    fun linkSafFolder(uri: Uri) {
        viewModelScope.launch {
            val folder = app.storageManager.persistFolderPermission(uri)
            if (folder != null) {
                folderDao.upsert(folder)
                _statusBanner.value = "Linked external folder: ${folder.displayName}"
                refreshStorageAndDiskExplorer()
            } else {
                _statusBanner.value = "Could not persist folder access."
            }
        }
    }

    fun unlinkFolder(uri: String) {
        viewModelScope.launch {
            folderDao.deleteByUri(uri)
            refreshStorageAndDiskExplorer()
        }
    }

    fun registerDiskEntry(entry: LocalDiskEntry) {
        viewModelScope.launch {
            val res = app.storageManager.importFromDiskEntry(entry)
            res.onSuccess { model ->
                modelDao.upsert(model)
                _statusBanner.value = "Registered ${model.displayName} into library."
                refreshStorageAndDiskExplorer()
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Unable to register file."
            }
        }
    }

    fun deleteRawDiskEntry(entry: LocalDiskEntry) {
        viewModelScope.launch {
            val reclaimed = app.storageManager.deleteRawDiskEntry(entry)
            entry.linkedModelId?.let { linkedId ->
                modelDao.getById(linkedId)?.let { linked ->
                    if (linked.sourceType == "LOCAL_IMPORT") {
                        modelDao.deleteById(linkedId)
                    } else {
                        modelDao.update(linked.copy(status = "REMOTE", localPath = null, archivePath = null))
                    }
                }
            }
            tuningRepo.addReclaimedBytes(reclaimed)
            _statusBanner.value = "Removed ${entry.name} · Reclaimed ${DeviceReadinessInspector.formatBytes(reclaimed)}"
            refreshStorageAndDiskExplorer()
        }
    }

    fun runBenchmark(model: LocalModelEntity) {
        if (_runningBenchmarkModelId.value != null) return
        viewModelScope.launch {
            _runningBenchmarkModelId.value = model.id
            val profile = DeviceReadinessInspector.inspect(app)
            val res = app.engineManager.runBenchmark(model, tuningConfig.value, profile)
            res.onSuccess { bench ->
                benchmarkDao.insert(bench)
                _statusBanner.value = "Benchmark complete: ${String.format("%.1f", bench.tokensPerSec)} tok/s · ${bench.ttftMs}ms TTFT"
            }.onFailure { err ->
                _statusBanner.value = "Benchmark failed: ${err.message}"
            }
            _runningBenchmarkModelId.value = null
        }
    }

    fun deleteBenchmark(id: Long) {
        viewModelScope.launch { benchmarkDao.deleteById(id) }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    companion object {
        fun factory(app: SaguaroApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ModelDashboardViewModel(app) as T
                }
            }
    }
}
