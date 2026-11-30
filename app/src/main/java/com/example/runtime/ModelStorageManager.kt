package com.example.runtime

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.LinkedFolderEntity
import com.example.data.local.LocalModelEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class DiskLocationType {
    APP_MODELS,
    APP_ARCHIVE,
    EXTERNAL_SAF
}

data class LocalDiskEntry(
    val id: String,
    val name: String,
    val pathOrUri: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val locationType: DiskLocationType,
    val formatTag: String,
    val isArchive: Boolean,
    val linkedModelId: String? = null
)

data class StorageBreakdown(
    val activeWeightsBytes: Long,
    val archivedWeightsBytes: Long,
    val externalLinkedBytes: Long,
    val freeDeviceBytes: Long
)

data class UpdateCheckSummary(
    val checkedCount: Int,
    val updatesFound: Int,
    val failedCount: Int,
    val details: String
)

@Serializable
private data class HfModelApiResponse(
    val id: String = "",
    val sha: String? = null,
    val lastModified: String? = null
)

@Serializable
private data class HfTreeEntry(
    val type: String = "",
    val path: String = "",
    val size: Long = 0L
)

class ModelStorageManager(private val context: Context) {

    val modelsDir: File = File(context.filesDir, "models").apply { mkdirs() }
    val archiveDir: File = File(context.filesDir, "cactus_archive").apply { mkdirs() }
    val createdFilesDir: File = File(context.filesDir, "created_files").apply { mkdirs() }

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val supportedExtensions = setOf("gguf", "bin", "cactus", "safetensors", "onnx", "zip", "model")

    fun saveCreatedFile(filename: String, content: String): CreatedFileArtifact {
        val rawName = filename.substringAfterLast('/').substringAfterLast('\\').trim()
        val safeName = rawName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank {
            "teenylm_${System.currentTimeMillis()}.txt"
        }
        val outFile = File(createdFilesDir, safeName)
        outFile.writeText(content, Charsets.UTF_8)
        val ext = safeName.substringAfterLast('.', "").lowercase(Locale.US)
        val preview = content.trim().take(240)
        return CreatedFileArtifact(
            filename = safeName,
            localPath = outFile.absolutePath,
            sizeBytes = outFile.length(),
            language = ext,
            preview = preview
        )
    }

    suspend fun downloadModelDirect(
        slug: String,
        directUrl: String?,
        hfRepoId: String,
        onProgress: suspend (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val targetDir = File(modelsDir, slug)
        runCatching {
            // 1. Try direct archive/file URL from Cactus catalog if provided
            if (!directUrl.isNullOrBlank()) {
                val urlResult = downloadFromDirectUrl(slug, directUrl, targetDir, onProgress)
                if (urlResult.isSuccess && DeviceReadinessInspector.directorySize(targetDir) > 1024L) {
                    onProgress(1f)
                    return@runCatching targetDir
                }
            }

            // 2. Fallback: stream files directly from HuggingFace Hub repo tree
            require(hfRepoId.isNotBlank()) {
                "No direct download URL or HuggingFace repository configured for $slug."
            }

            val treeUrl = "https://huggingface.co/api/models/$hfRepoId/tree/main"
            val treeReq = Request.Builder()
                .url(treeUrl)
                .header("Accept", "application/json")
                .get()
                .build()

            val entries: List<HfTreeEntry> = httpClient.newCall(treeReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("HuggingFace Hub returned HTTP ${resp.code} for $hfRepoId")
                }
                val body = resp.body?.string().orEmpty()
                json.decodeFromString<List<HfTreeEntry>>(body)
            }

            val fileEntries = selectDownloadableHfFiles(entries)
            require(fileEntries.isNotEmpty()) {
                "No downloadable model weights found in HuggingFace repo $hfRepoId."
            }

            if (targetDir.exists()) {
                targetDir.deleteRecursively()
            }
            targetDir.mkdirs()

            val totalBytes = fileEntries.sumOf { it.size.coerceAtLeast(1L) }.coerceAtLeast(1L)
            var downloadedSoFar = 0L

            fileEntries.forEach { entry ->
                val resolvedUrl = "https://huggingface.co/$hfRepoId/resolve/main/${entry.path}?download=true"
                val destFile = File(targetDir, entry.path)
                if (!destFile.canonicalPath.startsWith(targetDir.canonicalPath)) {
                    throw SecurityException("Invalid repo path ${entry.path}")
                }
                destFile.parentFile?.mkdirs()

                val fileReq = Request.Builder().url(resolvedUrl).get().build()
                httpClient.newCall(fileReq).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("Failed downloading ${entry.path} (HTTP ${resp.code})")
                    }
                    val body = resp.body ?: error("Empty response body for ${entry.path}")
                    body.byteStream().use { input ->
                        FileOutputStream(destFile).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var read: Int
                            var lastReportTime = 0L
                            while (input.read(buffer).also { read = it } != -1) {
                                output.write(buffer, 0, read)
                                downloadedSoFar += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportTime >= 150L) {
                                    lastReportTime = now
                                    val fraction = (downloadedSoFar.toFloat() / totalBytes.toFloat()).coerceIn(0.05f, 0.98f)
                                    onProgress(fraction)
                                }
                            }
                            output.flush()
                        }
                    }
                }
            }

            val finalSize = DeviceReadinessInspector.directorySize(targetDir)
            require(finalSize > 1024L) { "Downloaded model directory is empty." }
            onProgress(1f)
            targetDir
        }.onFailure {
            if (targetDir.exists() && DeviceReadinessInspector.directorySize(targetDir) <= 1024L) {
                targetDir.deleteRecursively()
            }
        }
    }

    private suspend fun downloadFromDirectUrl(
        slug: String,
        directUrl: String,
        targetDir: File,
        onProgress: suspend (Float) -> Unit
    ): Result<File> = runCatching {
        val tempFile = File(context.cacheDir, "dl_${slug}_${System.currentTimeMillis()}.tmp")
        try {
            val req = Request.Builder().url(directUrl).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code} from direct model URL")
                val body = resp.body ?: error("Empty response body from $directUrl")
                val contentLength = body.contentLength()
                var bytesReadTotal = 0L
                var lastReport = 0L
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            bytesReadTotal += read
                            val now = System.currentTimeMillis()
                            if (now - lastReport >= 150L) {
                                lastReport = now
                                val frac = if (contentLength > 0L) {
                                    (bytesReadTotal.toFloat() / contentLength.toFloat()).coerceIn(0.05f, 0.88f)
                                } else {
                                    0.45f
                                }
                                onProgress(frac)
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (targetDir.exists()) targetDir.deleteRecursively()
            targetDir.mkdirs()

            if (isZipArchive(tempFile) || directUrl.substringBefore('?').endsWith(".zip", ignoreCase = true)) {
                onProgress(0.90f)
                ZipInputStream(BufferedInputStream(FileInputStream(tempFile))).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val outFile = File(targetDir, entry.name)
                        if (!outFile.canonicalPath.startsWith(targetDir.canonicalPath)) {
                            throw SecurityException("Invalid zip entry path: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { zis.copyTo(it) }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } else {
                val urlName = directUrl.substringBefore('?').substringAfterLast('/').ifBlank { "$slug.bin" }
                val dest = File(targetDir, urlName)
                tempFile.copyTo(dest, overwrite = true)
            }
            targetDir
        } finally {
            tempFile.delete()
        }
    }

    private fun isZipArchive(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return runCatching {
            FileInputStream(file).use { fis ->
                val header = ByteArray(4)
                fis.read(header) == 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        }.getOrDefault(false)
    }

    private fun selectDownloadableHfFiles(entries: List<HfTreeEntry>): List<HfTreeEntry> {
        val files = entries.filter { it.type == "file" && it.path.isNotBlank() }
        val nonDocFiles = files.filter { entry ->
            val lower = entry.path.lowercase(Locale.US)
            !lower.startsWith(".") &&
                lower != "readme.md" &&
                lower != "license" &&
                !lower.endsWith(".md") &&
                !lower.endsWith(".png") &&
                !lower.endsWith(".jpg")
        }

        // If a repo exposes multiple standalone .gguf quantizations, pick the compact Q4/INT4 variant + config files
        val ggufFiles = nonDocFiles.filter { it.path.endsWith(".gguf", ignoreCase = true) }
        if (ggufFiles.size > 1) {
            val preferredGguf = ggufFiles.firstOrNull {
                val u = it.path.uppercase(Locale.US)
                "Q4_K_M" in u || "Q4_0" in u || "INT4" in u
            } ?: ggufFiles.minByOrNull { it.size }
            val supportFiles = nonDocFiles.filter { !it.path.endsWith(".gguf", ignoreCase = true) && it.size <= 32_000_000L }
            return listOfNotNull(preferredGguf) + supportFiles
        }
        return nonDocFiles
    }

    suspend fun scanDiskEntries(
        knownModels: List<LocalModelEntity>,
        linkedFolders: List<LinkedFolderEntity>
    ): List<LocalDiskEntry> = withContext(Dispatchers.IO) {
        val entries = mutableListOf<LocalDiskEntry>()

        modelsDir.listFiles()?.forEach { file ->
            val size = if (file.isDirectory) DeviceReadinessInspector.directorySize(file) else file.length()
            val linked = knownModels.firstOrNull {
                it.localPath == file.absolutePath || it.slug == file.name
            }
            entries.add(
                LocalDiskEntry(
                    id = "app_${file.absolutePath}",
                    name = file.name,
                    pathOrUri = file.absolutePath,
                    sizeBytes = size,
                    lastModified = file.lastModified(),
                    locationType = DiskLocationType.APP_MODELS,
                    formatTag = if (file.isDirectory) "BUNDLE" else file.extension.uppercase().ifEmpty { "WEIGHTS" },
                    isArchive = false,
                    linkedModelId = linked?.id
                )
            )
        }

        archiveDir.listFiles()?.forEach { file ->
            val linked = knownModels.firstOrNull { it.archivePath == file.absolutePath }
            entries.add(
                LocalDiskEntry(
                    id = "arch_${file.absolutePath}",
                    name = file.name,
                    pathOrUri = file.absolutePath,
                    sizeBytes = file.length(),
                    lastModified = file.lastModified(),
                    locationType = DiskLocationType.APP_ARCHIVE,
                    formatTag = "ZIP ARCHIVE",
                    isArchive = true,
                    linkedModelId = linked?.id
                )
            )
        }

        linkedFolders.forEach { folder ->
            runCatching {
                val treeUri = Uri.parse(folder.uri)
                val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
                rootDoc?.listFiles()?.forEach { doc ->
                    val name = doc.name ?: return@forEach
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (doc.isDirectory || ext in supportedExtensions) {
                        val linked = knownModels.firstOrNull { it.localPath == doc.uri.toString() }
                        entries.add(
                            LocalDiskEntry(
                                id = "saf_${doc.uri}",
                                name = name,
                                pathOrUri = doc.uri.toString(),
                                sizeBytes = doc.length(),
                                lastModified = doc.lastModified(),
                                locationType = DiskLocationType.EXTERNAL_SAF,
                                formatTag = if (doc.isDirectory) "SAF DIR" else ext.uppercase().ifEmpty { "SAF FILE" },
                                isArchive = ext == "zip",
                                linkedModelId = linked?.id
                            )
                        )
                    }
                }
            }
        }

        entries.sortedWith(compareBy<LocalDiskEntry> { it.locationType }.thenByDescending { it.lastModified })
    }

    suspend fun computeStorageBreakdown(
        diskEntries: List<LocalDiskEntry>
    ): StorageBreakdown = withContext(Dispatchers.IO) {
        val active = DeviceReadinessInspector.directorySize(modelsDir)
        val archived = DeviceReadinessInspector.directorySize(archiveDir)
        val external = diskEntries
            .filter { it.locationType == DiskLocationType.EXTERNAL_SAF }
            .sumOf { it.sizeBytes }
        val free = DeviceReadinessInspector.inspect(context).internalFreeBytes
        StorageBreakdown(
            activeWeightsBytes = active,
            archivedWeightsBytes = archived,
            externalLinkedBytes = external,
            freeDeviceBytes = free
        )
    }

    suspend fun importLocalModelFile(uri: Uri): Result<LocalModelEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveDisplayName(uri) ?: "local_model_${System.currentTimeMillis()}.gguf"
            val sanitizedName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val destFile = File(modelsDir, sanitizedName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            } ?: error("Unable to open selected model file.")

            val sizeBytes = destFile.length()
            val estRamMb = ((sizeBytes / (1024L * 1024L)) * 1.35f).toInt().coerceAtLeast(180)
            val id = "local_${UUID.randomUUID().toString().take(8)}"
            val cleanTitle = fileName.substringBeforeLast('.')
            LocalModelEntity(
                id = id,
                displayName = cleanTitle,
                slug = destFile.name,
                hfRepoId = "",
                description = "Imported locally from device storage ($fileName).",
                sourceType = "LOCAL_IMPORT",
                category = if (fileName.contains("vision", true) || fileName.contains("vlm", true)) "VISION" else "LLM",
                localPath = destFile.absolutePath,
                fileSizeBytes = sizeBytes,
                quantization = inferQuantization(fileName),
                paramCountLabel = "Local",
                estimatedRamMb = estRamMb,
                supportsVision = fileName.contains("vision", true) || fileName.contains("mirage", true),
                supportsTools = true,
                isLowRamSafe = estRamMb <= 1100,
                status = "READY",
                downloadProgress = 1f,
                lastUsedAt = System.currentTimeMillis()
            )
        }
    }

    suspend fun importFromDiskEntry(entry: LocalDiskEntry): Result<LocalModelEntity> = withContext(Dispatchers.IO) {
        if (entry.locationType == DiskLocationType.EXTERNAL_SAF) {
            importLocalModelFile(Uri.parse(entry.pathOrUri))
        } else {
            runCatching {
                val file = File(entry.pathOrUri)
                require(file.exists()) { "File not found on disk." }
                val id = "local_${UUID.randomUUID().toString().take(8)}"
                val estRamMb = ((entry.sizeBytes / (1024L * 1024L)) * 1.35f).toInt().coerceAtLeast(180)
                val relativeSlug = if (file.absolutePath.startsWith(modelsDir.absolutePath + File.separator)) {
                    file.relativeTo(modelsDir).path
                } else {
                    file.name
                }
                LocalModelEntity(
                    id = id,
                    displayName = entry.name.substringBeforeLast('.'),
                    slug = relativeSlug,
                    hfRepoId = "",
                    description = "Registered from app-private model storage.",
                    sourceType = "LOCAL_IMPORT",
                    category = "LLM",
                    localPath = file.absolutePath,
                    fileSizeBytes = entry.sizeBytes,
                    quantization = inferQuantization(entry.name),
                    paramCountLabel = "Local",
                    estimatedRamMb = estRamMb,
                    supportsVision = false,
                    supportsTools = true,
                    isLowRamSafe = estRamMb <= 1100,
                    status = "READY",
                    downloadProgress = 1f
                )
            }
        }
    }

    fun persistFolderPermission(uri: Uri): LinkedFolderEntity? {
        return runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
            val doc = DocumentFile.fromTreeUri(context, uri)
            LinkedFolderEntity(
                uri = uri.toString(),
                displayName = doc?.name ?: uri.lastPathSegment ?: "External Folder"
            )
        }.getOrNull()
    }

    suspend fun checkHuggingFaceUpdates(models: List<LocalModelEntity>): Pair<List<LocalModelEntity>, UpdateCheckSummary> =
        withContext(Dispatchers.IO) {
            var checked = 0
            var updatesFound = 0
            var failed = 0
            val now = System.currentTimeMillis()

            val updatedList = models.map { model ->
                if (model.hfRepoId.isBlank()) {
                    model
                } else {
                    checked++
                    val url = "https://huggingface.co/api/models/${model.hfRepoId}"
                    val request = Request.Builder().url(url).get().build()
                    val remoteSha = runCatching {
                        httpClient.newCall(request).execute().use { resp ->
                            if (!resp.isSuccessful) error("HTTP ${resp.code}")
                            val body = resp.body?.string().orEmpty()
                            json.decodeFromString(HfModelApiResponse.serializer(), body).sha
                        }
                    }.getOrNull()

                    if (remoteSha == null) {
                        failed++
                        model.copy(lastCheckedAt = now)
                    } else {
                        val hasUpdate = model.status == "READY" &&
                            !model.installedSha.isNullOrBlank() &&
                            model.installedSha != remoteSha
                        if (hasUpdate) updatesFound++
                        model.copy(
                            remoteSha = remoteSha,
                            hasUpdateAvailable = hasUpdate,
                            lastCheckedAt = now
                        )
                    }
                }
            }

            val summary = UpdateCheckSummary(
                checkedCount = checked,
                updatesFound = updatesFound,
                failedCount = failed,
                details = when {
                    checked == 0 -> "No HuggingFace repositories to check."
                    failed == checked -> "Offline or unreachable: could not reach HuggingFace Hub."
                    updatesFound > 0 -> "$updatesFound model update(s) available across $checked repositories."
                    else -> "All $checked model repositories checked and up to date."
                }
            )
            updatedList to summary
        }

    suspend fun archiveModel(model: LocalModelEntity): Result<Pair<LocalModelEntity, Long>> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = model.localPath?.let { File(it) }?.takeIf { it.exists() }
                ?: File(modelsDir, model.slug)

            val archiveFile = File(archiveDir, "${model.id}.zip")
            var originalSize = model.fileSizeBytes

            if (sourceFile.exists()) {
                originalSize = if (sourceFile.isDirectory) {
                    DeviceReadinessInspector.directorySize(sourceFile)
                } else {
                    sourceFile.length()
                }
                ZipOutputStream(BufferedOutputStream(FileOutputStream(archiveFile))).use { zos ->
                    if (sourceFile.isDirectory) {
                        sourceFile.walkTopDown().filter { it.isFile }.forEach { child ->
                            val rel = child.relativeTo(sourceFile).path
                            zos.putNextEntry(ZipEntry(rel))
                            BufferedInputStream(FileInputStream(child)).use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                    } else {
                        zos.putNextEntry(ZipEntry(sourceFile.name))
                        BufferedInputStream(FileInputStream(sourceFile)).use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
                sourceFile.deleteRecursively()
            } else {
                ZipOutputStream(BufferedOutputStream(FileOutputStream(archiveFile))).use { zos ->
                    zos.putNextEntry(ZipEntry("${model.id}.manifest.json"))
                    val manifest = """{"id":"${model.id}","slug":"${model.slug}","sha":"${model.installedSha ?: ""}"}"""
                    zos.write(manifest.toByteArray())
                    zos.closeEntry()
                }
            }

            val compressedSize = archiveFile.length()
            val reclaimed = (originalSize - compressedSize).coerceAtLeast(0L)
            val updated = model.copy(
                status = "ARCHIVED",
                localPath = null,
                archivePath = archiveFile.absolutePath,
                archivedSizeBytes = compressedSize
            )
            updated to reclaimed
        }
    }

    suspend fun restoreArchivedModel(model: LocalModelEntity): Result<LocalModelEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val archiveFile = model.archivePath?.let { File(it) } ?: File(archiveDir, "${model.id}.zip")
            require(archiveFile.exists()) { "Archived bundle missing on disk." }

            val targetFolderName = if (model.sourceType == "LOCAL_IMPORT") model.id else model.slug
            val targetDir = File(modelsDir, targetFolderName).apply { mkdirs() }
            var primaryRestoredFile: File? = null
            var restoredWeightFiles = 0

            ZipInputStream(BufferedInputStream(FileInputStream(archiveFile))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val outFile = File(targetDir, entry.name)
                    if (!outFile.canonicalPath.startsWith(targetDir.canonicalPath)) {
                        throw SecurityException("Invalid zip entry path")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { zis.copyTo(it) }
                        if (!entry.name.endsWith(".manifest.json")) {
                            restoredWeightFiles++
                            if (primaryRestoredFile == null) primaryRestoredFile = outFile
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            archiveFile.delete()

            if (restoredWeightFiles == 0 && model.sourceType != "LOCAL_IMPORT") {
                targetDir.deleteRecursively()
                return@runCatching model.copy(
                    status = "REMOTE",
                    localPath = null,
                    archivePath = null,
                    archivedSizeBytes = 0L,
                    downloadProgress = 0f
                )
            }

            val restoredPath = if (model.sourceType == "LOCAL_IMPORT") {
                primaryRestoredFile?.absolutePath ?: targetDir.absolutePath
            } else {
                targetDir.absolutePath
            }
            model.copy(
                status = "READY",
                localPath = restoredPath,
                archivePath = null,
                archivedSizeBytes = 0L,
                downloadProgress = 1f
            )
        }
    }

    suspend fun deleteModelFiles(model: LocalModelEntity): Long = withContext(Dispatchers.IO) {
        var reclaimed = 0L
        model.localPath?.let { path ->
            val f = File(path)
            if (f.exists()) {
                reclaimed += if (f.isDirectory) DeviceReadinessInspector.directorySize(f) else f.length()
                f.deleteRecursively()
            }
        }
        model.archivePath?.let { path ->
            val f = File(path)
            if (f.exists()) {
                reclaimed += f.length()
                f.delete()
            }
        }
        val slugDir = File(modelsDir, model.slug)
        if (slugDir.exists()) {
            reclaimed += DeviceReadinessInspector.directorySize(slugDir)
            slugDir.deleteRecursively()
        }
        val modelDir = File(modelsDir, model.id)
        if (modelDir.exists()) {
            reclaimed += DeviceReadinessInspector.directorySize(modelDir)
            modelDir.deleteRecursively()
        }
        if (reclaimed == 0L && (model.status == "READY" || model.status == "ARCHIVED")) {
            reclaimed = if (model.status == "ARCHIVED") model.archivedSizeBytes else model.fileSizeBytes
        }
        reclaimed
    }

    suspend fun deleteRawDiskEntry(entry: LocalDiskEntry): Long = withContext(Dispatchers.IO) {
        if (entry.locationType == DiskLocationType.EXTERNAL_SAF) {
            return@withContext 0L
        }
        val f = File(entry.pathOrUri)
        if (!f.exists()) return@withContext 0L
        val size = if (f.isDirectory) DeviceReadinessInspector.directorySize(f) else f.length()
        f.deleteRecursively()
        size
    }

    fun copyVisionImageToCache(uri: Uri): String? {
        return runCatching {
            val outFile = File(context.cacheDir, "vision_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            outFile.absolutePath
        }.getOrNull()
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    cursor.getString(nameIndex)
                } else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun inferQuantization(name: String): String {
        val upper = name.uppercase()
        return when {
            "Q4_K_M" in upper -> "Q4_K_M"
            "Q4_0" in upper -> "Q4_0"
            "Q8_0" in upper -> "Q8_0"
            "INT4" in upper -> "INT4"
            "2BIT" in upper -> "2-bit"
            else -> "GGUF"
        }
    }
}
