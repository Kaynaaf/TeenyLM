package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LocalModelEntity::class,
        LinkedFolderEntity::class,
        ConversationEntity::class,
        ChatMessageEntity::class,
        ToolDefinitionEntity::class,
        BenchmarkResultEntity::class,
        PromptPresetEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun localModelDao(): LocalModelDao
    abstract fun linkedFolderDao(): LinkedFolderDao
    abstract fun conversationDao(): ConversationDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun toolDefinitionDao(): ToolDefinitionDao
    abstract fun benchmarkDao(): BenchmarkDao
    abstract fun promptPresetDao(): PromptPresetDao

    companion object {
        fun build(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "teenylm.db"
            )
                .fallbackToDestructiveMigration(true)
                .build()
        }

        suspend fun seedDefaultsIfNeeded(db: AppDatabase) {
            db.localModelDao().insertAllIgnore(SeedCatalog.models)
            db.promptPresetDao().insertAllIgnore(SeedCatalog.presets)
            db.toolDefinitionDao().insertAllIgnore(SeedCatalog.tools)
        }
    }
}

object SeedCatalog {
    val models: List<LocalModelEntity> = listOf(
        LocalModelEntity(
            id = "needle",
            displayName = "Needle 30M",
            slug = "needle",
            hfRepoId = "Cactus-Compute/needle",
            description = "Sub-30M parameter ultra-fast model engineered for instant on-device tool calling and extraction.",
            sourceType = "HUGGINGFACE",
            category = "TOOLS",
            fileSizeBytes = 42_000_000L,
            quantization = "2-bit",
            paramCountLabel = "30M",
            estimatedRamMb = 140,
            supportsVision = false,
            supportsTools = true,
            isLowRamSafe = true
        ),
        LocalModelEntity(
            id = "whistle",
            displayName = "Whistle STT",
            slug = "whistle",
            hfRepoId = "Cactus-Compute/whistle",
            description = "On-device multilingual speech recognition model for private local voice dictation.",
            sourceType = "HUGGINGFACE",
            category = "STT",
            fileSizeBytes = 96_000_000L,
            quantization = "INT8 ASR",
            paramCountLabel = "74M",
            estimatedRamMb = 220,
            supportsVision = false,
            supportsTools = false,
            isLowRamSafe = true
        ),
        LocalModelEntity(
            id = "gemma3-270m",
            displayName = "Gemma 3 270M Instruct",
            slug = "gemma3-270m",
            hfRepoId = "Cactus-Compute/gemma-3-270m-it",
            description = "Ultra-light instruction model tuned for minimal memory footprint and crisp everyday replies.",
            sourceType = "HUGGINGFACE",
            category = "LLM",
            fileSizeBytes = 215_000_000L,
            quantization = "INT4",
            paramCountLabel = "270M",
            estimatedRamMb = 360,
            supportsVision = false,
            supportsTools = true,
            isLowRamSafe = true
        ),
        LocalModelEntity(
            id = "smollm2-360m",
            displayName = "SmolLM2 360M",
            slug = "smollm2-360m",
            hfRepoId = "Cactus-Compute/SmolLM2-360M-Instruct",
            description = "Compact conversational assistant with fast first-token latency on mobile CPUs.",
            sourceType = "HUGGINGFACE",
            category = "LLM",
            fileSizeBytes = 268_000_000L,
            quantization = "Q4_K_M",
            paramCountLabel = "360M",
            estimatedRamMb = 440,
            supportsVision = false,
            supportsTools = false,
            isLowRamSafe = true
        ),
        LocalModelEntity(
            id = "qwen3-0.6",
            displayName = "Qwen 3 0.6B",
            slug = "qwen3-0.6",
            hfRepoId = "Cactus-Compute/Qwen3-0.6B",
            description = "Balanced reasoning, thinking traces, coding, and tool-calling small language model.",
            sourceType = "HUGGINGFACE",
            category = "LLM",
            fileSizeBytes = 430_000_000L,
            quantization = "INT4",
            paramCountLabel = "0.6B",
            estimatedRamMb = 680,
            supportsVision = false,
            supportsTools = true,
            isLowRamSafe = true
        ),
        LocalModelEntity(
            id = "mirage",
            displayName = "Mirage Vision",
            slug = "mirage",
            hfRepoId = "Cactus-Compute/mirage",
            description = "Compact multimodal image-to-text model for local photo inspection, OCR, and visual Q&A.",
            sourceType = "HUGGINGFACE",
            category = "VISION",
            fileSizeBytes = 590_000_000L,
            quantization = "INT4 Vision",
            paramCountLabel = "0.8B",
            estimatedRamMb = 920,
            supportsVision = true,
            supportsTools = false,
            isLowRamSafe = true
        ),
        LocalModelEntity(
            id = "qwen3-1.7",
            displayName = "Qwen 3 1.7B",
            slug = "qwen3-1.7",
            hfRepoId = "Cactus-Compute/Qwen3-1.7B",
            description = "Higher-capacity reasoning and coding model best suited for 6 GB+ RAM devices.",
            sourceType = "HUGGINGFACE",
            category = "LLM",
            fileSizeBytes = 1_180_000_000L,
            quantization = "INT4",
            paramCountLabel = "1.7B",
            estimatedRamMb = 1650,
            supportsVision = false,
            supportsTools = true,
            isLowRamSafe = false
        )
    )

    val presets: List<PromptPresetEntity> = listOf(
        PromptPresetEntity(
            id = "concise_engineer",
            name = "Concise Engineer",
            description = "Direct technical answers formatted in clean Markdown.",
            systemPrompt = "You are TeenyLM, a concise technical assistant running locally on-device. Reply in clean Markdown with direct, accurate answers.",
            temperature = 0.4f,
            topK = 32,
            topP = 0.88f,
            maxTokens = 384,
            contextSize = 1024,
            isBuiltIn = true
        ),
        PromptPresetEntity(
            id = "code_reviewer",
            name = "Kotlin Reviewer",
            description = "Analyzes Kotlin/Compose snippets for bugs, performance, and API compatibility.",
            systemPrompt = "You are a senior Android Kotlin engineer. Audit code for memory leaks, coroutine safety, and clean Compose architecture.",
            temperature = 0.25f,
            topK = 24,
            topP = 0.85f,
            maxTokens = 512,
            contextSize = 1536,
            isBuiltIn = true
        ),
        PromptPresetEntity(
            id = "json_extractor",
            name = "Strict JSON Extractor",
            description = "Formats extracted facts exclusively as valid JSON objects.",
            systemPrompt = "Extract structured information from the user prompt and reply ONLY with valid, minified JSON.",
            temperature = 0.1f,
            topK = 16,
            topP = 0.80f,
            maxTokens = 320,
            contextSize = 1024,
            isBuiltIn = true
        ),
        PromptPresetEntity(
            id = "vision_analyst",
            name = "Vision Analyst",
            description = "Describes attached images, reads visible text, and highlights key details.",
            systemPrompt = "Analyze the attached image carefully. Summarize key objects, read any visible labels or text, and answer the user's question clearly.",
            temperature = 0.35f,
            topK = 30,
            topP = 0.9f,
            maxTokens = 400,
            contextSize = 1024,
            isBuiltIn = true
        )
    )

    val tools: List<ToolDefinitionEntity> = listOf(
        ToolDefinitionEntity(
            name = "device_clock",
            description = "Returns the current local device date, time, and timezone.",
            parametersSchemaJson = """{"type":"object","properties":{"format":{"type":"string","description":"iso or readable"}},"required":[]}""",
            samplePrompt = "What is the current local date and time on this device?",
            handlerType = "BUILTIN",
            enabledInChat = true,
            isBuiltIn = true
        ),
        ToolDefinitionEntity(
            name = "local_calculator",
            description = "Evaluates arithmetic expressions locally without network calls.",
            parametersSchemaJson = """{"type":"object","properties":{"expression":{"type":"string","description":"Math expression such as (4096 - 1280) / 4"}},"required":["expression"]}""",
            samplePrompt = "Calculate (4096 - 1280) / 4 using local_calculator.",
            handlerType = "BUILTIN",
            enabledInChat = true,
            isBuiltIn = true
        ),
        ToolDefinitionEntity(
            name = "unit_converter",
            description = "Converts values between GB/MB, Celsius/Fahrenheit, or km/miles.",
            parametersSchemaJson = """{"type":"object","properties":{"value":{"type":"number"},"from":{"type":"string"},"to":{"type":"string"}},"required":["value","from","to"]}""",
            samplePrompt = "Convert 2.5 GB to MB using unit_converter.",
            handlerType = "BUILTIN",
            enabledInChat = true,
            isBuiltIn = true
        ),
        ToolDefinitionEntity(
            name = "note_extractor",
            description = "Extracts structured key-value summary tags from raw text.",
            parametersSchemaJson = """{"type":"object","properties":{"topic":{"type":"string"},"priority":{"type":"string"}},"required":["topic"]}""",
            samplePrompt = "Extract a structured note for topic 'INT4 quantization benchmark' with high priority.",
            handlerType = "BUILTIN",
            enabledInChat = true,
            isBuiltIn = true
        ),
        ToolDefinitionEntity(
            name = "create_file",
            description = "Creates and saves a local text, code, markdown, or JSON file on-device.",
            parametersSchemaJson = """{"type":"object","properties":{"filename":{"type":"string","description":"File name with extension, e.g. notes.md or config.json"},"content":{"type":"string","description":"Complete text content of the file"}},"required":["filename","content"]}""",
            samplePrompt = "Create a file named config.json with model settings using create_file.",
            handlerType = "BUILTIN",
            enabledInChat = true,
            isBuiltIn = true
        )
    )
}
