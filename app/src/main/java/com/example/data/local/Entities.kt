package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "local_models")
data class LocalModelEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val slug: String,
    val hfRepoId: String,
    val description: String,
    val sourceType: String, // HUGGINGFACE | LOCAL_IMPORT
    val category: String, // LLM | VISION | STT | TOOLS
    val localPath: String? = null,
    val archivePath: String? = null,
    val downloadUrl: String? = null,
    val fileSizeBytes: Long = 0L,
    val archivedSizeBytes: Long = 0L,
    val quantization: String = "Q4_K_M",
    val paramCountLabel: String = "0.6B",
    val estimatedRamMb: Int = 650,
    val supportsVision: Boolean = false,
    val supportsTools: Boolean = true,
    val isLowRamSafe: Boolean = true,
    val status: String = "REMOTE", // REMOTE | DOWNLOADING | READY | ARCHIVED | ERROR
    val downloadProgress: Float = 0f,
    val remoteSha: String? = null,
    val installedSha: String? = null,
    val hasUpdateAvailable: Boolean = false,
    val lastCheckedAt: Long? = null,
    val lastUsedAt: Long? = null
)

@Entity(tableName = "linked_folders")
data class LinkedFolderEntity(
    @PrimaryKey val uri: String,
    val displayName: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val modelId: String? = null,
    val presetId: String? = null,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val conversationId: String,
    val role: String, // user | assistant | tool
    val content: String,
    val thinkingContent: String? = null,
    val imagePath: String? = null,
    val toolCallJson: String? = null,
    val toolResultJson: String? = null,
    val createdFilesJson: String? = null,
    val tokensPerSec: Double? = null,
    val ttftMs: Long? = null,
    val tokenCount: Int? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "tool_definitions")
data class ToolDefinitionEntity(
    @PrimaryKey val name: String,
    val description: String,
    val parametersSchemaJson: String,
    val samplePrompt: String,
    val handlerType: String = "BUILTIN", // BUILTIN | CUSTOM
    val responseTemplate: String = "",
    val enabledInChat: Boolean = true,
    val isBuiltIn: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "benchmark_results")
data class BenchmarkResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val modelId: String,
    val modelName: String,
    val promptProfile: String,
    val ttftMs: Long,
    val tokensPerSec: Double,
    val totalTokens: Int,
    val totalDurationMs: Long,
    val contextSize: Int,
    val peakRamMb: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "prompt_presets")
data class PromptPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val systemPrompt: String,
    val temperature: Float = 0.7f,
    val topK: Int = 40,
    val topP: Float = 0.9f,
    val maxTokens: Int = 512,
    val contextSize: Int = 1024,
    val isBuiltIn: Boolean = false
)
