package com.example.ui.theme

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin Material You tonal palette generator compatible with Android 7.0+ (API 24+),
 * ensuring Android 10 (API 29+) gets authentic tonal color schemes from presets,
 * custom seed colors, or WallpaperManager.getWallpaperColors without extra dependencies.
 */
object TonalPaletteGenerator {

    fun extractWallpaperColors(context: Context): WallpaperPaletteSnapshot {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                val wm = WallpaperManager.getInstance(context)
                val colors: WallpaperColors? = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                if (colors != null) {
                    WallpaperPaletteSnapshot(
                        primaryArgb = colors.primaryColor.toArgb(),
                        secondaryArgb = colors.secondaryColor?.toArgb(),
                        tertiaryArgb = colors.tertiaryColor?.toArgb(),
                        isAvailable = true
                    )
                } else {
                    WallpaperPaletteSnapshot(isAvailable = false)
                }
            } else {
                WallpaperPaletteSnapshot(isAvailable = false)
            }
        } catch (_: Throwable) {
            WallpaperPaletteSnapshot(isAvailable = false)
        }
    }

    fun buildColorScheme(
        seedColor: Color,
        secondarySeed: Color? = null,
        tertiarySeed: Color? = null,
        darkTheme: Boolean
    ): ColorScheme {
        val seedArgb = seedColor.toArgb()
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(seedArgb, hsl)
        val baseHue = hsl[0]
        val baseSat = hsl[1].coerceIn(0.28f, 0.85f)

        val secHsl = FloatArray(3)
        if (secondarySeed != null) {
            ColorUtils.colorToHSL(secondarySeed.toArgb(), secHsl)
        } else {
            secHsl[0] = (baseHue + 12f) % 360f
            secHsl[1] = (baseSat * 0.42f).coerceIn(0.14f, 0.36f)
            secHsl[2] = 0.5f
        }

        val terHsl = FloatArray(3)
        if (tertiarySeed != null) {
            ColorUtils.colorToHSL(tertiarySeed.toArgb(), terHsl)
        } else {
            terHsl[0] = (baseHue + 62f) % 360f
            terHsl[1] = (baseSat * 0.72f).coerceIn(0.28f, 0.70f)
            terHsl[2] = 0.5f
        }

        val neutralSat = min(0.10f, max(0.04f, baseSat * 0.14f))
        val neutralVariantSat = min(0.16f, max(0.06f, baseSat * 0.24f))

        fun tone(hue: Float, sat: Float, lightness: Float): Color {
            return Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat.coerceIn(0f, 1f), lightness.coerceIn(0f, 1f))))
        }

        return if (darkTheme) {
            darkColorScheme(
                primary = tone(baseHue, baseSat, 0.76f),
                onPrimary = tone(baseHue, baseSat, 0.16f),
                primaryContainer = tone(baseHue, baseSat * 0.85f, 0.27f),
                onPrimaryContainer = tone(baseHue, baseSat, 0.90f),
                secondary = tone(secHsl[0], secHsl[1], 0.76f),
                onSecondary = tone(secHsl[0], secHsl[1], 0.18f),
                secondaryContainer = tone(secHsl[0], secHsl[1], 0.28f),
                onSecondaryContainer = tone(secHsl[0], secHsl[1], 0.90f),
                tertiary = tone(terHsl[0], terHsl[1], 0.76f),
                onTertiary = tone(terHsl[0], terHsl[1], 0.18f),
                tertiaryContainer = tone(terHsl[0], terHsl[1], 0.28f),
                onTertiaryContainer = tone(terHsl[0], terHsl[1], 0.92f),
                background = tone(baseHue, neutralSat, 0.065f),
                onBackground = tone(baseHue, neutralSat, 0.91f),
                surface = tone(baseHue, neutralSat, 0.075f),
                onSurface = tone(baseHue, neutralSat, 0.91f),
                surfaceVariant = tone(baseHue, neutralVariantSat, 0.22f),
                onSurfaceVariant = tone(baseHue, neutralVariantSat, 0.76f),
                surfaceContainerLowest = tone(baseHue, neutralSat, 0.045f),
                surfaceContainerLow = tone(baseHue, neutralSat, 0.095f),
                surfaceContainer = tone(baseHue, neutralSat, 0.125f),
                surfaceContainerHigh = tone(baseHue, neutralSat, 0.160f),
                surfaceContainerHighest = tone(baseHue, neutralSat, 0.200f),
                outline = tone(baseHue, neutralVariantSat, 0.48f),
                outlineVariant = tone(baseHue, neutralVariantSat, 0.24f),
                error = Color(0xFFFFB4AB),
                onError = Color(0xFF690005),
                errorContainer = Color(0xFF93000A),
                onErrorContainer = Color(0xFFFFDAD6)
            )
        } else {
            lightColorScheme(
                primary = tone(baseHue, baseSat, 0.36f),
                onPrimary = Color.White,
                primaryContainer = tone(baseHue, baseSat * 0.78f, 0.88f),
                onPrimaryContainer = tone(baseHue, baseSat, 0.12f),
                secondary = tone(secHsl[0], secHsl[1], 0.38f),
                onSecondary = Color.White,
                secondaryContainer = tone(secHsl[0], secHsl[1], 0.89f),
                onSecondaryContainer = tone(secHsl[0], secHsl[1], 0.14f),
                tertiary = tone(terHsl[0], terHsl[1], 0.40f),
                onTertiary = Color.White,
                tertiaryContainer = tone(terHsl[0], terHsl[1], 0.89f),
                onTertiaryContainer = tone(terHsl[0], terHsl[1], 0.14f),
                background = tone(baseHue, neutralSat, 0.975f),
                onBackground = tone(baseHue, neutralSat, 0.11f),
                surface = tone(baseHue, neutralSat, 0.975f),
                onSurface = tone(baseHue, neutralSat, 0.11f),
                surfaceVariant = tone(baseHue, neutralVariantSat, 0.89f),
                onSurfaceVariant = tone(baseHue, neutralVariantSat, 0.30f),
                surfaceContainerLowest = Color.White,
                surfaceContainerLow = tone(baseHue, neutralSat, 0.955f),
                surfaceContainer = tone(baseHue, neutralSat, 0.930f),
                surfaceContainerHigh = tone(baseHue, neutralSat, 0.905f),
                surfaceContainerHighest = tone(baseHue, neutralSat, 0.880f),
                outline = tone(baseHue, neutralVariantSat, 0.48f),
                outlineVariant = tone(baseHue, neutralVariantSat, 0.80f),
                error = Color(0xFFBA1A1A),
                onError = Color.White,
                errorContainer = Color(0xFFFFDAD6),
                onErrorContainer = Color(0xFF410002)
            )
        }
    }
}
