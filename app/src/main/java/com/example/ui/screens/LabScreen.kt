package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ToolDefinitionEntity
import com.example.runtime.ActiveEngineState
import com.example.runtime.LocalToolExecutor
import com.example.ui.components.MarkdownText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.LabViewModel

@Composable
fun LabScreen(
    viewModel: LabViewModel,
    snackbarHostState: SnackbarHostState
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tools by viewModel.tools.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    var activeMode by remember { mutableIntStateOf(0) } // 0 = Tools, 1 = JSON
    var editingTool by remember { mutableStateOf<ToolDefinitionEntity?>(null) }
    var showToolEditor by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.errorNotice) {
        uiState.errorNotice?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sleek 56dp Top Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Tool & JSON Lab", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = (engineState as? ActiveEngineState.Ready)?.model?.displayName
                            ?: "Configure tools synced directly with Chat",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (activeMode == 0) {
                    FilledTonalButton(
                        onClick = {
                            editingTool = null
                            showToolEditor = true
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("new_tool_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Tool", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val sections = listOf("Tool Configurator", "JSON Validator")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    sections.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = activeMode == idx,
                            onClick = { activeMode = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = sections.size),
                            icon = {
                                Icon(
                                    if (idx == 0) Icons.Rounded.Build else Icons.Rounded.Code,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        ) {
                            Text(label)
                        }
                    }
                }
            }

            if (activeMode == 0) {
                item {
                    Text(
                        text = "Enabled tools appear automatically in the Chat tool bar. Edit schemas, create custom tools, or test handlers locally.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                items(tools, key = { it.name }) { tool ->
                    ToolConfigCard(
                        tool = tool,
                        onToggleChat = { enabled -> viewModel.toggleTool(tool.name, enabled) },
                        onEdit = {
                            editingTool = tool
                            showToolEditor = true
                        },
                        onTest = { viewModel.testLocalHandlerDirectly(tool) },
                        onDelete = { viewModel.deleteTool(tool.name) }
                    )
                }

                // Prompt Runner Card
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                MaterialTheme.shapes.large
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Test Active Tools with Model", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(
                                value = uiState.promptText,
                                onValueChange = { viewModel.updatePrompt(it) },
                                label = { Text("Tool-Calling Prompt") },
                                minLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("lab_prompt_input")
                            )
                            Button(
                                onClick = { viewModel.runToolCallingPrompt() },
                                enabled = !uiState.isRunning,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("run_lab_prompt_button")
                            ) {
                                if (uiState.isRunning) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                }
                                Spacer(Modifier.width(8.dp))
                                Text("Run with Active Model")
                            }
                        }
                    }
                }

                if (uiState.toolTraces.isNotEmpty() || uiState.rawModelOutput.isNotBlank()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            uiState.toolTraces.forEach { trace ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Tool Invocation: ${trace.toolName} (${trace.executedLocallyMs}ms)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = "Arguments:\n${trace.argumentsJson}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFamily
                                        )
                                        Text(
                                            text = "Local Handler Result:\n${trace.resultJson}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFamily
                                        )
                                    }
                                }
                            }
                            if (uiState.rawModelOutput.isNotBlank()) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                            MaterialTheme.shapes.medium
                                        )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("Model Output", style = MaterialTheme.typography.titleSmall)
                                        MarkdownText(
                                            markdown = uiState.rawModelOutput,
                                            baseColor = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Structured JSON Validator
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                MaterialTheme.shapes.large
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Structured JSON Validator & Formatter", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = uiState.jsonModeInput,
                                onValueChange = { viewModel.updateJsonInput(it) },
                                label = { Text("JSON Payload") },
                                minLines = 5,
                                textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("json_inspector_input")
                            )
                            val valid = uiState.jsonValidationMessage == "Valid JSON payload"
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (valid || uiState.jsonValidationMessage == null) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.ErrorOutline
                                    },
                                    contentDescription = null,
                                    tint = if (valid || uiState.jsonValidationMessage == null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    }
                                )
                                Text(
                                    text = uiState.jsonValidationMessage ?: "Valid JSON payload",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                        MaterialTheme.shapes.medium
                                    )
                            ) {
                                Text(
                                    text = uiState.formattedJsonPreview,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showToolEditor) {
        ToolEditorDialog(
            initial = editingTool,
            onDismiss = { showToolEditor = false },
            onSave = { name, desc, schema, sample, template, enabled ->
                viewModel.saveTool(
                    existingName = editingTool?.name,
                    name = name,
                    description = desc,
                    parametersSchemaJson = schema,
                    samplePrompt = sample,
                    responseTemplate = template,
                    enabledInChat = enabled
                )
                showToolEditor = false
            }
        )
    }
}

@Composable
private fun ToolConfigCard(
    tool: ToolDefinitionEntity,
    onToggleChat: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                MaterialTheme.shapes.large
            )
            .testTag("lab_tool_card_${tool.name}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = tool.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    AssistChip(
                        onClick = {},
                        label = { Text(if (tool.isBuiltIn) "Built-in" else "Custom", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                Switch(
                    checked = tool.enabledInChat,
                    onCheckedChange = onToggleChat,
                    modifier = Modifier.testTag("tool_switch_${tool.name}")
                )
            }

            Text(
                text = tool.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onTest,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("test_tool_${tool.name}")
                ) {
                    Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Test")
                }
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_tool_${tool.name}")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Configure")
                }
                if (!tool.isBuiltIn) {
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete ${tool.name}",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolEditorDialog(
    initial: ToolDefinitionEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var schemaJson by remember {
        mutableStateOf(
            initial?.parametersSchemaJson
                ?: """{"type":"object","properties":{"input":{"type":"string","description":"Input value"}},"required":["input"]}"""
        )
    }
    var samplePrompt by remember { mutableStateOf(initial?.samplePrompt ?: "") }
    var responseTemplate by remember { mutableStateOf(initial?.responseTemplate ?: "") }
    var enabledInChat by remember { mutableStateOf(initial?.enabledInChat ?: true) }
    val schemaValid = remember(schemaJson) { LocalToolExecutor.validateAndFormatJson(schemaJson).isSuccess }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Local Tool" else "Configure ${initial.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    enabled = initial?.isBuiltIn != true,
                    label = { Text("Tool Name (snake_case)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_editor_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_editor_desc_input")
                )
                OutlinedTextField(
                    value = schemaJson,
                    onValueChange = { schemaJson = it },
                    label = { Text("Parameters JSON Schema") },
                    isError = !schemaValid,
                    supportingText = {
                        Text(if (schemaValid) "Valid JSON schema" else "Fix JSON syntax")
                    },
                    textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_editor_schema_input")
                )
                OutlinedTextField(
                    value = samplePrompt,
                    onValueChange = { samplePrompt = it },
                    label = { Text("Sample Prompt") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (initial?.isBuiltIn != true) {
                    OutlinedTextField(
                        value = responseTemplate,
                        onValueChange = { responseTemplate = it },
                        label = { Text("Response Template (optional, e.g. {{input}})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable in Chat Tool Strip", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = enabledInChat, onCheckedChange = { enabledInChat = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && description.isNotBlank() && schemaValid,
                onClick = { onSave(name, description, schemaJson, samplePrompt, responseTemplate, enabledInChat) },
                modifier = Modifier.testTag("save_tool_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
