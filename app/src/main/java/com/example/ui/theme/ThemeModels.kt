package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class ThemeSource {
    PRESET,
    WALLPAPER,
    CUSTOM
}

enum class AppearanceMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class ThemePreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val seedColor: Color,
    val secondaryAccent: Color,
    val tertiaryAccent: Color
)

object SaguaroPresets {
    val NordicSlate = ThemePreset(
        id = "nordic_slate",
        name = "Nordic Slate",
        subtitle = "Crisp slate teal & brushed graphite",
        seedColor = Color(0xFF2C5E6B),
        secondaryAccent = Color(0xFF4A626A),
        tertiaryAccent = Color(0xFF8B6B4A)
    )
    val ObsidianGold = ThemePreset(
        id = "obsidian_gold",
        name = "Obsidian Gold",
        subtitle = "Deep charcoal ink & warm amber",
        seedColor = Color(0xFF8A6518),
        secondaryAccent = Color(0xFF55524B),
        tertiaryAccent = Color(0xFF2B6B60)
    )
    val CoastalIndigo = ThemePreset(
        id = "coastal_indigo",
        name = "Coastal Indigo",
        subtitle = "Ocean cobalt & seafoam mint",
        seedColor = Color(0xFF2D4F9E),
        secondaryAccent = Color(0xFF4F5D78),
        tertiaryAccent = Color(0xFF1E7A6D)
    )
    val AlpinePine = ThemePreset(
        id = "alpine_pine",
        name = "Alpine Pine",
        subtitle = "Forest emerald & copper bronze",
        seedColor = Color(0xFF186A4B),
        secondaryAccent = Color(0xFF436556),
        tertiaryAccent = Color(0xFF9C5C38)
    )
    val EmberCoral = ThemePreset(
        id = "ember_coral",
        name = "Ember Coral",
        subtitle = "Warm terracotta & oasis teal",
        seedColor = Color(0xFFB44B34),
        secondaryAccent = Color(0xFF78574E),
        tertiaryAccent = Color(0xFF2C6B74)
    )
    val VelvetPlum = ThemePreset(
        id = "velvet_plum",
        name = "Velvet Plum",
        subtitle = "Editorial plum & rose quartz",
        seedColor = Color(0xFF6D458E),
        secondaryAccent = Color(0xFF645970),
        tertiaryAccent = Color(0xFF9E4A6C)
    )
    val MonochromeInk = ThemePreset(
        id = "monochrome_ink",
        name = "Monochrome Ink",
        subtitle = "Neutral stone & crisp silver",
        seedColor = Color(0xFF4B5056),
        secondaryAccent = Color(0xFF5E6268),
        tertiaryAccent = Color(0xFF3B6E78)
    )

    val all: List<ThemePreset> = listOf(
        NordicSlate,
        ObsidianGold,
        CoastalIndigo,
        AlpinePine,
        EmberCoral,
        VelvetPlum,
        MonochromeInk
    )

    fun byId(id: String): ThemePreset = all.firstOrNull { it.id == id } ?: NordicSlate
}

data class WallpaperPaletteSnapshot(
    val primaryArgb: Int? = null,
    val secondaryArgb: Int? = null,
    val tertiaryArgb: Int? = null,
    val isAvailable: Boolean = false
)

data class ThemeSettings(
    val themeSource: ThemeSource = ThemeSource.PRESET,
    val appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    val selectedPresetId: String = SaguaroPresets.NordicSlate.id,
    val customSeedArgb: Int = 0xFF2C5E6B.toInt(),
    val wallpaperPalette: WallpaperPaletteSnapshot = WallpaperPaletteSnapshot()
)
