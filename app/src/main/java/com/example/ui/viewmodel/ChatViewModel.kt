package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.SaguaroApplication
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.InferenceTuningConfig
import com.example.data.local.LocalModelEntity
import com.example.data.local.PromptPresetEntity
import com.example.data.local.ToolDefinitionEntity
import com.example.runtime.ActiveEngineState
import com.example.runtime.CreatedFileArtifact
import com.example.runtime.DeviceReadinessInspector
import com.example.runtime.DeviceReadinessProfile
import com.example.runtime.LocalToolExecutor
import com.example.runtime.StreamOutputParser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class SavedToolTraceDto(
    val toolName: String,
    val argumentsJson: String,
    val resultJson: String,
    val executedLocallyMs: Long
)

data class ChatComposerState(
    val promptText: String = "",
    val attachedImageUri: String? = null,
    val attachedImageCachePath: String? = null,
    val isRecordingVoice: Boolean = false,
    val isTranscribingVoice: Boolean = false,
    val streamingText: String = "",
    val streamingThinking: String = "",
    val isThinking: Boolean = false,
    val thinkingStartedAtMs: Long = 0L,
    val creatingFileName: String? = null,
    val streamingTps: Double = 0.0,
    val statusNotice: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(private val app: SaguaroApplication) : ViewModel() {

    private val conversationDao = app.database.conversationDao()
    private val messageDao = app.database.chatMessageDao()
    private val modelDao = app.database.localModelDao()
    private val presetDao = app.database.promptPresetDao()
    private val toolDao = app.database.toolDefinitionDao()
    private val tuningRepo = app.tuningRepository

    private val json = Json { ignoreUnknownKeys = true }

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _composerState = MutableStateFlow(ChatComposerState())
    val composerState: StateFlow<ChatComposerState> = _composerState.asStateFlow()

    val conversations: StateFlow<List<ConversationEntity>> = conversationDao.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val messages: StateFlow<List<ChatMessageEntity>> = _activeConversationId.flatMapLatest { convId ->
        if (convId == null) flowOf(emptyList()) else messageDao.observeMessages(convId)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val readyModels: StateFlow<List<LocalModelEntity>> = modelDao.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val presets: StateFlow<List<PromptPresetEntity>> = presetDao.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val tools: StateFlow<List<ToolDefinitionEntity>> = toolDao.observeAll().stateIn(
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

    val voiceAmplitude: StateFlow<Float> = app.audioRecorder.amplitude

    private val _deviceProfile = MutableStateFlow(DeviceReadinessInspector.inspect(app))
    val deviceProfile: StateFlow<DeviceReadinessProfile> = _deviceProfile.asStateFlow()

    private var generationJob: Job? = null

    init {
        viewModelScope.launch {
            conversationDao.observeAll().collect { list ->
                if (_activeConversationId.value == null && list.isNotEmpty()) {
                    _activeConversationId.value = list.first().id
                }
            }
        }
    }

    fun updatePromptText(text: String) {
        _composerState.value = _composerState.value.copy(promptText = text)
    }

    fun selectConversation(id: String) {
        _activeConversationId.value = id
    }

    fun createNewConversation() {
        val newId = "conv_${UUID.randomUUID().toString().take(8)}"
        viewModelScope.launch {
            val tuning = tuningConfig.value
            conversationDao.upsert(
                ConversationEntity(
                    id = newId,
                    title = "New Chat",
                    modelId = tuning.activeModelId,
                    presetId = tuning.activePresetId
                )
            )
            _activeConversationId.value = newId
        }
    }

    fun pinConversation(id: String, pinned: Boolean) {
        viewModelScope.launch {
            conversationDao.setPinned(id, pinned)
        }
    }

    fun renameConversation(id: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            conversationDao.updateTitle(id, trimmed)
        }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            conversationDao.deleteById(id)
            if (_activeConversationId.value == id) {
                _activeConversationId.value = null
            }
        }
    }

    fun toggleToolInChat(name: String, enabled: Boolean) {
        viewModelScope.launch {
            toolDao.setEnabledInChat(name, enabled)
        }
    }

    fun attachImage(uri: Uri) {
        viewModelScope.launch {
            val cached = app.storageManager.copyVisionImageToCache(uri)
            if (cached != null) {
                _composerState.value = _composerState.value.copy(
                    attachedImageUri = uri.toString(),
                    attachedImageCachePath = cached
                )
            } else {
                _composerState.value = _composerState.value.copy(
                    statusNotice = "Could not read selected image."
                )
            }
        }
    }

    fun clearAttachedImage() {
        _composerState.value = _composerState.value.copy(
            attachedImageUri = null,
            attachedImageCachePath = null
        )
    }

    fun startVoiceRecording() {
        val started = app.audioRecorder.startRecording(viewModelScope)
        if (started) {
            _composerState.value = _composerState.value.copy(isRecordingVoice = true)
        } else {
            _composerState.value = _composerState.value.copy(
                statusNotice = "Unable to access device microphone."
            )
        }
    }

    fun stopVoiceRecordingAndTranscribe() {
        val wavFile = app.audioRecorder.stopAndSaveWav()
        _composerState.value = _composerState.value.copy(
            isRecordingVoice = false,
            isTranscribingVoice = wavFile != null
        )
        if (wavFile == null) return

        viewModelScope.launch {
            val sttSlug = tuningConfig.value.activeSttModelSlug
            val result = app.engineManager.transcribeAudioFile(wavFile.absolutePath, sttSlug)
            result.onSuccess { transcript ->
                val existing = _composerState.value.promptText
                val combined = if (existing.isBlank()) transcript else "$existing $transcript"
                _composerState.value = _composerState.value.copy(
                    promptText = combined.trim(),
                    isTranscribingVoice = false
                )
            }.onFailure { err ->
                _composerState.value = _composerState.value.copy(
                    isTranscribingVoice = false,
                    statusNotice = "Speech transcription unavailable: ${err.message ?: "Download a voice model in Models"}"
                )
            }
        }
    }

    fun sendMessage() {
        val prompt = _composerState.value.promptText.trim()
        val imagePath = _composerState.value.attachedImageCachePath
        val imageUri = _composerState.value.attachedImageUri
        if (prompt.isBlank() && imagePath == null) return

        if (engineState.value !is ActiveEngineState.Ready) {
            _composerState.value = _composerState.value.copy(
                statusNotice = "Load a local model in the Models tab first."
            )
            return
        }

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            var convId = _activeConversationId.value
            val currentTuning = tuningConfig.value
            if (convId == null) {
                convId = "conv_${UUID.randomUUID().toString().take(8)}"
                conversationDao.upsert(
                    ConversationEntity(
                        id = convId,
                        title = prompt.take(36).ifBlank { "Vision Prompt" },
                        modelId = currentTuning.activeModelId,
                        presetId = currentTuning.activePresetId
                    )
                )
                _activeConversationId.value = convId
            }

            val existingHistory = messageDao.getMessagesOnce(convId)
            if (existingHistory.isEmpty() && prompt.isNotBlank()) {
                conversationDao.updateTitle(convId, prompt.take(38))
            }

            val effectivePrompt = prompt.ifBlank { "Describe this image in detail." }
            messageDao.insert(
                ChatMessageEntity(
                    conversationId = convId,
                    role = "user",
                    content = effectivePrompt,
                    imagePath = imageUri
                )
            )
            conversationDao.touch(convId, currentTuning.activeModelId)

            val allTools = tools.value.ifEmpty { toolDao.getAllOnce() }
            val activeTools = allTools.filter { it.enabledInChat }
            val cactusTools = activeTools.map { LocalToolExecutor.toCactusTool(it) }

            _composerState.value = _composerState.value.copy(
                promptText = "",
                attachedImageUri = null,
                attachedImageCachePath = null,
                streamingText = "",
                streamingThinking = "",
                isThinking = false,
                thinkingStartedAtMs = 0L,
                creatingFileName = null,
                streamingTps = 0.0
            )

            val result = app.engineManager.generateChatCompletion(
                history = existingHistory,
                userPrompt = effectivePrompt,
                imagePath = imagePath,
                tuning = currentTuning,
                tools = cactusTools,
                onStreamUpdate = { partialRaw, tps ->
                    val parsed = StreamOutputParser.parse(partialRaw, isStreaming = true)
                    val current = _composerState.value
                    val startedAt = if (parsed.isThinking && current.thinkingStartedAtMs == 0L) {
                        System.currentTimeMillis()
                    } else {
                        current.thinkingStartedAtMs
                    }
                    _composerState.value = current.copy(
                        streamingText = parsed.visibleMarkdown,
                        streamingThinking = parsed.thinkingText,
                        isThinking = parsed.isThinking,
                        thinkingStartedAtMs = startedAt,
                        creatingFileName = parsed.creatingFileName,
                        streamingTps = tps
                    )
                }
            )

            result.onSuccess { metrics ->
                val parsed = StreamOutputParser.parse(metrics.text, isStreaming = false)

                val toolTraces = metrics.toolCallsRaw.map { (toolName, argsJson) ->
                    val def = allTools.firstOrNull { it.name == toolName }
                    LocalToolExecutor.executeTool(
                        toolName = toolName,
                        rawArgumentsJson = argsJson,
                        storageManager = app.storageManager,
                        customTemplate = def?.responseTemplate
                    )
                }

                val createdArtifacts = buildList<CreatedFileArtifact> {
                    toolTraces.mapNotNull { it.createdFile }.forEach { add(it) }
                    parsed.inlineFiles.forEach { (filename, body) ->
                        add(app.storageManager.saveCreatedFile(filename, body))
                    }
                }

                val toolTraceJson = if (toolTraces.isNotEmpty()) {
                    val dtos = toolTraces.map {
                        SavedToolTraceDto(
                            toolName = it.toolName,
                            argumentsJson = it.argumentsJson,
                            resultJson = it.resultJson,
                            executedLocallyMs = it.executedLocallyMs
                        )
                    }
                    json.encodeToString(ListSerializer(SavedToolTraceDto.serializer()), dtos)
                } else null

                val createdFilesJson = if (createdArtifacts.isNotEmpty()) {
                    json.encodeToString(ListSerializer(CreatedFileArtifact.serializer()), createdArtifacts)
                } else null

                val finalContent = parsed.visibleMarkdown.ifBlank {
                    when {
                        createdArtifacts.isNotEmpty() ->
                            "Created ${createdArtifacts.joinToString(", ") { "`${it.filename}`" }} locally on device."
                        toolTraces.isNotEmpty() ->
                            "Executed ${toolTraces.joinToString(", ") { "`${it.toolName}`" }} locally."
                        else -> ""
                    }
                }

                messageDao.insert(
                    ChatMessageEntity(
                        conversationId = convId,
                        role = "assistant",
                        content = finalContent,
                        thinkingContent = parsed.thinkingText.ifBlank { null },
                        toolCallJson = toolTraceJson,
                        createdFilesJson = createdFilesJson,
                        tokensPerSec = metrics.tokensPerSec,
                        ttftMs = metrics.ttftMs,
                        tokenCount = metrics.tokenCount
                    )
                )
                resetStreamingState()
            }.onFailure { err ->
                val partialText = _composerState.value.streamingText
                val partialThinking = _composerState.value.streamingThinking
                if (partialText.isNotBlank() || partialThinking.isNotBlank()) {
                    messageDao.insert(
                        ChatMessageEntity(
                            conversationId = convId,
                            role = "assistant",
                            content = partialText.ifBlank { "Generation interrupted." },
                            thinkingContent = partialThinking.ifBlank { null }
                        )
                    )
                }
                resetStreamingState(notice = err.message ?: "Generation stopped.")
            }
        }
    }

    fun stopGeneration() {
        val partialText = _composerState.value.streamingText
        val partialThinking = _composerState.value.streamingThinking
        val convId = _activeConversationId.value
        generationJob?.cancel()
        generationJob = null
        if ((partialText.isNotBlank() || partialThinking.isNotBlank()) && convId != null) {
            viewModelScope.launch {
                messageDao.insert(
                    ChatMessageEntity(
                        conversationId = convId,
                        role = "assistant",
                        content = partialText.ifBlank { "Stopped during reasoning." },
                        thinkingContent = partialThinking.ifBlank { null }
                    )
                )
                resetStreamingState()
            }
        } else {
            resetStreamingState()
        }
    }

    private fun resetStreamingState(notice: String? = null) {
        _composerState.value = _composerState.value.copy(
            streamingText = "",
            streamingThinking = "",
            isThinking = false,
            thinkingStartedAtMs = 0L,
            creatingFileName = null,
            streamingTps = 0.0,
            statusNotice = notice ?: _composerState.value.statusNotice
        )
    }

    fun quickLoadModel(model: LocalModelEntity) {
        viewModelScope.launch {
            _deviceProfile.value = DeviceReadinessInspector.inspect(app)
            val result = app.engineManager.loadModel(model, tuningConfig.value, _deviceProfile.value)
            result.onSuccess {
                tuningRepo.updateTuning { it.copy(activeModelId = model.id) }
                modelDao.update(model.copy(lastUsedAt = System.currentTimeMillis()))
            }.onFailure { err ->
                _composerState.value = _composerState.value.copy(
                    statusNotice = err.message ?: "Unable to load ${model.displayName}"
                )
            }
        }
    }

    fun updateTuning(transform: (InferenceTuningConfig) -> InferenceTuningConfig) {
        viewModelScope.launch {
            tuningRepo.updateTuning(transform)
        }
    }

    fun applyPreset(preset: PromptPresetEntity) {
        viewModelScope.launch {
            tuningRepo.updateTuning {
                it.copy(
                    activePresetId = preset.id,
                    systemPrompt = preset.systemPrompt,
                    temperature = preset.temperature,
                    topK = preset.topK,
                    topP = preset.topP,
                    maxTokens = preset.maxTokens,
                    contextSize = preset.contextSize
                )
            }
            _composerState.value = _composerState.value.copy(
                statusNotice = "Applied persona: ${preset.name}"
            )
        }
    }

    fun clearStatusNotice() {
        _composerState.value = _composerState.value.copy(statusNotice = null)
    }

    companion object {
        fun factory(app: SaguaroApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ChatViewModel(app) as T
                }
            }
    }
}
