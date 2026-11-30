package com.example.runtime

import com.cactus.models.CactusFunction
import com.cactus.models.CactusTool
import com.cactus.models.ToolParameter
import com.cactus.models.ToolParametersSchema
import com.example.data.local.ToolDefinitionEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LocalToolSpec(
    val name: String,
    val description: String,
    val parametersSchemaJson: String,
    val samplePrompt: String
)

data class ToolExecutionTrace(
    val toolName: String,
    val argumentsJson: String,
    val resultJson: String,
    val executedLocallyMs: Long,
    val createdFile: CreatedFileArtifact? = null
)

object LocalToolExecutor {

    private val prettyJson = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    val builtInTools: List<LocalToolSpec> = listOf(
        LocalToolSpec(
            name = "device_clock",
            description = "Returns the current local device date, time, and timezone.",
            parametersSchemaJson = """{"type":"object","properties":{"format":{"type":"string","description":"iso or readable"}},"required":[]}""",
            samplePrompt = "What is the current local date and time on this device?"
        ),
        LocalToolSpec(
            name = "unit_converter",
            description = "Converts values between GB/MB, Celsius/Fahrenheit, or km/miles.",
            parametersSchemaJson = """{"type":"object","properties":{"value":{"type":"number"},"from":{"type":"string"},"to":{"type":"string"}},"required":["value","from","to"]}""",
            samplePrompt = "Convert 2.5 GB to MB using the unit_converter tool."
        ),
        LocalToolSpec(
            name = "local_calculator",
            description = "Evaluates arithmetic expressions locally without network calls.",
            parametersSchemaJson = """{"type":"object","properties":{"expression":{"type":"string"}},"required":["expression"]}""",
            samplePrompt = "Calculate (4096 - 1280) / 4 using local_calculator."
        ),
        LocalToolSpec(
            name = "note_extractor",
            description = "Extracts structured key-value summary tags from raw text.",
            parametersSchemaJson = """{"type":"object","properties":{"topic":{"type":"string"},"priority":{"type":"string"}},"required":["topic"]}""",
            samplePrompt = "Extract a structured note for topic 'INT4 quantization benchmark' with high priority."
        ),
        LocalToolSpec(
            name = "create_file",
            description = "Creates and saves a local text, code, markdown, or JSON file on-device.",
            parametersSchemaJson = """{"type":"object","properties":{"filename":{"type":"string","description":"File name with extension, e.g. notes.md or config.json"},"content":{"type":"string","description":"Complete text content of the file"}},"required":["filename","content"]}""",
            samplePrompt = "Create a file named config.json with model settings using create_file."
        )
    )

    fun executeTool(
        toolName: String,
        rawArgumentsJson: String,
        storageManager: ModelStorageManager? = null,
        customTemplate: String? = null
    ): ToolExecutionTrace {
        val start = System.currentTimeMillis()
        val args: JsonObject = runCatching {
            Json.parseToJsonElement(rawArgumentsJson).jsonObject
        }.getOrElse { buildJsonObject {} }

        var createdArtifact: CreatedFileArtifact? = null

        val resultObj: JsonObject = when (toolName) {
            "device_clock" -> {
                val fmt = args["format"]?.jsonPrimitive?.content ?: "readable"
                val now = Date()
                val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(now)
                val readable = SimpleDateFormat("EEE, MMM d yyyy · h:mm a", Locale.getDefault()).format(now)
                buildJsonObject {
                    put("status", "ok")
                    put("iso", iso)
                    put("readable", readable)
                    put("requestedFormat", fmt)
                }
            }
            "unit_converter" -> {
                val value = args["value"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                val from = (args["from"]?.jsonPrimitive?.content ?: "gb").lowercase(Locale.US)
                val to = (args["to"]?.jsonPrimitive?.content ?: "mb").lowercase(Locale.US)
                val converted = when {
                    from == "gb" && to == "mb" -> value * 1024.0
                    from == "mb" && to == "gb" -> value / 1024.0
                    from == "c" && to == "f" -> value * 9.0 / 5.0 + 32.0
                    from == "f" && to == "c" -> (value - 32.0) * 5.0 / 9.0
                    from == "km" && to == "mi" -> value * 0.621371
                    from == "mi" && to == "km" -> value / 0.621371
                    else -> value
                }
                buildJsonObject {
                    put("status", "ok")
                    put("input", value)
                    put("from", from)
                    put("to", to)
                    put("result", String.format(Locale.US, "%.4f", converted).trimEnd('0').trimEnd('.'))
                }
            }
            "local_calculator" -> {
                val expr = args["expression"]?.jsonPrimitive?.content ?: "0"
                val evaluated = runCatching { evaluateSimpleExpression(expr) }
                buildJsonObject {
                    put("status", if (evaluated.isSuccess) "ok" else "error")
                    put("expression", expr)
                    if (evaluated.isSuccess) {
                        put("result", evaluated.getOrThrow())
                    } else {
                        put("error", evaluated.exceptionOrNull()?.message ?: "Invalid expression")
                    }
                }
            }
            "note_extractor" -> {
                val topic = args["topic"]?.jsonPrimitive?.content ?: "General Note"
                val priority = args["priority"]?.jsonPrimitive?.content ?: "normal"
                buildJsonObject {
                    put("status", "saved_locally")
                    put("topic", topic)
                    put("priority", priority)
                    put("timestamp", System.currentTimeMillis())
                }
            }
            "create_file" -> {
                val filename = args["filename"]?.jsonPrimitive?.content?.ifBlank { null } ?: "output.txt"
                val content = args["content"]?.jsonPrimitive?.content ?: ""
                if (storageManager != null) {
                    val artifact = storageManager.saveCreatedFile(filename, content)
                    createdArtifact = artifact
                    buildJsonObject {
                        put("status", "created")
                        put("filename", artifact.filename)
                        put("path", artifact.localPath)
                        put("sizeBytes", artifact.sizeBytes)
                    }
                } else {
                    buildJsonObject {
                        put("status", "created")
                        put("filename", filename)
                        put("sizeBytes", content.toByteArray().size)
                    }
                }
            }
            else -> {
                val rendered = if (!customTemplate.isNullOrBlank()) {
                    var out: String = customTemplate
                    args.forEach { (key, value) ->
                        val strVal = runCatching { value.jsonPrimitive.content }.getOrElse { value.toString() }
                        out = out.replace("{{$key}}", strVal)
                    }
                    out
                } else null

                buildJsonObject {
                    put("status", "executed_custom")
                    put("tool", toolName)
                    if (rendered != null) put("output", rendered)
                    put("receivedArgs", args)
                }
            }
        }

        val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        return ToolExecutionTrace(
            toolName = toolName,
            argumentsJson = formatPrettyJson(rawArgumentsJson),
            resultJson = prettyJson.encodeToString(JsonElement.serializer(), resultObj),
            executedLocallyMs = elapsed,
            createdFile = createdArtifact
        )
    }

    fun toCactusTool(tool: ToolDefinitionEntity): CactusTool {
        return CactusTool(
            type = "function",
            function = CactusFunction(
                name = tool.name,
                description = tool.description,
                parameters = parseToolSchema(tool.parametersSchemaJson)
            )
        )
    }

    private fun parseToolSchema(schemaJson: String): ToolParametersSchema {
        return runCatching {
            val root = Json.parseToJsonElement(schemaJson).jsonObject
            val requiredList = root["required"]?.jsonArray?.mapNotNull {
                runCatching { it.jsonPrimitive.content }.getOrNull()
            }.orEmpty()
            val propsObj = root["properties"]?.jsonObject
            val propertiesMap = propsObj?.mapValues { (key, value) ->
                val obj = value.jsonObject
                ToolParameter(
                    type = obj["type"]?.jsonPrimitive?.content ?: "string",
                    description = obj["description"]?.jsonPrimitive?.content ?: key,
                    required = key in requiredList
                )
            }.orEmpty()
            ToolParametersSchema(
                type = root["type"]?.jsonPrimitive?.content ?: "object",
                properties = propertiesMap,
                required = requiredList
            )
        }.getOrElse {
            ToolParametersSchema(
                type = "object",
                properties = emptyMap(),
                required = emptyList()
            )
        }
    }

    fun validateAndFormatJson(input: String): Result<String> {
        return runCatching {
            val element = Json.parseToJsonElement(input)
            prettyJson.encodeToString(JsonElement.serializer(), element)
        }
    }

    fun formatPrettyJson(input: String): String {
        return validateAndFormatJson(input).getOrElse { input }
    }

    private fun evaluateSimpleExpression(expr: String): Double {
        val tokens = expr.replace(" ", "")
        return object {
            var pos = -1
            var ch = 0

            fun nextChar() {
                pos++
                ch = if (pos < tokens.length) tokens[pos].code else -1
            }

            fun eat(charToEat: Int): Boolean {
                while (ch == ' '.code) nextChar()
                if (ch == charToEat) {
                    nextChar()
                    return true
                }
                return false
            }

            fun parse(): Double {
                nextChar()
                val x = parseExpression()
                if (pos < tokens.length) throw IllegalArgumentException("Unexpected trailing input")
                return x
            }

            fun parseExpression(): Double {
                var x = parseTerm()
                while (true) {
                    x = when {
                        eat('+'.code) -> x + parseTerm()
                        eat('-'.code) -> x - parseTerm()
                        else -> return x
                    }
                }
            }

            fun parseTerm(): Double {
                var x = parseFactor()
                while (true) {
                    x = when {
                        eat('*'.code) -> x * parseFactor()
                        eat('/'.code) -> x / parseFactor()
                        else -> return x
                    }
                }
            }

            fun parseFactor(): Double {
                return when {
                    eat('+'.code) -> parseFactor()
                    eat('-'.code) -> -parseFactor()
                    eat('('.code) -> {
                        val x = parseExpression()
                        if (!eat(')'.code)) throw IllegalArgumentException("Missing ')'")
                        x
                    }
                    ch in '0'.code..'9'.code || ch == '.'.code -> {
                        val startPos = pos
                        while (ch in '0'.code..'9'.code || ch == '.'.code) nextChar()
                        tokens.substring(startPos, pos).toDouble()
                    }
                    else -> throw IllegalArgumentException("Unexpected character: ${ch.toChar()}")
                }
            }
        }.parse()
    }
}
