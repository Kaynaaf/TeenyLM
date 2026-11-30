package com.example.data.local

import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.SaguaroPresets
import com.example.ui.theme.ThemeSettings
import com.example.ui.theme.ThemeSource
import com.example.ui.theme.TonalPaletteGenerator
import com.example.ui.theme.WallpaperPaletteSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "saguaro_theme_prefs")

class ThemeRepository(private val context: Context) {

    private object Keys {
        val THEME_SOURCE = stringPreferencesKey("theme_source")
        val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
        val PRESET_ID = stringPreferencesKey("selected_preset_id")
        val CUSTOM_SEED = intPreferencesKey("custom_seed_argb")
    }

    private val wallpaperFlow = MutableStateFlow(TonalPaletteGenerator.extractWallpaperColors(context))

    init {
        registerWallpaperListener()
    }

    private fun registerWallpaperListener() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                val wm = WallpaperManager.getInstance(context)
                wm.addOnColorsChangedListener(
                    { colors, _ ->
                        if (colors != null) {
                            wallpaperFlow.value = WallpaperPaletteSnapshot(
                                primaryArgb = colors.primaryColor.toArgb(),
                                secondaryArgb = colors.secondaryColor?.toArgb(),
                                tertiaryArgb = colors.tertiaryColor?.toArgb(),
                                isAvailable = true
                            )
                        }
                    },
                    Handler(Looper.getMainLooper())
                )
            }
        } catch (_: Throwable) {
            // Safe fallback when system wallpaper service is unavailable
        }
    }

    val themeSettings: Flow<ThemeSettings> = combine(
        context.themeDataStore.data.map { prefs ->
            val source = prefs[Keys.THEME_SOURCE]?.let { runCatching { ThemeSource.valueOf(it) }.getOrNull() }
                ?: ThemeSource.PRESET
            val appearance = prefs[Keys.APPEARANCE_MODE]?.let { runCatching { AppearanceMode.valueOf(it) }.getOrNull() }
                ?: AppearanceMode.SYSTEM
            val presetId = prefs[Keys.PRESET_ID] ?: SaguaroPresets.NordicSlate.id
            val customSeed = prefs[Keys.CUSTOM_SEED] ?: 0xFF2C5E6B.toInt()
            ThemeSettings(
                themeSource = source,
                appearanceMode = appearance,
                selectedPresetId = presetId,
                customSeedArgb = customSeed
            )
        },
        wallpaperFlow
    ) { prefsSettings, wallpaper ->
        prefsSettings.copy(wallpaperPalette = wallpaper)
    }

    fun refreshWallpaperColors() {
        wallpaperFlow.value = TonalPaletteGenerator.extractWallpaperColors(context)
    }

    suspend fun setThemeSource(source: ThemeSource) {
        if (source == ThemeSource.WALLPAPER) {
            refreshWallpaperColors()
        }
        context.themeDataStore.edit { it[Keys.THEME_SOURCE] = source.name }
    }

    suspend fun setAppearanceMode(mode: AppearanceMode) {
        context.themeDataStore.edit { it[Keys.APPEARANCE_MODE] = mode.name }
    }

    suspend fun selectPreset(presetId: String) {
        context.themeDataStore.edit {
            it[Keys.PRESET_ID] = presetId
            it[Keys.THEME_SOURCE] = ThemeSource.PRESET.name
        }
    }

    suspend fun setCustomSeed(argb: Int) {
        context.themeDataStore.edit {
            it[Keys.CUSTOM_SEED] = argb
            it[Keys.THEME_SOURCE] = ThemeSource.CUSTOM.name
        }
    }
}
