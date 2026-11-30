package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tuningDataStore: DataStore<Preferences> by preferencesDataStore(name = "saguaro_tuning_prefs")

data class InferenceTuningConfig(
    val temperature: Float = 0.6f,
    val topK: Int = 40,
    val topP: Float = 0.9f,
    val maxTokens: Int = 384,
    val contextSize: Int = 1024,
    val systemPrompt: String = "You are TeenyLM, an offline assistant running locally on-device. Format responses clearly in Markdown.",
    val lowRamSafeMode: Boolean = true,
    val activeModelId: String? = null,
    val activeSttModelSlug: String = "whisper-tiny",
    val activePresetId: String = "concise_engineer",
    val reclaimedBytesSession: Long = 0L
)

class TuningPreferencesRepository(private val context: Context) {

    private object Keys {
        val TEMPERATURE = floatPreferencesKey("temperature")
        val TOP_K = intPreferencesKey("top_k")
        val TOP_P = floatPreferencesKey("top_p")
        val MAX_TOKENS = intPreferencesKey("max_tokens")
        val CONTEXT_SIZE = intPreferencesKey("context_size")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val LOW_RAM_SAFE_MODE = booleanPreferencesKey("low_ram_safe_mode")
        val ACTIVE_MODEL_ID = stringPreferencesKey("active_model_id")
        val ACTIVE_PRESET_ID = stringPreferencesKey("active_preset_id")
        val RECLAIMED_BYTES = longPreferencesKey("reclaimed_bytes_session")
    }

    val tuningFlow: Flow<InferenceTuningConfig> = context.tuningDataStore.data.map { prefs ->
        InferenceTuningConfig(
            temperature = prefs[Keys.TEMPERATURE] ?: 0.6f,
            topK = prefs[Keys.TOP_K] ?: 40,
            topP = prefs[Keys.TOP_P] ?: 0.9f,
            maxTokens = prefs[Keys.MAX_TOKENS] ?: 384,
            contextSize = prefs[Keys.CONTEXT_SIZE] ?: 1024,
            systemPrompt = prefs[Keys.SYSTEM_PROMPT]
                ?: "You are TeenyLM, an offline assistant running locally on-device. Format responses clearly in Markdown.",
            lowRamSafeMode = prefs[Keys.LOW_RAM_SAFE_MODE] ?: true,
            activeModelId = prefs[Keys.ACTIVE_MODEL_ID],
            activePresetId = prefs[Keys.ACTIVE_PRESET_ID] ?: "concise_engineer",
            reclaimedBytesSession = prefs[Keys.RECLAIMED_BYTES] ?: 0L
        )
    }

    suspend fun updateTuning(transform: (InferenceTuningConfig) -> InferenceTuningConfig) {
        context.tuningDataStore.edit { prefs ->
            val current = InferenceTuningConfig(
                temperature = prefs[Keys.TEMPERATURE] ?: 0.6f,
                topK = prefs[Keys.TOP_K] ?: 40,
                topP = prefs[Keys.TOP_P] ?: 0.9f,
                maxTokens = prefs[Keys.MAX_TOKENS] ?: 384,
                contextSize = prefs[Keys.CONTEXT_SIZE] ?: 1024,
                systemPrompt = prefs[Keys.SYSTEM_PROMPT]
                    ?: "You are TeenyLM, an offline assistant running locally on-device. Format responses clearly in Markdown.",
                lowRamSafeMode = prefs[Keys.LOW_RAM_SAFE_MODE] ?: true,
                activeModelId = prefs[Keys.ACTIVE_MODEL_ID],
                activePresetId = prefs[Keys.ACTIVE_PRESET_ID] ?: "concise_engineer",
                reclaimedBytesSession = prefs[Keys.RECLAIMED_BYTES] ?: 0L
            )
            val next = transform(current)
            prefs[Keys.TEMPERATURE] = next.temperature
            prefs[Keys.TOP_K] = next.topK
            prefs[Keys.TOP_P] = next.topP
            prefs[Keys.MAX_TOKENS] = next.maxTokens
            prefs[Keys.CONTEXT_SIZE] = next.contextSize
            prefs[Keys.SYSTEM_PROMPT] = next.systemPrompt
            prefs[Keys.LOW_RAM_SAFE_MODE] = next.lowRamSafeMode
            if (next.activeModelId != null) prefs[Keys.ACTIVE_MODEL_ID] = next.activeModelId else prefs.remove(Keys.ACTIVE_MODEL_ID)
            prefs[Keys.ACTIVE_PRESET_ID] = next.activePresetId
            prefs[Keys.RECLAIMED_BYTES] = next.reclaimedBytesSession
        }
    }

    suspend fun addReclaimedBytes(bytes: Long) {
        if (bytes <= 0L) return
        context.tuningDataStore.edit { prefs ->
            val current = prefs[Keys.RECLAIMED_BYTES] ?: 0L
            prefs[Keys.RECLAIMED_BYTES] = current + bytes
        }
    }
}
