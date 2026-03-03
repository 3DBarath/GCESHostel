package com.barath.gceshostel.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

sealed class ThemeOverride {
    data object SystemDefault : ThemeOverride()
    data object ForceMaleLight : ThemeOverride()
    data object ForceMaleDark : ThemeOverride()
    data object ForceFemaleLight : ThemeOverride()
    data object ForceFemaleDark : ThemeOverride()
    data class CustomTheme(val colorScheme: ColorScheme, val isDark: Boolean, val seedName: String) : ThemeOverride()
}

@Singleton
class ThemeManager @Inject constructor() {
    private val _themeOverride = MutableStateFlow<ThemeOverride>(ThemeOverride.SystemDefault)
    val themeOverride: StateFlow<ThemeOverride> = _themeOverride

    fun setOverride(override: ThemeOverride) {
        _themeOverride.value = override
    }

    fun generateThemeFromColor(baseColor: Color, isDark: Boolean) {
        val hsl = FloatArray(3)
        androidx.core.graphics.ColorUtils.colorToHSL(baseColor.toArgb(), hsl)
        val hue = hsl[0]

        val colorScheme = if (isDark) generateDarkPalette(hue) else generateLightPalette(hue)

        val hexString = String.format("#%06X", 0xFFFFFF and baseColor.toArgb())
        _themeOverride.value = ThemeOverride.CustomTheme(colorScheme, isDark, "Custom $hexString")
    }

    private fun generateLightPalette(hue: Float): ColorScheme {
        return lightColorScheme(
            primary = hslToColor(hue, 0.7f, 0.4f),
            onPrimary = Color.White,
            primaryContainer = hslToColor(hue, 0.8f, 0.9f),
            onPrimaryContainer = hslToColor(hue, 0.9f, 0.1f),
            secondary = hslToColor((hue + 30) % 360, 0.5f, 0.4f),
            onSecondary = Color.White,
            secondaryContainer = hslToColor((hue + 30) % 360, 0.5f, 0.9f),
            onSecondaryContainer = hslToColor((hue + 30) % 360, 0.8f, 0.1f),
            tertiary = hslToColor((hue + 60) % 360, 0.5f, 0.4f),
            onTertiary = Color.White,
            tertiaryContainer = hslToColor((hue + 60) % 360, 0.5f, 0.9f),
            onTertiaryContainer = hslToColor((hue + 60) % 360, 0.8f, 0.1f),
            background = hslToColor(hue, 0.1f, 0.98f),
            onBackground = Color(0xFF1C1B1F),
            surface = hslToColor(hue, 0.1f, 0.98f),
            onSurface = Color(0xFF1C1B1F),
        )
    }

    private fun generateDarkPalette(hue: Float): ColorScheme {
        return darkColorScheme(
            primary = hslToColor(hue, 0.7f, 0.8f),
            onPrimary = hslToColor(hue, 0.7f, 0.2f),
            primaryContainer = hslToColor(hue, 0.8f, 0.3f),
            onPrimaryContainer = hslToColor(hue, 0.8f, 0.9f),
            secondary = hslToColor((hue + 30) % 360, 0.5f, 0.8f),
            onSecondary = hslToColor((hue + 30) % 360, 0.5f, 0.2f),
            secondaryContainer = hslToColor((hue + 30) % 360, 0.5f, 0.3f),
            onSecondaryContainer = hslToColor((hue + 30) % 360, 0.5f, 0.9f),
            tertiary = hslToColor((hue + 60) % 360, 0.5f, 0.8f),
            onTertiary = hslToColor((hue + 60) % 360, 0.5f, 0.2f),
            tertiaryContainer = hslToColor((hue + 60) % 360, 0.5f, 0.3f),
            onTertiaryContainer = hslToColor((hue + 60) % 360, 0.5f, 0.9f),
            background = hslToColor(hue, 0.1f, 0.08f),
            onBackground = Color(0xFFE6E1E5),
            surface = hslToColor(hue, 0.1f, 0.08f),
            onSurface = Color(0xFFE6E1E5),
        )
    }

    private fun hslToColor(h: Float, s: Float, l: Float): Color {
        val c = (1 - kotlin.math.abs(2 * l - 1)) * s
        val x = c * (1 - kotlin.math.abs((h / 60f) % 2 - 1))
        val m = l - c / 2
        var r = 0f;
        var g = 0f;
        var b = 0f
        when {
            h < 60 -> {
                r = c; g = x; b = 0f
            }

            h < 120 -> {
                r = x; g = c; b = 0f
            }

            h < 180 -> {
                r = 0f; g = c; b = x
            }

            h < 240 -> {
                r = 0f; g = x; b = c
            }

            h < 300 -> {
                r = x; g = 0f; b = c
            }

            else -> {
                r = c; g = 0f; b = x
            }
        }
        return Color(r + m, g + m, b + m)
    }
}
