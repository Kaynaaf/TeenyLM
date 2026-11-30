package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.SaguaroApplication
import com.example.data.local.InferenceTuningConfig
import com.example.data.local.PromptPresetEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class PresetsViewModel(private val app: SaguaroApplication) : ViewModel() {

    private val presetDao = app.database.promptPresetDao()
    private val tuningRepo = app.tuningRepository

    val presets: StateFlow<List<PromptPresetEntity>> = presetDao.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val tuningConfig: StateFlow<InferenceTuningConfig> = tuningRepo.tuningFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = InferenceTuningConfig()
    )

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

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
            _notice.value = "Active persona set to ${preset.name}"
        }
    }

    fun savePreset(
        existingId: String?,
        name: String,
        description: String,
        systemPrompt: String,
        temperature: Float,
        topK: Int,
        topP: Float,
        maxTokens: Int,
        contextSize: Int
    ) {
        viewModelScope.launch {
            val id = existingId ?: "preset_${UUID.randomUUID().toString().take(8)}"
            presetDao.upsert(
                PromptPresetEntity(
                    id = id,
                    name = name.trim(),
                    description = description.trim(),
                    systemPrompt = systemPrompt.trim(),
                    temperature = temperature,
                    topK = topK,
                    topP = topP,
                    maxTokens = maxTokens,
                    contextSize = contextSize,
                    isBuiltIn = false
                )
            )
            _notice.value = "Saved persona: ${name.trim()}"
        }
    }

    fun deletePreset(id: String) {
        viewModelScope.launch {
            presetDao.deleteById(id)
            _notice.value = "Deleted persona"
        }
    }

    fun setLowRamSafeMode(enabled: Boolean) {
        viewModelScope.launch {
            tuningRepo.updateTuning { it.copy(lowRamSafeMode = enabled) }
            _notice.value = if (enabled) "Low-RAM Safe Mode enabled" else "Low-RAM Safe Mode disabled"
        }
    }

    fun clearNotice() {
        _notice.value = null
    }

    companion object {
        fun factory(app: SaguaroApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PresetsViewModel(app) as T
                }
            }
    }
}
