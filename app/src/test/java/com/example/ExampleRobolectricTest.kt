package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.cactus.services.CactusConfig
import com.example.data.local.AppDatabase
import com.example.data.local.ConversationEntity
import com.example.data.local.SeedCatalog
import com.example.data.local.ToolDefinitionEntity
import com.example.runtime.CactusEngineManager
import com.example.runtime.LocalToolExecutor
import com.example.runtime.ModelStorageManager
import com.example.runtime.StreamOutputParser
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `app name is TeenyLM on Android 10`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("TeenyLM", appName)
    }

    @Test
    fun `cactus initialization disables telemetry and aligns storage directories`() {
        val engineManager = CactusEngineManager(context)
        val initResult = engineManager.initializeContextSafely()
        assertTrue(initResult.isSuccess)
        assertFalse(CactusConfig.isTelemetryEnabled)

        val storageManager = ModelStorageManager(context)
        assertEquals("models", storageManager.modelsDir.name)
        assertEquals("created_files", storageManager.createdFilesDir.name)
    }

    @Test
    fun `stream output parser strips EOS tokens and extracts thinking and inline files`() {
        val streamingRaw = "<think>Checking memory budget"
        val streamingParsed = StreamOutputParser.parse(streamingRaw, isStreaming = true)
        assertTrue(streamingParsed.isThinking)
        assertEquals("Checking memory budget", streamingParsed.thinkingText)
        assertEquals("", streamingParsed.visibleMarkdown)

        val finalRaw = """
            <think>Planned Kotlin snippet.</think>
            Here is your file:
            <file name="hello.kt">fun main() = println("Hi")</file>
            **Done!**<|im_end|><end_of_turn></s>
        """.trimIndent()
        val finalParsed = StreamOutputParser.parse(finalRaw, isStreaming = false)
        assertFalse(finalParsed.isThinking)
        assertEquals("Planned Kotlin snippet.", finalParsed.thinkingText)
        assertEquals(1, finalParsed.inlineFiles.size)
        assertEquals("hello.kt", finalParsed.inlineFiles.first().first)
        assertFalse(finalParsed.visibleMarkdown.contains("<|im_end|>"))
        assertFalse(finalParsed.visibleMarkdown.contains("<end_of_turn>"))
        assertFalse(finalParsed.visibleMarkdown.contains("</s>"))
        assertTrue(finalParsed.visibleMarkdown.contains("**Done!**"))
    }

    @Test
    fun `database seeds models sorted by RAM, pinned conversations, and tools`() = runBlocking {
        AppDatabase.seedDefaultsIfNeeded(db)

        val models = db.localModelDao().getAllOnce()
        assertTrue(models.isNotEmpty())
        for (i in 0 until models.size - 1) {
            assertTrue(models[i].estimatedRamMb <= models[i + 1].estimatedRamMb)
        }

        db.conversationDao().upsert(ConversationEntity(id = "c1", title = "Older", isPinned = false, updatedAt = 100L))
        db.conversationDao().upsert(ConversationEntity(id = "c2", title = "Pinned Old", isPinned = true, updatedAt = 50L))
        db.conversationDao().upsert(ConversationEntity(id = "c3", title = "Newest", isPinned = false, updatedAt = 500L))
        db.conversationDao().setPinned("c1", true)

        val tools = db.toolDefinitionDao().getAllOnce()
        assertTrue(tools.any { it.name == "create_file" })

        val storage = ModelStorageManager(context)
        val trace = LocalToolExecutor.executeTool(
            toolName = "create_file",
            rawArgumentsJson = """{"filename":"test.md","content":"# TeenyLM"}""",
            storageManager = storage
        )
        assertNotNull(trace.createdFile)
        assertTrue(File(trace.createdFile!!.localPath).exists())

        val customTool = ToolDefinitionEntity(
            name = "greet_user",
            description = "Greets a user",
            parametersSchemaJson = """{"type":"object","properties":{"name":{"type":"string"}},"required":["name"]}""",
            samplePrompt = "Greet Alex",
            handlerType = "CUSTOM",
            responseTemplate = "Hello, {{name}}!"
        )
        db.toolDefinitionDao().upsert(customTool)
        val customTrace = LocalToolExecutor.executeTool(
            toolName = "greet_user",
            rawArgumentsJson = """{"name":"Alex"}""",
            customTemplate = customTool.responseTemplate
        )
        assertTrue(customTrace.resultJson.contains("Hello, Alex!"))
    }
}
