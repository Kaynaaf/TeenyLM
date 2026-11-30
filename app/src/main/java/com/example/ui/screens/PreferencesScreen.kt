package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.PromptPresetEntity
import com.example.runtime.DeviceReadinessInspector
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.SaguaroPresets
import com.example.ui.theme.ThemeSettings
import com.example.ui.theme.ThemeSource
import com.example.ui.viewmodel.PresetsViewModel
import com.example.ui.viewmodel.ThemeViewModel
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreferencesScreen(
    themeViewModel: ThemeViewModel,
    presetsViewModel: PresetsViewModel,
    snackbarHostState: SnackbarHostState
) {
    val context = LocalContext.current
    val themeSettings by themeViewModel.themeSettings.collectAsStateWithLifecycle()
    val presets by presetsViewModel.presets.collectAsStateWithLifecycle()
    val tuning by presetsViewModel.tuningConfig.collectAsStateWithLifecycle()
    val notice by presetsViewModel.notice.collectAsStateWithLifecycle()
    val deviceProfile = remember { DeviceReadinessInspector.inspect(context) }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Theme, 1 = Personas, 2 = Runtime
    var editingPreset by remember { mutableStateOf<PromptPresetEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(notice) {
        notice?.let {
            snackbarHostState.showSnackbar(it)
            presetsViewModel.clearNotice()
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
                    Text("Preferences", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Theme presets, personas & runtime defaults",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (activeTab == 1) {
                    FilledTonalButton(
                        onClick = {
                            editingPreset = null
                            showCreateDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("create_persona_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Persona", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                val tabs = listOf(
                    "Theme" to Icons.Rounded.Palette,
                    "Personas" to Icons.Rounded.AutoAwesome,
                    "Runtime" to Icons.Rounded.Tune
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { idx, (label, icon) ->
                        SegmentedButton(
                            selected = activeTab == idx,
                            onClick = { activeTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                            icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("prefs_tab_${label.lowercase()}")
                        ) {
                            Text(label)
                        }
                    }
                }
            }

            when (activeTab) {
                0 -> {
                    item {
                        ThemeStudioSection(
                            settings = themeSettings,
                            onSelectSource = { themeViewModel.setThemeSource(it) },
                            onSelectAppearance = { themeViewModel.setAppearanceMode(it) },
                            onSelectPreset = { themeViewModel.selectPreset(it) },
                            onSelectCustomSeed = { themeViewModel.setCustomSeed(it) },
                            onRefreshWallpaper = { themeViewModel.refreshWallpaperColors() }
                        )
                    }
                }

                1 -> {
                    items(presets, key = { it.id }) { preset ->
                        val isActive = tuning.activePresetId == preset.id
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isActive) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    },
                                    MaterialTheme.shapes.large
                                )
                                .testTag("persona_card_${preset.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(preset.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            preset.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isActive) {
                                        AssistChip(
                                            onClick = {},
                                            leadingIcon = { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            label = { Text("Active") }
                                        )
                                    }
                                }

                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = preset.systemPrompt,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }

                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AssistChip(onClick = {}, label = { Text("Temp ${String.format(Locale.US, "%.2f", preset.temperature)}") })
                                    AssistChip(onClick = {}, label = { Text("Top-K ${preset.topK}") })
                                    AssistChip(onClick = {}, label = { Text("${preset.contextSize} ctx") })
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { presetsViewModel.applyPreset(preset) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("apply_persona_${preset.id}")
                                    ) {
                                        Text(if (isActive) "Applied" else "Apply to Chat")
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            editingPreset = preset
                                            showCreateDialog = true
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit")
                                    }
                                    if (!preset.isBuiltIn) {
                                        IconButton(onClick = { presetsViewModel.deletePreset(preset.id) }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete ${preset.name}",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text(
                                            text = "Low-RAM Safe Mode",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Caps KV-cache context at 1024 tokens and unloads idle weights automatically when system memory is tight.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = tuning.lowRamSafeMode,
                                        onCheckedChange = { presetsViewModel.setLowRamSafeMode(it) },
                                        modifier = Modifier.testTag("low_ram_safe_mode_switch")
                                    )
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(deviceProfile.deviceLabel, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${deviceProfile.androidVersionLabel} · ABI ${deviceProfile.primaryAbi} · ${deviceProfile.availableRamMb}/${deviceProfile.totalRamMb} MB RAM",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (tuning.reclaimedBytesSession > 0L) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Session Storage Reclaimed: ${DeviceReadinessInspector.formatBytes(tuning.reclaimedBytesSession)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PersonaEditorDialog(
            initial = editingPreset,
            onDismiss = { showCreateDialog = false },
            onSave = { name, desc, sysPrompt, temp, topK, ctx ->
                presetsViewModel.savePreset(
                    existingId = editingPreset?.id,
                    name = name,
                    description = desc,
                    systemPrompt = sysPrompt,
                    temperature = temp,
                    topK = topK,
                    topP = editingPreset?.topP ?: 0.9f,
                    maxTokens = editingPreset?.maxTokens ?: 384,
                    contextSize = ctx
                )
                showCreateDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeStudioSection(
    settings: ThemeSettings,
    onSelectSource: (ThemeSource) -> Unit,
    onSelectAppearance: (AppearanceMode) -> Unit,
    onSelectPreset: (String) -> Unit,
    onSelectCustomSeed: (Int) -> Unit,
    onRefreshWallpaper: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Appearance", style = MaterialTheme.typography.labelLarge)
            val modes = listOf(
                Triple(AppearanceMode.SYSTEM, "System", Icons.Rounded.SettingsBrightness),
                Triple(AppearanceMode.LIGHT, "Light", Icons.Rounded.LightMode),
                Triple(AppearanceMode.DARK, "Dark", Icons.Rounded.DarkMode)
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                modes.forEachIndexed { index, (mode, label, icon) ->
                    SegmentedButton(
                        selected = settings.appearanceMode == mode,
                        onClick = { onSelectAppearance(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        modifier = Modifier.testTag("appearance_${mode.name.lowercase()}"),
                        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    ) { Text(label) }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Accent Source", style = MaterialTheme.typography.labelLarge)
            val sources = listOf(
                Triple(ThemeSource.PRESET, "Presets", Icons.Rounded.AutoAwesome),
                Triple(ThemeSource.WALLPAPER, "Wallpaper", Icons.Rounded.Wallpaper),
                Triple(ThemeSource.CUSTOM, "Custom", Icons.Rounded.ColorLens)
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                sources.forEachIndexed { index, (source, label, icon) ->
                    SegmentedButton(
                        selected = settings.themeSource == source,
                        onClick = { onSelectSource(source) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = sources.size),
                        modifier = Modifier.testTag("theme_source_${source.name.lowercase()}"),
                        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    ) { Text(label) }
                }
            }
        }

        when (settings.themeSource) {
            ThemeSource.PRESET -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sleek Material You Presets", style = MaterialTheme.typography.labelLarge)
                    SaguaroPresets.all.forEach { preset ->
                        val selected = settings.selectedPresetId == preset.id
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
                                .clickable { onSelectPreset(preset.id) }
                                .testTag("preset_card_${preset.id}")
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    },
                                    shape = MaterialTheme.shapes.medium
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                    listOf(preset.seedColor, preset.secondaryAccent, preset.tertiaryAccent).forEach { swatch ->
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                                .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = preset.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected preset",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ThemeSource.WALLPAPER -> {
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
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Wallpaper Color Extraction", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Syncs with system Monet colors on Android 12+ and extracts live WallpaperColors tonal palettes on Android 10–11 without storage permissions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val wp = settings.wallpaperPalette
                        if (wp.isAvailable && wp.primaryArgb != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                listOfNotNull(wp.primaryArgb, wp.secondaryArgb, wp.tertiaryArgb).forEach { argb ->
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    )
                                }
                                Text(
                                    text = "Detected from device wallpaper",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            Text(
                                text = "Wallpaper colors unavailable. Using active fallback tonal palette.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        FilledTonalButton(
                            onClick = onRefreshWallpaper,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sync_wallpaper_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Re-sync Wallpaper Colors")
                        }
                    }
                }
            }

            ThemeSource.CUSTOM -> {
                val hsl = remember(settings.customSeedArgb) {
                    FloatArray(3).also { ColorUtils.colorToHSL(settings.customSeedArgb, it) }
                }
                var hue by remember(settings.customSeedArgb) { mutableFloatStateOf(hsl[0]) }
                var sat by remember(settings.customSeedArgb) { mutableFloatStateOf(hsl[1].coerceIn(0.25f, 0.90f)) }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Custom Seed Color", style = MaterialTheme.typography.labelLarge)
                    val quickSeeds = listOf(
                        0xFF2C5E6B.toInt() to "Slate",
                        0xFF2D4F9E.toInt() to "Indigo",
                        0xFF186A4B.toInt() to "Pine",
                        0xFF8A6518.toInt() to "Gold",
                        0xFFB44B34.toInt() to "Coral",
                        0xFF6D458E.toInt() to "Plum"
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickSeeds.forEach { (argb, label) ->
                            FilterChip(
                                selected = settings.customSeedArgb == argb,
                                onClick = { onSelectCustomSeed(argb) },
                                label = { Text(label) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                    )
                                }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Red,
                                        Color.Yellow,
                                        Color.Green,
                                        Color.Cyan,
                                        Color.Blue,
                                        Color.Magenta,
                                        Color.Red
                                    )
                                )
                            )
                    )
                    Slider(
                        value = hue,
                        onValueChange = {
                            hue = it
                            onSelectCustomSeed(ColorUtils.HSLToColor(floatArrayOf(hue, sat, 0.44f)))
                        },
                        valueRange = 0f..360f,
                        modifier = Modifier.testTag("custom_hue_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Chroma Intensity", style = MaterialTheme.typography.labelMedium)
                        Text("${(sat * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    }
                    Slider(
                        value = sat,
                        onValueChange = {
                            sat = it
                            onSelectCustomSeed(ColorUtils.HSLToColor(floatArrayOf(hue, sat, 0.44f)))
                        },
                        valueRange = 0.2f..0.92f,
                        modifier = Modifier.testTag("custom_saturation_slider")
                    )
                }
            }
        }

        // Live active tonal tokens preview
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Active Tonal Tokens",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.secondary,
                        MaterialTheme.colorScheme.tertiary,
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    ).forEach { tokenColor ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(tokenColor)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonaEditorDialog(
    initial: PromptPresetEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Float, Int, Int) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var systemPrompt by remember { mutableStateOf(initial?.systemPrompt ?: "") }
    var temperature by remember { mutableFloatStateOf(initial?.temperature ?: 0.6f) }
    var topK by remember { mutableIntStateOf(initial?.topK ?: 40) }
    var contextSize by remember { mutableIntStateOf(initial?.contextSize ?: 1024) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Local Persona" else "Edit Persona") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Persona Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Short Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text("System Prompt") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Temperature: ${String.format(Locale.US, "%.2f", temperature)}", style = MaterialTheme.typography.labelMedium)
                Slider(value = temperature, onValueChange = { temperature = it }, valueRange = 0f..1.4f)
                Text("Top-K: $topK", style = MaterialTheme.typography.labelMedium)
                Slider(value = topK.toFloat(), onValueChange = { topK = it.toInt() }, valueRange = 5f..100f)
                Text("Context Size: $contextSize tokens", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = contextSize.toFloat(),
                    onValueChange = { contextSize = ((it.toInt() / 256) * 256).coerceAtLeast(512) },
                    valueRange = 512f..2048f
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && systemPrompt.isNotBlank(),
                onClick = { onSave(name, description, systemPrompt, temperature, topK, contextSize) }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
