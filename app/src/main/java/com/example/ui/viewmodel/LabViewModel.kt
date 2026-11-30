package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.SaguaroApplication
import com.example.data.local.InferenceTuningConfig
import com.example.data.local.ToolDefinitionEntity
import com.example.runtime.ActiveEngineState
import com.example.runtime.LocalToolExecutor
import com.example.runtime.StreamOutputParser
import com.example.runtime.ToolExecutionTrace
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LabUiState(
    val promptText: String = "What is the current local date and time on this device?",
    val jsonModeInput: String = """{"runtime":"TeenyLM","quant":"INT4","contextWindow":1024,"localOnly":true}""",
    val jsonValidationMessage: String? = null,
    val formattedJsonPreview: String = "",
    val isRunning: Boolean = false,
    val rawModelOutput: String = "",
    val toolTraces: List<ToolExecutionTrace> = emptyList(),
    val errorNotice: String? = null
)

class LabViewModel(private val app: SaguaroApplication) : ViewModel() {

    private val toolDao = app.database.toolDefinitionDao()

    val tools: StateFlow<List<ToolDefinitionEntity>> = toolDao.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val engineState: StateFlow<ActiveEngineState> = app.engineManager.engineState

    private val tuningConfig: StateFlow<InferenceTuningConfig> = app.tuningRepository.tuningFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = InferenceTuningConfig()
    )

    private val _uiState = MutableStateFlow(
        LabUiState(
            formattedJsonPreview = LocalToolExecutor.formatPrettyJson(
                """{"runtime":"TeenyLM","quant":"INT4","contextWindow":1024,"localOnly":true}"""
            )
        )
    )
    val uiState: StateFlow<LabUiState> = _uiState.asStateFlow()

    fun toggleTool(name: String, enabled: Boolean) {
        viewModelScope.launch {
            toolDao.setEnabledInChat(name, enabled)
        }
    }

    fun saveTool(
        existingName: String?,
        name: String,
        description: String,
        parametersSchemaJson: String,
        samplePrompt: String,
        responseTemplate: String,
        enabledInChat: Boolean
    ) {
        val cleanName = name.trim().lowercase().replace(Regex("[^a-z0-9_]+"), "_").trim('_')
        if (cleanName.isBlank()) {
            _uiState.value = _uiState.value.copy(errorNotice = "Tool name cannot be empty.")
            return
        }
        val schemaCheck = LocalToolExecutor.validateAndFormatJson(parametersSchemaJson)
        if (schemaCheck.isFailure) {
            _uiState.value = _uiState.value.copy(
                errorNotice = "Invalid JSON schema: ${schemaCheck.exceptionOrNull()?.message}"
            )
            return
        }

        viewModelScope.launch {
            val existing = existingName?.let { toolDao.getByName(it) }
            if (existing != null && existing.name != cleanName && !existing.isBuiltIn) {
                toolDao.deleteByName(existing.name)
            }
            toolDao.upsert(
                ToolDefinitionEntity(
                    name = existing?.takeIf { it.isBuiltIn }?.name ?: cleanName,
                    description = description.trim().ifBlank { "Custom local tool" },
                    parametersSchemaJson = schemaCheck.getOrDefault(parametersSchemaJson),
                    samplePrompt = samplePrompt.trim().ifBlank { "Use $cleanName." },
                    handlerType = existing?.handlerType ?: "CUSTOM",
                    responseTemplate = responseTemplate.trim(),
                    enabledInChat = enabledInChat,
                    isBuiltIn = existing?.isBuiltIn ?: false,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteTool(name: String) {
        viewModelScope.launch {
            val tool = toolDao.getByName(name)
            if (tool != null && !tool.isBuiltIn) {
                toolDao.deleteByName(name)
            }
        }
    }

    fun updatePrompt(text: String) {
        _uiState.value = _uiState.value.copy(promptText = text)
    }

    fun updateJsonInput(raw: String) {
        val res = LocalToolExecutor.validateAndFormatJson(raw)
        _uiState.value = _uiState.value.copy(
            jsonModeInput = raw,
            formattedJsonPreview = res.getOrDefault(raw),
            jsonValidationMessage = if (res.isSuccess) "Valid JSON payload" else res.exceptionOrNull()?.message
        )
    }

    fun runToolCallingPrompt() {
        val state = _uiState.value
        if (state.promptText.isBlank()) return
        if (engineState.value !is ActiveEngineState.Ready) {
            _uiState.value = state.copy(errorNotice = "Load a local model in Models first.")
            return
        }

        viewModelScope.launch {
            _uiState.value = state.copy(isRunning = true, errorNotice = null, toolTraces = emptyList(), rawModelOutput = "")

            val allTools = tools.value.ifEmpty { toolDao.getAllOnce() }
            val activeTools = allTools.filter { it.enabledInChat }
            val cactusTools = activeTools.map { LocalToolExecutor.toCactusTool(it) }

            val result = app.engineManager.generateChatCompletion(
                history = emptyList(),
                userPrompt = state.promptText,
                imagePath = null,
                tuning = tuningConfig.value.copy(
                    systemPrompt = "You are TeenyLM, a local tool-calling assistant. Use provided tools when appropriate and return clean Markdown.",
                    temperature = 0.2f
                ),
                tools = cactusTools,
                onStreamUpdate = { partial, _ ->
                    val parsed = StreamOutputParser.parse(partial, isStreaming = true)
                    _uiState.value = _uiState.value.copy(rawModelOutput = parsed.visibleMarkdown)
                }
            )

            result.onSuccess { metrics ->
                val traces = metrics.toolCallsRaw.map { (toolName, argsJson) ->
                    val def = allTools.firstOrNull { it.name == toolName }
                    LocalToolExecutor.executeTool(
                        toolName = toolName,
                        rawArgumentsJson = argsJson,
                        storageManager = app.storageManager,
                        customTemplate = def?.responseTemplate
                    )
                }
                val parsed = StreamOutputParser.parse(metrics.text, isStreaming = false)
                _uiState.value = _uiState.value.copy(
                    isRunning = false,
                    rawModelOutput = parsed.visibleMarkdown,
                    toolTraces = traces
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isRunning = false,
                    errorNotice = err.message ?: "Tool calling execution error."
                )
            }
        }
    }

    fun testLocalHandlerDirectly(tool: ToolDefinitionEntity) {
        val sampleArgs = when (tool.name) {
            "device_clock" -> """{"format":"readable"}"""
            "unit_converter" -> """{"value":2.5,"from":"GB","to":"MB"}"""
            "local_calculator" -> """{"expression":"(4096 - 1280) / 4"}"""
            "note_extractor" -> """{"topic":"INT4 quantization benchmark","priority":"high"}"""
            "create_file" -> """{"filename":"teenylm_note.md","content":"# TeenyLM\nCreated locally on device."}"""
            else -> """{"mode":"balanced","input":"sample"}"""
        }
        val trace = LocalToolExecutor.executeTool(
            toolName = tool.name,
            rawArgumentsJson = sampleArgs,
            storageManager = app.storageManager,
            customTemplate = tool.responseTemplate
        )
        _uiState.value = _uiState.value.copy(
            promptText = tool.samplePrompt,
            toolTraces = listOf(trace),
            rawModelOutput = "Executed local handler `${tool.name}` on-device in ${trace.executedLocallyMs}ms."
        )
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorNotice = null)
    }

    companion object {
        fun factory(app: SaguaroApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LabViewModel(app) as T
                }
            }
    }
}
