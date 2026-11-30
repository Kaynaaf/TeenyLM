package com.example.runtime

import android.content.Context
import android.os.Debug
import com.cactus.CactusCompletionParams
import com.cactus.CactusContextInitializer
import com.cactus.CactusInitParams
import com.cactus.CactusLM
import com.cactus.CactusSTT
import com.cactus.ChatMessage
import com.cactus.models.CactusTool
import com.cactus.services.CactusConfig
import com.example.data.local.BenchmarkResultEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.InferenceTuningConfig
import com.example.data.local.LocalModelEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

data class CactusRemoteModel(
    val slug: String,
    val name: String,
    val downloadUrl: String,
    val sizeMb: Int,
    val quantization: Int,
    val supportsToolCalling: Boolean,
    val supportsVision: Boolean,
    val isDownloaded: Boolean
)

data class CactusRemoteVoice(
    val slug: String,
    val downloadUrl: String,
    val sizeMb: Int,
    val fileName: String
)

sealed interface ActiveEngineState {
    data object Unloaded : ActiveEngineState
    data class Initializing(val modelName: String) : ActiveEngineState
    data class Ready(
        val model: LocalModelEntity,
        val effectiveContextSize: Int,
        val safeModeCapped: Boolean
    ) : ActiveEngineState
    data class Generating(
        val model: LocalModelEntity,
        val partialText: String,
        val liveTps: Double,
        val elapsedMs: Long
    ) : ActiveEngineState
    data class Error(val message: String) : ActiveEngineState
}

data class CompletionMetrics(
    val text: String,
    val tokensPerSec: Double,
    val ttftMs: Long,
    val tokenCount: Int,
    val toolCallsRaw: List<Pair<String, String>> = emptyList()
)

class CactusEngineManager(private val context: Context) {

    private val _engineState = MutableStateFlow<ActiveEngineState>(ActiveEngineState.Unloaded)
    val engineState: StateFlow<ActiveEngineState> = _engineState.asStateFlow()

    private var activeLm: CactusLM? = null
    private var activeModel: LocalModelEntity? = null
    private var activeStt: CactusSTT? = null
    @Volatile
    private var sdkInitialized = false

    fun initializeContextSafely(): Result<Unit> {
        return runCatching {
            CactusConfig.isTelemetryEnabled = false
            if (!sdkInitialized) {
                CactusContextInitializer.initialize(context.applicationContext)
                sdkInitialized = true
            }
        }
    }

    suspend fun fetchLiveCatalog(): Result<Pair<List<CactusRemoteModel>, List<CactusRemoteVoice>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                initializeContextSafely().getOrThrow()
                val lmModels = runCatching { CactusLM().getModels() }.getOrDefault(emptyList()).map { m ->
                    CactusRemoteModel(
                        slug = m.slug,
                        name = m.name,
                        downloadUrl = m.download_url,
                        sizeMb = m.size_mb,
                        quantization = m.quantization,
                        supportsToolCalling = m.supports_tool_calling,
                        supportsVision = m.supports_vision,
                        isDownloaded = m.isDownloaded
                    )
                }
                val voiceModels = runCatching { CactusSTT().getVoiceModels() }.getOrDefault(emptyList()).map { v ->
                    CactusRemoteVoice(
                        slug = v.slug,
                        downloadUrl = v.download_url,
                        sizeMb = v.size_mb,
                        fileName = v.file_name
                    )
                }
                lmModels to voiceModels
            }
        }

    suspend fun downloadModel(
        model: LocalModelEntity,
        storageManager: ModelStorageManager,
        onProgress: suspend (Float) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            initializeContextSafely().getOrThrow()
            onProgress(0.08f)

            val liveCatalog = fetchLiveCatalog().getOrNull()
            val normalizedTarget = normalizeSlug(model.slug)
            val normalizedName = normalizeSlug(model.displayName)

            val matchedVoice = if (model.category == "STT") {
                liveCatalog?.second?.firstOrNull { vm ->
                    normalizeSlug(vm.slug) == normalizedTarget ||
                        normalizeSlug(vm.slug).contains(normalizedTarget) ||
                        normalizedTarget.contains(normalizeSlug(vm.slug))
                }
            } else null

            val matchedLm = if (model.category != "STT") {
                liveCatalog?.first?.firstOrNull { cm ->
                    normalizeSlug(cm.slug) == normalizedTarget ||
                        normalizeSlug(cm.name) == normalizedName ||
                        normalizeSlug(cm.slug).contains(normalizedTarget) ||
                        normalizedTarget.contains(normalizeSlug(cm.slug))
                }
            } else null

            val effectiveSlug = matchedVoice?.slug ?: matchedLm?.slug ?: model.slug
            val resolvedUrl = matchedVoice?.downloadUrl ?: matchedLm?.downloadUrl ?: model.downloadUrl

            // 1. Attempt Cactus SDK download with verified live slug
            var sdkSuccess = false
            runCatching {
                if (model.category == "STT") {
                    CactusSTT().downloadModel(effectiveSlug)
                } else {
                    CactusLM().downloadModel(effectiveSlug)
                }
            }.onSuccess {
                val destDir = File(storageManager.modelsDir, effectiveSlug)
                if (destDir.exists() && DeviceReadinessInspector.directorySize(destDir) > 1024L) {
                    sdkSuccess = true
                }
            }

            if (sdkSuccess) {
                onProgress(1f)
                return@runCatching effectiveSlug
            }

            // 2. Fallback: resilient OkHttp direct URL or HuggingFace Hub file streaming
            onProgress(0.14f)
            storageManager.downloadModelDirect(
                slug = effectiveSlug,
                directUrl = resolvedUrl,
                hfRepoId = model.hfRepoId,
                onProgress = onProgress
            ).getOrThrow()

            effectiveSlug
        }
    }

    private fun normalizeSlug(input: String): String {
        return input.lowercase().replace(Regex("[^a-z0-9]"), "")
    }

    suspend fun loadModel(
        model: LocalModelEntity,
        tuning: InferenceTuningConfig,
        deviceProfile: DeviceReadinessProfile
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            initializeContextSafely().getOrThrow()
            if (!deviceProfile.supportsArm64) {
                error("Native edge weights require an arm64-v8a CPU (detected ${deviceProfile.primaryAbi}).")
            }
            unloadCurrentModel()

            _engineState.value = ActiveEngineState.Initializing(model.displayName)

            val shouldCapContext = tuning.lowRamSafeMode || deviceProfile.isLowRamHardware
            val effectiveContext = if (shouldCapContext) {
                tuning.contextSize.coerceAtMost(1024)
            } else {
                tuning.contextSize
            }

            if (model.category == "STT") {
                val stt = CactusSTT()
                stt.initializeModel(CactusInitParams(model = model.slug, contextSize = effectiveContext))
                activeStt = stt
                activeModel = model
                _engineState.value = ActiveEngineState.Ready(
                    model = model,
                    effectiveContextSize = effectiveContext,
                    safeModeCapped = effectiveContext < tuning.contextSize
                )
            } else {
                val lm = CactusLM()
                val modelIdentifier = resolveModelIdentifier(model)
                lm.initializeModel(
                    CactusInitParams(
                        model = modelIdentifier,
                        contextSize = effectiveContext
                    )
                )
                activeLm = lm
                activeModel = model
                _engineState.value = ActiveEngineState.Ready(
                    model = model,
                    effectiveContextSize = effectiveContext,
                    safeModeCapped = effectiveContext < tuning.contextSize
                )
            }
        }.onFailure { err ->
            _engineState.value = ActiveEngineState.Error(
                friendlyErrorMessage(err, model.displayName)
            )
        }
    }

    private fun resolveModelIdentifier(model: LocalModelEntity): String {
        val cactusModelsRoot = File(context.filesDir, "models")
        val path = model.localPath
        if (model.sourceType == "LOCAL_IMPORT" && !path.isNullOrBlank()) {
            val file = File(path)
            val rootPath = cactusModelsRoot.absolutePath
            if (file.absolutePath.startsWith(rootPath + File.separator)) {
                return file.relativeTo(cactusModelsRoot).path
            }
            return file.name
        }
        return model.slug
    }

    private fun friendlyErrorMessage(err: Throwable, modelName: String): String {
        return when (err) {
            is UnsatisfiedLinkError ->
                "Native Cactus runtime unavailable on this CPU ABI (${err.message ?: "arm64-v8a required"})."
            else -> err.message ?: "Failed to initialize $modelName on this device."
        }
    }

    suspend fun unloadCurrentModel() = withContext(Dispatchers.IO) {
        runCatching { activeLm?.unload() }
        activeLm = null
        activeStt = null
        activeModel = null
        _engineState.value = ActiveEngineState.Unloaded
    }

    suspend fun handleTrimMemory() {
        val current = activeModel
        if (current != null && _engineState.value !is ActiveEngineState.Generating) {
            unloadCurrentModel()
        }
    }

    suspend fun generateChatCompletion(
        history: List<ChatMessageEntity>,
        userPrompt: String,
        imagePath: String?,
        tuning: InferenceTuningConfig,
        tools: List<CactusTool> = emptyList(),
        onStreamUpdate: (String, Double) -> Unit
    ): Result<CompletionMetrics> = withContext(Dispatchers.IO) {
        val lm = activeLm ?: return@withContext Result.failure(
            IllegalStateException("No language model is currently loaded.")
        )
        val model = activeModel ?: return@withContext Result.failure(
            IllegalStateException("Active model metadata unavailable.")
        )

        runCatching {
            val startTime = System.currentTimeMillis()
            var firstTokenTime: Long? = null
            val accumulated = StringBuilder()
            var tokenCount = 0

            val messages = buildList {
                if (tuning.systemPrompt.isNotBlank()) {
                    add(ChatMessage(role = "system", content = tuning.systemPrompt))
                }
                history.takeLast(10).forEach { msg ->
                    add(ChatMessage(role = msg.role, content = msg.content))
                }
                val imagesList = if (!imagePath.isNullOrBlank() && model.supportsVision) {
                    listOf(imagePath)
                } else {
                    emptyList()
                }
                add(ChatMessage(role = "user", content = userPrompt, images = imagesList))
            }

            val params = CactusCompletionParams(
                temperature = tuning.temperature.toDouble(),
                topK = tuning.topK,
                topP = tuning.topP.toDouble(),
                maxTokens = tuning.maxTokens,
                stopSequences = StreamOutputParser.STOP_SEQUENCES,
                tools = tools
            )

            val result = lm.generateCompletion(
                messages = messages,
                params = params,
                onToken = { token, _ ->
                    val now = System.currentTimeMillis()
                    if (firstTokenTime == null) firstTokenTime = now
                    accumulated.append(token)
                    tokenCount++
                    val elapsedSec = ((now - startTime).coerceAtLeast(1L)) / 1000.0
                    val liveTps = tokenCount / elapsedSec
                    val sanitizedNow = StreamOutputParser.sanitizeTokens(
                        accumulated.toString(),
                        isStreaming = true
                    )
                    _engineState.value = ActiveEngineState.Generating(
                        model = model,
                        partialText = sanitizedNow,
                        liveTps = liveTps,
                        elapsedMs = now - startTime
                    )
                    onStreamUpdate(sanitizedNow, liveTps)
                }
            )

            val totalMs = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
            val rawFinal = result?.response?.takeIf { it.isNotBlank() } ?: accumulated.toString()
            val finalText = StreamOutputParser.sanitizeTokens(rawFinal, isStreaming = false)
            val ttft = result?.timeToFirstTokenMs?.toLong()
                ?: ((firstTokenTime ?: (startTime + totalMs)) - startTime)
            val tps = result?.tokensPerSecond ?: (tokenCount / (totalMs / 1000.0))
            val count = result?.decodeTokens ?: tokenCount

            val mappedToolCalls = result?.toolCalls.orEmpty().map { call ->
                call.name to call.arguments.toString()
            }

            _engineState.value = ActiveEngineState.Ready(
                model = model,
                effectiveContextSize = tuning.contextSize,
                safeModeCapped = tuning.lowRamSafeMode
            )

            CompletionMetrics(
                text = finalText,
                tokensPerSec = tps,
                ttftMs = ttft,
                tokenCount = count,
                toolCallsRaw = mappedToolCalls
            )
        }.onFailure { err ->
            val currentModel = activeModel
            if (currentModel != null) {
                _engineState.value = ActiveEngineState.Ready(
                    model = currentModel,
                    effectiveContextSize = tuning.contextSize,
                    safeModeCapped = tuning.lowRamSafeMode
                )
            } else {
                _engineState.value = ActiveEngineState.Error(err.message ?: "Generation error")
            }
        }
    }

    suspend fun transcribeAudioFile(
        wavPath: String,
        sttSlug: String = "whisper-tiny"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            initializeContextSafely().getOrThrow()
            val stt = activeStt ?: CactusSTT().also {
                val effectiveSlug = runCatching {
                    val voices = it.getVoiceModels()
                    voices.firstOrNull { vm ->
                        vm.slug.equals(sttSlug, ignoreCase = true) || vm.slug.contains("whisper", ignoreCase = true)
                    }?.slug ?: sttSlug
                }.getOrDefault(sttSlug)
                it.downloadModel(effectiveSlug)
                it.initializeModel(CactusInitParams(model = effectiveSlug))
                activeStt = it
            }
            val result = stt.transcribe(filePath = wavPath)
            if (result != null && result.success && !result.text.isNullOrBlank()) {
                StreamOutputParser.sanitizeTokens(result.text!!, isStreaming = false)
            } else {
                error("Local transcription returned empty audio output.")
            }
        }
    }

    suspend fun runBenchmark(
        model: LocalModelEntity,
        tuning: InferenceTuningConfig,
        deviceProfile: DeviceReadinessProfile
    ): Result<BenchmarkResultEntity> = withContext(Dispatchers.IO) {
        runCatching {
            if (activeModel?.id != model.id) {
                loadModel(model, tuning, deviceProfile).getOrThrow()
            }
            val lm = activeLm ?: error("Benchmark requires an active language model.")
            val beforeHeapMb = (Debug.getNativeHeapAllocatedSize() / (1024L * 1024L)).toInt()
            val start = System.currentTimeMillis()
            var ttft = 0L
            var streamedTokens = 0

            val res = lm.generateCompletion(
                messages = listOf(
                    ChatMessage(
                        role = "user",
                        content = "Summarize three benefits of running quantized AI models locally on Android devices in 60 words."
                    )
                ),
                params = CactusCompletionParams(
                    maxTokens = 128,
                    temperature = 0.2,
                    topK = 20,
                    stopSequences = StreamOutputParser.STOP_SEQUENCES
                ),
                onToken = { _, _ ->
                    if (ttft == 0L) ttft = System.currentTimeMillis() - start
                    streamedTokens++
                }
            )

            val totalMs = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val afterHeapMb = (Debug.getNativeHeapAllocatedSize() / (1024L * 1024L)).toInt()
            val effectiveTokens = res?.decodeTokens?.takeIf { it > 0 } ?: streamedTokens.coerceAtLeast(1)
            val effectiveTps = res?.tokensPerSecond?.takeIf { it > 0.0 } ?: (effectiveTokens / (totalMs / 1000.0))
            val effectiveTtft = res?.timeToFirstTokenMs?.toLong()?.takeIf { it > 0L } ?: ttft

            BenchmarkResultEntity(
                modelId = model.id,
                modelName = model.displayName,
                promptProfile = "Standard 128-tok Edge Suite",
                ttftMs = effectiveTtft,
                tokensPerSec = effectiveTps,
                totalTokens = effectiveTokens,
                totalDurationMs = totalMs,
                contextSize = if (tuning.lowRamSafeMode || deviceProfile.isLowRamHardware) {
                    tuning.contextSize.coerceAtMost(1024)
                } else {
                    tuning.contextSize
                },
                peakRamMb = maxOf(beforeHeapMb, afterHeapMb)
            )
        }
    }
}
