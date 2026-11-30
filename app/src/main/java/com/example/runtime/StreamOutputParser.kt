package com.example.runtime

import kotlinx.serialization.Serializable

@Serializable
data class CreatedFileArtifact(
    val filename: String,
    val localPath: String,
    val sizeBytes: Long,
    val language: String = "",
    val preview: String = ""
)

data class ParsedStreamOutput(
    val visibleMarkdown: String,
    val thinkingText: String,
    val isThinking: Boolean,
    val creatingFileName: String? = null,
    val inlineFiles: List<Pair<String, String>> = emptyList()
)

object StreamOutputParser {

    val STOP_SEQUENCES: List<String> = listOf(
        "<|im_end|>",
        "<|endoftext|>",
        "<end_of_turn>",
        "<|eot_id|>",
        "</s>",
        "<|end|>",
        "<|end_of_text|>",
        "<eos>"
    )

    private val specialTokenRegex = Regex(
        """<\|(?:im_start|im_end|endoftext|eot_id|end|end_of_text|begin_of_text|assistant|user|system|start_header_id|end_header_id)\|>(?:assistant|user|system|model)?|<(?:end_of_turn|start_of_turn)(?:\s*(?:model|user|system))?>|</?s>|<(?:eos|bos|pad)>""",
        RegexOption.IGNORE_CASE
    )

    private val trailingPartialSpecialTokenRegex = Regex(
        """(?:<\|[a-zA-Z_]*|<(?:end_of_|start_of_|/s|eos|bos|pad)[a-zA-Z_]*|</?(?:think|thought|file)[^>]*)$""",
        RegexOption.IGNORE_CASE
    )

    private val closedThinkRegex = Regex(
        """<(think|thought)>(.*?)</\1>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    private val unclosedThinkRegex = Regex(
        """<(think|thought)>(.*)$""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    private val closedFileTagRegex = Regex(
        """<file\s+(?:name|path)=["']([^"']+)["'][^>]*>(.*?)</file>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    private val unclosedFileTagRegex = Regex(
        """<file\s+(?:name|path)=["']([^"']+)["'][^>]*>(.*)$""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    private val closedFencedFileRegex = Regex(
        """```file:([^\s`]+)\s*\n(.*?)```""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    private val unclosedFencedFileRegex = Regex(
        """```file:([^\s`]+)\s*\n(.*)$""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    fun sanitizeTokens(raw: String, isStreaming: Boolean = false): String {
        if (raw.isEmpty()) return ""
        var cleaned = specialTokenRegex.replace(raw, "")
        if (isStreaming) {
            cleaned = trailingPartialSpecialTokenRegex.replace(cleaned, "")
        }
        return cleaned.trimStart('\r', '\n').let {
            if (isStreaming) it else it.trim()
        }
    }

    fun parse(raw: String, isStreaming: Boolean = false): ParsedStreamOutput {
        var working = specialTokenRegex.replace(raw, "")
        val thinkingChunks = mutableListOf<String>()
        var isThinking = false

        // 1. Extract completed <think> / <thought> blocks
        working = closedThinkRegex.replace(working) { match ->
            val inner = match.groupValues[2].trim()
            if (inner.isNotEmpty()) thinkingChunks.add(inner)
            ""
        }

        // 2. Extract active/unclosed <think> / <thought> block (common while streaming)
        val unclosedThink = unclosedThinkRegex.find(working)
        if (unclosedThink != null) {
            isThinking = true
            val inner = unclosedThink.groupValues[2].trim()
            if (inner.isNotEmpty()) thinkingChunks.add(inner)
            working = working.removeRange(unclosedThink.range)
        }

        // 3. Extract completed <file name="...">...</file> and ```file:name ...``` blocks
        val inlineFiles = mutableListOf<Pair<String, String>>()
        working = closedFileTagRegex.replace(working) { match ->
            val fname = match.groupValues[1].trim()
            val body = match.groupValues[2].trim('\n', '\r')
            if (fname.isNotEmpty()) inlineFiles.add(fname to body)
            ""
        }
        working = closedFencedFileRegex.replace(working) { match ->
            val fname = match.groupValues[1].trim()
            val body = match.groupValues[2].trim('\n', '\r')
            if (fname.isNotEmpty()) inlineFiles.add(fname to body)
            ""
        }

        // 4. Detect active/unclosed file creation block while streaming
        var creatingFileName: String? = null
        val unclosedFileTag = unclosedFileTagRegex.find(working)
        if (unclosedFileTag != null) {
            creatingFileName = unclosedFileTag.groupValues[1].trim().ifEmpty { null }
            working = working.removeRange(unclosedFileTag.range)
        } else {
            val unclosedFenced = unclosedFencedFileRegex.find(working)
            if (unclosedFenced != null) {
                creatingFileName = unclosedFenced.groupValues[1].trim().ifEmpty { null }
                working = working.removeRange(unclosedFenced.range)
            }
        }

        if (isStreaming) {
            working = trailingPartialSpecialTokenRegex.replace(working, "")
        }

        val collapsedBlankLines = working
            .replace(Regex("\n{3,}"), "\n\n")
            .let { if (isStreaming) it.trimStart('\r', '\n') else it.trim() }

        return ParsedStreamOutput(
            visibleMarkdown = collapsedBlankLines,
            thinkingText = thinkingChunks.joinToString("\n\n").trim(),
            isThinking = isThinking,
            creatingFileName = creatingFileName,
            inlineFiles = inlineFiles
        )
    }
}
