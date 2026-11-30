package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.InferenceTuningConfig
import com.example.data.local.LocalModelEntity
import com.example.data.local.PromptPresetEntity
import com.example.data.local.ToolDefinitionEntity
import com.example.runtime.ActiveEngineState
import com.example.runtime.CreatedFileArtifact
import com.example.runtime.DeviceReadinessInspector
import com.example.ui.components.MarkdownText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.ChatComposerState
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.SavedToolTraceDto
import kotlinx.coroutines.delay
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale

private val chatJson = Json { ignoreUnknownKeys = true }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    snackbarHostState: SnackbarHostState,
    onNavigateToModels: () -> Unit,
    onNavigateToLab: () -> Unit
) {
    val context = LocalContext.current
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val composer by viewModel.composerState.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val tuning by viewModel.tuningConfig.collectAsStateWithLifecycle()
    val models by viewModel.readyModels.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val tools by viewModel.tools.collectAsStateWithLifecycle()
    val deviceProfile by viewModel.deviceProfile.collectAsStateWithLifecycle()
    val voiceAmp by viewModel.voiceAmplitude.collectAsStateWithLifecycle()

    var showInlineTuning by remember { mutableStateOf(false) }
    var showConversationsSheet by remember { mutableStateOf(false) }
    var showQuickModelPicker by remember { mutableStateOf(false) }
    var conversationPendingRename by remember { mutableStateOf<ConversationEntity?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.attachImage(it) }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceRecording()
        } else {
            viewModel.updatePromptText(composer.promptText)
        }
    }

    LaunchedEffect(composer.statusNotice) {
        composer.statusNotice?.let { notice ->
            snackbarHostState.showSnackbar(notice)
            viewModel.clearStatusNotice()
        }
    }

    val isActivelyStreaming = engineState is ActiveEngineState.Generating ||
        composer.streamingText.isNotBlank() ||
        composer.isThinking ||
        composer.streamingThinking.isNotBlank() ||
        composer.creatingFileName != null

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, composer.streamingText, composer.streamingThinking) {
        if (messages.isNotEmpty() || isActivelyStreaming) {
            listState.animateScrollToItem(messages.size.coerceAtLeast(0))
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val showSideConversationPane = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (showSideConversationPane) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .width(280.dp)
                        .fillMaxHeight()
                ) {
                    ConversationListContent(
                        conversations = conversations,
                        activeId = activeConversationId,
                        onSelect = { viewModel.selectConversation(it) },
                        onNewChat = { viewModel.createNewConversation() },
                        onPinToggle = { conv -> viewModel.pinConversation(conv.id, !conv.isPinned) },
                        onRename = { conv -> conversationPendingRename = conv },
                        onDelete = { viewModel.deleteConversation(it) }
                    )
                }
                HorizontalDivider(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight(),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                // Sleek 56dp Top Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (!showSideConversationPane) {
                                IconButton(
                                    onClick = { showConversationsSheet = true },
                                    modifier = Modifier.testTag("open_conversations_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Forum,
                                        contentDescription = stringResource(R.string.action_conversations)
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Spacer(Modifier.width(4.dp))
                            ActiveEnginePill(
                                engineState = engineState,
                                onClick = { showQuickModelPicker = true }
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showInlineTuning = !showInlineTuning },
                                modifier = Modifier.testTag("toggle_inline_tuning_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Tune,
                                    contentDescription = stringResource(R.string.action_tuning),
                                    tint = if (showInlineTuning) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            IconButton(
                                onClick = { viewModel.createNewConversation() },
                                modifier = Modifier.testTag("new_chat_quick_button")
                            ) {
                                Icon(
                                    Icons.Rounded.EditNote,
                                    contentDescription = stringResource(R.string.action_new_chat)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                // Compact Inline Tuning & System Instructions Bar
                InlineTuningPanel(
                    expanded = showInlineTuning,
                    tuning = tuning,
                    presets = presets,
                    onToggleExpand = { showInlineTuning = !showInlineTuning },
                    onUpdateTuning = { viewModel.updateTuning(it) },
                    onApplyPreset = { viewModel.applyPreset(it) }
                )

                // Messages or Airy Editorial Zero State
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (messages.isEmpty() && !isActivelyStreaming) {
                        ChatZeroState(
                            engineState = engineState,
                            ramSummary = "${deviceProfile.availableRamMb} MB free RAM · ${deviceProfile.primaryAbi}",
                            onStarterPrompt = { starter ->
                                viewModel.updatePromptText(starter)
                            },
                            onGoToModels = onNavigateToModels
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 720.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                MessageBubble(
                                    message = msg,
                                    onCopy = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("TeenyLM", msg.content))
                                    },
                                    onShareFile = { artifact ->
                                        shareCreatedFile(context, artifact)
                                    }
                                )
                            }
                            if (isActivelyStreaming) {
                                item(key = "streaming") {
                                    StreamingBubble(composer = composer)
                                }
                            }
                        }
                    }
                }

                // Voice Recording / Transcribing Indicator
                AnimatedVisibility(visible = composer.isRecordingVoice || composer.isTranscribingVoice) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (composer.isRecordingVoice) {
                                Icon(
                                    Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "Listening locally… ${(voiceAmp * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(
                                    onClick = { viewModel.stopVoiceRecordingAndTranscribe() },
                                    modifier = Modifier.testTag("stop_voice_button")
                                ) {
                                    Text("Transcribe")
                                }
                            } else {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Transcribing locally…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }

                // Attached Vision Image Preview
                AnimatedVisibility(visible = composer.attachedImageUri != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(
                                model = composer.attachedImageUri,
                                contentDescription = "Attached vision image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(MaterialTheme.shapes.small)
                            )
                            Text(
                                text = "Image attached for vision inference",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.clearAttachedImage() }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove attached image")
                            }
                        }
                    }
                }

                // Embedded Tool Calling Pill Strip synced with Lab
                if (tools.isNotEmpty()) {
                    EmbeddedToolStrip(
                        tools = tools,
                        onToggleTool = { name, enabled -> viewModel.toggleToolInChat(name, enabled) },
                        onConfigureInLab = onNavigateToLab
                    )
                }

                // Sleek Floating Pill Composer
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("attach_image_button")
                        ) {
                            Icon(
                                Icons.Rounded.AddPhotoAlternate,
                                contentDescription = stringResource(R.string.cd_attach_image),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = {
                                if (composer.isRecordingVoice) {
                                    viewModel.stopVoiceRecordingAndTranscribe()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        viewModel.startVoiceRecording()
                                    } else {
                                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_input_button")
                        ) {
                            Icon(
                                imageVector = if (composer.isRecordingVoice) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = stringResource(R.string.cd_voice_input),
                                tint = if (composer.isRecordingVoice) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        OutlinedTextField(
                            value = composer.promptText,
                            onValueChange = { viewModel.updatePromptText(it) },
                            placeholder = {
                                Text(
                                    text = if (engineState is ActiveEngineState.Ready) {
                                        "Message TeenyLM…"
                                    } else {
                                        "Load a model in Models to chat…"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            maxLines = 4,
                            shape = RoundedCornerShape(28.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_prompt_input")
                        )

                        val isGenerating = engineState is ActiveEngineState.Generating
                        FilledIconButton(
                            onClick = {
                                if (isGenerating) viewModel.stopGeneration() else viewModel.sendMessage()
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (isGenerating) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("send_prompt_button")
                        ) {
                            Icon(
                                imageVector = if (isGenerating) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(
                                    if (isGenerating) R.string.cd_stop_generation else R.string.cd_send_prompt
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    if (showConversationsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showConversationsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            ConversationListContent(
                conversations = conversations,
                activeId = activeConversationId,
                onSelect = {
                    viewModel.selectConversation(it)
                    showConversationsSheet = false
                },
                onNewChat = {
                    viewModel.createNewConversation()
                    showConversationsSheet = false
                },
                onPinToggle = { conv -> viewModel.pinConversation(conv.id, !conv.isPinned) },
                onRename = { conv -> conversationPendingRename = conv },
                onDelete = { viewModel.deleteConversation(it) }
            )
        }
    }

    conversationPendingRename?.let { conv ->
        var editedTitle by remember(conv.id) { mutableStateOf(conv.title) }
        AlertDialog(
            onDismissRequest = { conversationPendingRename = null },
            title = { Text("Rename Chat") },
            text = {
                OutlinedTextField(
                    value = editedTitle,
                    onValueChange = { editedTitle = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = editedTitle.isNotBlank(),
                    onClick = {
                        viewModel.renameConversation(conv.id, editedTitle)
                        conversationPendingRename = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { conversationPendingRename = null }) { Text("Cancel") }
            }
        )
    }

    if (showQuickModelPicker) {
        ModalBottomSheet(
            onDismissRequest = { showQuickModelPicker = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            QuickModelSwitchSheet(
                models = models.filter { it.status == "READY" }.sortedBy { it.estimatedRamMb },
                activeModelId = (engineState as? ActiveEngineState.Ready)?.model?.id,
                onSelectModel = {
                    viewModel.quickLoadModel(it)
                    showQuickModelPicker = false
                },
                onGoToModels = {
                    showQuickModelPicker = false
                    onNavigateToModels()
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineTuningPanel(
    expanded: Boolean,
    tuning: InferenceTuningConfig,
    presets: List<PromptPresetEntity>,
    onToggleExpand: () -> Unit,
    onUpdateTuning: ((InferenceTuningConfig) -> InferenceTuningConfig) -> Unit,
    onApplyPreset: (PromptPresetEntity) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .testTag("inline_tuning_summary_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = String.format(
                        Locale.US,
                        "Temp %.2f · Top-K %d · Ctx %d · System Prompt",
                        tuning.temperature,
                        tuning.topK,
                        tuning.contextSize
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse tuning" else "Expand tuning",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.medium
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (presets.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(presets, key = { it.id }) { preset ->
                                FilterChip(
                                    selected = tuning.activePresetId == preset.id,
                                    onClick = { onApplyPreset(preset) },
                                    label = { Text(preset.name, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Temp", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    String.format(Locale.US, "%.2f", tuning.temperature),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = tuning.temperature,
                                onValueChange = { v -> onUpdateTuning { it.copy(temperature = v) } },
                                valueRange = 0.0f..1.5f,
                                modifier = Modifier.testTag("slider_temperature")
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Top-K", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    "${tuning.topK}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = tuning.topK.toFloat(),
                                onValueChange = { v -> onUpdateTuning { it.copy(topK = v.toInt()) } },
                                valueRange = 5f..100f,
                                modifier = Modifier.testTag("slider_top_k")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Max Tokens", style = MaterialTheme.typography.labelMedium)
                        Text(
                            "${tuning.maxTokens}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = tuning.maxTokens.toFloat(),
                        onValueChange = { v -> onUpdateTuning { it.copy(maxTokens = v.toInt()) } },
                        valueRange = 64f..1024f,
                        modifier = Modifier.testTag("slider_max_tokens")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Context:",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        listOf(512, 1024, 2048, 4096).forEach { ctx ->
                            FilterChip(
                                selected = tuning.contextSize == ctx,
                                onClick = { onUpdateTuning { it.copy(contextSize = ctx) } },
                                label = { Text("$ctx", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("context_chip_$ctx")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = tuning.systemPrompt,
                        onValueChange = { text -> onUpdateTuning { it.copy(systemPrompt = text) } },
                        label = { Text("System Instructions") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inline_system_instructions_input")
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    }
}

@Composable
private fun EmbeddedToolStrip(
    tools: List<ToolDefinitionEntity>,
    onToggleTool: (String, Boolean) -> Unit,
    onConfigureInLab: () -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(tools, key = { it.name }) { tool ->
            FilterChip(
                selected = tool.enabledInChat,
                onClick = { onToggleTool(tool.name, !tool.enabledInChat) },
                leadingIcon = {
                    Icon(
                        imageVector = if (tool.name == "create_file") Icons.Rounded.Description else Icons.Rounded.Build,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                },
                label = { Text(tool.name, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("chat_tool_chip_${tool.name}")
            )
        }
        item {
            AssistChip(
                onClick = onConfigureInLab,
                label = { Text("Lab Tools", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("chat_configure_tools_button")
            )
        }
    }
}

@Composable
private fun ActiveEnginePill(
    engineState: ActiveEngineState,
    onClick: () -> Unit
) {
    val (label, containerColor) = when (engineState) {
        is ActiveEngineState.Unloaded -> "No model · Switch" to MaterialTheme.colorScheme.surfaceContainerHigh
        is ActiveEngineState.Initializing -> "Loading ${engineState.modelName}…" to MaterialTheme.colorScheme.tertiaryContainer
        is ActiveEngineState.Ready -> "${engineState.model.displayName} · ${engineState.effectiveContextSize}" to MaterialTheme.colorScheme.primaryContainer
        is ActiveEngineState.Generating -> "${engineState.model.displayName} · ${String.format(Locale.US, "%.1f", engineState.liveTps)} tok/s" to MaterialTheme.colorScheme.primaryContainer
        is ActiveEngineState.Error -> "Notice · Switch" to MaterialTheme.colorScheme.errorContainer
    }

    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("active_model_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatZeroState(
    engineState: ActiveEngineState,
    ramSummary: String,
    onStarterPrompt: (String) -> Unit,
    onGoToModels: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Private On-Device Intelligence",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Run compact LLMs, vision Q&A, voice dictation, and local tools completely offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                CircleShape
            )
        ) {
            Text(
                text = ramSummary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }

        if (engineState !is ActiveEngineState.Ready) {
            Button(
                onClick = onGoToModels,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("zero_state_open_models")
            ) {
                Text("Choose a Local Model")
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "Explain 4-bit quantization in Markdown",
                "Write a Kotlin coroutine retry helper",
                "Create a file named checklist.md with launch steps"
            ).forEach { prompt ->
                AssistChip(
                    onClick = { onStarterPrompt(prompt) },
                    label = { Text(prompt, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessageEntity,
    onCopy: () -> Unit,
    onShareFile: (CreatedFileArtifact) -> Unit
) {
    val context = LocalContext.current
    val isUser = message.role == "user"

    val savedTools = remember(message.toolCallJson) {
        if (message.toolCallJson.isNullOrBlank()) emptyList() else {
            runCatching {
                chatJson.decodeFromString(ListSerializer(SavedToolTraceDto.serializer()), message.toolCallJson)
            }.getOrDefault(emptyList())
        }
    }

    val createdFiles = remember(message.createdFilesJson) {
        if (message.createdFilesJson.isNullOrBlank()) emptyList() else {
            runCatching {
                chatJson.decodeFromString(ListSerializer(CreatedFileArtifact.serializer()), message.createdFilesJson)
            }.getOrDefault(emptyList())
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 20.dp
            ),
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            modifier = Modifier
                .widthIn(max = if (isUser) 440.dp else 620.dp)
                .then(
                    if (!isUser) {
                        Modifier.border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)
                        )
                    } else Modifier
                )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!message.imagePath.isNullOrBlank()) {
                    AsyncImage(
                        model = message.imagePath,
                        contentDescription = "Prompt image attachment",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(MaterialTheme.shapes.medium)
                    )
                }

                if (!isUser && !message.thinkingContent.isNullOrBlank()) {
                    ThinkingAccordionCard(
                        thinkingText = message.thinkingContent,
                        isLiveThinking = false,
                        elapsedSeconds = 0
                    )
                }

                if (!isUser && savedTools.isNotEmpty()) {
                    savedTools.forEach { trace ->
                        ToolExecutionCard(trace = trace)
                    }
                }

                if (!isUser && createdFiles.isNotEmpty()) {
                    createdFiles.forEach { artifact ->
                        CreatedFileCard(
                            artifact = artifact,
                            onCopyContent = {
                                val text = runCatching { File(artifact.localPath).readText() }.getOrDefault(artifact.preview)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText(artifact.filename, text))
                            },
                            onShare = { onShareFile(artifact) }
                        )
                    }
                }

                if (isUser) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else if (message.content.isNotBlank()) {
                    MarkdownText(
                        markdown = message.content,
                        baseColor = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (!isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val tps = message.tokensPerSec
                        val ttft = message.ttftMs
                        val count = message.tokenCount
                        Text(
                            text = buildString {
                                if (tps != null && tps > 0) append(String.format(Locale.US, "%.1f tok/s", tps))
                                if (ttft != null && ttft > 0) append(" · ${ttft}ms")
                                if (count != null && count > 0) append(" · $count tok")
                            }.ifBlank { "Local inference" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(
                            onClick = onCopy,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "Copy response",
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThinkingAccordionCard(
    thinkingText: String,
    isLiveThinking: Boolean,
    elapsedSeconds: Int
) {
    var expanded by remember { mutableStateOf(false) }
    val transition = rememberInfiniteTransition(label = "think")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "thinkAlpha"
    )

    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                MaterialTheme.shapes.small
            )
            .clickable { expanded = !expanded }
            .testTag("thinking_card")
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(
                            alpha = if (isLiveThinking) pulseAlpha else 1f
                        ),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isLiveThinking) {
                            "Thinking… ${elapsedSeconds}s"
                        } else {
                            "Thought Process"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse thoughts" else "Expand thoughts",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            AnimatedVisibility(visible = expanded && thinkingText.isNotBlank()) {
                Text(
                    text = thinkingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun ToolExecutionCard(trace: SavedToolTraceDto) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable { expanded = !expanded }
            .testTag("chat_tool_trace_${trace.toolName}")
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Build,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Tool · ${trace.toolName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "${trace.executedLocallyMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f)
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Toggle tool details",
                    modifier = Modifier.size(16.dp)
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Args: ${trace.argumentsJson}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily
                    )
                    Text(
                        text = "Result: ${trace.resultJson}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily
                    )
                }
            }
        }
    }
}

@Composable
private fun CreatedFileCard(
    artifact: CreatedFileArtifact,
    onCopyContent: () -> Unit,
    onShare: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                MaterialTheme.shapes.small
            )
            .testTag("created_file_${artifact.filename}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                    Icon(
                        Icons.Rounded.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = artifact.filename,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${artifact.language.uppercase().ifBlank { "FILE" }} · ${DeviceReadinessInspector.formatBytes(artifact.sizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
                Row {
                    IconButton(onClick = onCopyContent, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Copy file content",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onShare, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = "Share ${artifact.filename}",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            if (artifact.preview.isNotBlank()) {
                Text(
                    text = artifact.preview,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StreamingBubble(composer: ChatComposerState) {
    val transition = rememberInfiniteTransition(label = "cursor")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(480), RepeatMode.Reverse),
        label = "cursorAlpha"
    )

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(composer.isThinking, composer.thinkingStartedAtMs) {
        while (composer.isThinking) {
            nowMs = System.currentTimeMillis()
            delay(400)
        }
    }
    val elapsedThinkSec = if (composer.thinkingStartedAtMs > 0L) {
        ((nowMs - composer.thinkingStartedAtMs) / 1000L).toInt().coerceAtLeast(0)
    } else 0

    Surface(
        shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .widthIn(max = 620.dp)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (composer.isThinking || composer.streamingThinking.isNotBlank()) {
                ThinkingAccordionCard(
                    thinkingText = composer.streamingThinking,
                    isLiveThinking = composer.isThinking,
                    elapsedSeconds = elapsedThinkSec
                )
            }

            if (composer.creatingFileName != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.testTag("live_creating_file_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Creating ${composer.creatingFileName}…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            if (composer.streamingText.isNotBlank()) {
                MarkdownText(
                    markdown = composer.streamingText,
                    baseColor = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha))
                )
                Text(
                    text = String.format(Locale.US, "Streaming · %.1f tok/s", composer.streamingTps),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun ConversationListContent(
    conversations: List<ConversationEntity>,
    activeId: String?,
    onSelect: (String) -> Unit,
    onNewChat: () -> Unit,
    onPinToggle: (ConversationEntity) -> Unit,
    onRename: (ConversationEntity) -> Unit,
    onDelete: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(conversations, searchQuery) {
        if (searchQuery.isBlank()) conversations else {
            conversations.filter { it.title.contains(searchQuery.trim(), ignoreCase = true) }
        }
    }
    val pinnedChats = remember(filtered) { filtered.filter { it.isPinned } }
    val recentChats = remember(filtered) { filtered.filter { !it.isPinned } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Chat History", style = MaterialTheme.typography.titleMedium)
            FilledTonalButton(onClick = onNewChat, modifier = Modifier.testTag("new_chat_button")) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.action_new_chat))
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search chats…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_history_input")
        )

        if (filtered.isEmpty()) {
            Text(
                text = if (conversations.isEmpty()) {
                    "No saved chats yet. Send a message to start a local conversation."
                } else {
                    "No chats match \"$searchQuery\"."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            if (pinnedChats.isNotEmpty()) {
                Text(
                    text = "PINNED",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                pinnedChats.forEach { conv ->
                    ConversationRow(
                        conv = conv,
                        selected = conv.id == activeId,
                        onSelect = { onSelect(conv.id) },
                        onPinToggle = { onPinToggle(conv) },
                        onRename = { onRename(conv) },
                        onDelete = { onDelete(conv.id) }
                    )
                }
            }

            if (recentChats.isNotEmpty()) {
                Text(
                    text = "RECENT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = if (pinnedChats.isNotEmpty()) 4.dp else 0.dp)
                )
                recentChats.forEach { conv ->
                    ConversationRow(
                        conv = conv,
                        selected = conv.id == activeId,
                        onSelect = { onSelect(conv.id) },
                        onPinToggle = { onPinToggle(conv) },
                        onRename = { onRename(conv) },
                        onDelete = { onDelete(conv.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(
    conv: ConversationEntity,
    selected: Boolean,
    onSelect: () -> Unit,
    onPinToggle: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onSelect)
            .testTag("conversation_row_${conv.id}")
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = conv.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onPinToggle,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("pin_conversation_${conv.id}")
            ) {
                Icon(
                    imageVector = if (conv.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (conv.isPinned) "Unpin ${conv.title}" else "Pin ${conv.title}",
                    tint = if (conv.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(
                onClick = onRename,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Rounded.Edit,
                    contentDescription = "Rename ${conv.title}",
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete ${conv.title}",
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickModelSwitchSheet(
    models: List<LocalModelEntity>,
    activeModelId: String?,
    onSelectModel: (LocalModelEntity) -> Unit,
    onGoToModels: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Switch Active Model", style = MaterialTheme.typography.titleLarge)
        if (models.isEmpty()) {
            Text(
                text = "No downloaded models ready yet. Download a model or import local weights from the Models tab.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onGoToModels) {
                Text("Open Models")
            }
        } else {
            models.forEach { model ->
                val isSelected = model.id == activeModelId
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onSelectModel(model) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(model.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "~${model.estimatedRamMb} MB RAM · ${model.paramCountLabel} · ${model.quantization}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            AssistChip(onClick = {}, label = { Text("Active") })
                        }
                    }
                }
            }
        }
    }
}

private fun shareCreatedFile(context: Context, artifact: CreatedFileArtifact) {
    runCatching {
        val file = File(artifact.localPath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${artifact.filename}"))
    }
}
