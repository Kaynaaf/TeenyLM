package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val SaguaroShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SaguaroTheme(
    settings: ThemeSettings = ThemeSettings(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val darkTheme = when (settings.appearanceMode) {
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
    }

    val colorScheme = when (settings.themeSource) {
        ThemeSource.WALLPAPER -> {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                }
                settings.wallpaperPalette.primaryArgb != null -> {
                    TonalPaletteGenerator.buildColorScheme(
                        seedColor = Color(settings.wallpaperPalette.primaryArgb),
                        secondarySeed = settings.wallpaperPalette.secondaryArgb?.let { Color(it) },
                        tertiarySeed = settings.wallpaperPalette.tertiaryArgb?.let { Color(it) },
                        darkTheme = darkTheme
                    )
                }
                else -> {
                    val fallbackPreset = SaguaroPresets.byId(settings.selectedPresetId)
                    TonalPaletteGenerator.buildColorScheme(
                        seedColor = fallbackPreset.seedColor,
                        secondarySeed = fallbackPreset.secondaryAccent,
                        tertiarySeed = fallbackPreset.tertiaryAccent,
                        darkTheme = darkTheme
                    )
                }
            }
        }
        ThemeSource.CUSTOM -> {
            TonalPaletteGenerator.buildColorScheme(
                seedColor = Color(settings.customSeedArgb),
                darkTheme = darkTheme
            )
        }
        ThemeSource.PRESET -> {
            val preset = SaguaroPresets.byId(settings.selectedPresetId)
            TonalPaletteGenerator.buildColorScheme(
                seedColor = preset.seedColor,
                secondarySeed = preset.secondaryAccent,
                tertiarySeed = preset.tertiaryAccent,
                darkTheme = darkTheme
            )
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SaguaroTypography,
        shapes = SaguaroShapes,
        content = content
    )
}
