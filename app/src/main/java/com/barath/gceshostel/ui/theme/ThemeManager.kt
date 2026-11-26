package com.barath.gceshostel.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.firebase.crashlytics.FirebaseCrashlytics
import javax.inject.Inject
import javax.inject.Singleton

sealed class ThemeOverride {
    data object SystemDefault : ThemeOverride()
    data object ForceLight : ThemeOverride()
    data object ForceDark : ThemeOverride()
    data object ForceMaleLight : ThemeOverride()
    data object ForceMaleDark : ThemeOverride()
    data object ForceFemaleLight : ThemeOverride()
    data object ForceFemaleDark : ThemeOverride()
    data class CustomTheme(val colorScheme: ColorScheme, val isDark: Boolean, val seedName: String) : ThemeOverride()
}

@Singleton
class ThemeManager @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val THEME_KEY = stringPreferencesKey("theme_override")
    private val scope = CoroutineScope(Dispatchers.IO)
    
    private val _themeOverride = MutableStateFlow<ThemeOverride>(ThemeOverride.SystemDefault)
    val themeOverride: StateFlow<ThemeOverride> = _themeOverride

    init {
        scope.launch {
            try {
                val prefs = dataStore.data.firstOrNull()
                val themeStr = prefs?.get(THEME_KEY)
                if (themeStr != null) {
                    _themeOverride.value = parseThemeString(themeStr)
                }
            } catch (e: Exception) {
                runCatching {
                    FirebaseCrashlytics.getInstance().log("Theme: Failed to read theme preference from DataStore")
                    FirebaseCrashlytics.getInstance().recordException(e)
                }
                e.printStackTrace()
            }
        }
    }

    fun setOverride(override: ThemeOverride) {
        _themeOverride.value = override
        scope.launch {
            try {
                dataStore.edit { prefs ->
                    prefs[THEME_KEY] = serializeTheme(override)
                }
            } catch (e: Exception) {
                runCatching {
                    FirebaseCrashlytics.getInstance().log("Theme: Failed to save theme preference: ${serializeTheme(override)}")
                    FirebaseCrashlytics.getInstance().recordException(e)
                }
                e.printStackTrace()
            }
        }
    }

    private fun serializeTheme(override: ThemeOverride): String {
        return when (override) {
            ThemeOverride.SystemDefault -> "SYSTEM"
            ThemeOverride.ForceLight -> "LIGHT"
            ThemeOverride.ForceDark -> "DARK"
            ThemeOverride.ForceMaleLight -> "MALE_LIGHT"
            ThemeOverride.ForceMaleDark -> "MALE_DARK"
            ThemeOverride.ForceFemaleLight -> "FEMALE_LIGHT"
            ThemeOverride.ForceFemaleDark -> "FEMALE_DARK"
            is ThemeOverride.CustomTheme -> {
                val hex = override.seedName.replace("Custom ", "")
                "CUSTOM_${hex}_${override.isDark}"
            }
        }
    }

    private fun parseThemeString(str: String): ThemeOverride {
        return when {
            str == "LIGHT" -> ThemeOverride.ForceLight
            str == "DARK" -> ThemeOverride.ForceDark
            str == "MALE_LIGHT" -> ThemeOverride.ForceMaleLight
            str == "MALE_DARK" -> ThemeOverride.ForceMaleDark
            str == "FEMALE_LIGHT" -> ThemeOverride.ForceFemaleLight
            str == "FEMALE_DARK" -> ThemeOverride.ForceFemaleDark
            str.startsWith("CUSTOM_") -> {
                try {
                    val parts = str.split("_")
                    val hex = parts[1]
                    val isDark = parts[2].toBoolean()
                    val color = Color(android.graphics.Color.parseColor(hex))
                    
                    val hsl = FloatArray(3)
                    androidx.core.graphics.ColorUtils.colorToHSL(color.toArgb(), hsl)
                    val colorScheme = generateColorScheme(hsl[0], hsl[1], isDark)
                    
                    ThemeOverride.CustomTheme(colorScheme, isDark, "Custom $hex")
                } catch (e: Exception) {
                    runCatching {
                        FirebaseCrashlytics.getInstance().log("Theme: Critical failure parsing custom theme string: '$str'")
                        FirebaseCrashlytics.getInstance().recordException(e)
                    }
                    ThemeOverride.SystemDefault
                }
            }
            else -> ThemeOverride.SystemDefault
        }
    }

    fun generateThemeFromColor(baseColor: Color, isDark: Boolean) {
        val hsl = FloatArray(3)
        androidx.core.graphics.ColorUtils.colorToHSL(baseColor.toArgb(), hsl)
        val hue = hsl[0]
        val saturation = hsl[1]

        val colorScheme = generateColorScheme(hue, saturation, isDark)

        val hexString = String.format("#%06X", 0xFFFFFF and baseColor.toArgb())
        val newTheme = ThemeOverride.CustomTheme(colorScheme, isDark, "Custom $hexString")
        setOverride(newTheme)
    }

    private fun generateColorScheme(hue: Float, baseSaturation: Float, isDark: Boolean): ColorScheme {
        return if (isDark) {
            darkColorScheme(
                primary = hslToColor(hue, baseSaturation.coerceAtLeast(0.4f), 0.8f),
                onPrimary = hslToColor(hue, baseSaturation, 0.2f),
                primaryContainer = hslToColor(hue, baseSaturation, 0.3f),
                onPrimaryContainer = hslToColor(hue, baseSaturation, 0.9f),
                secondary = hslToColor((hue + 15) % 360, baseSaturation * 0.3f, 0.7f),
                onSecondary = hslToColor((hue + 15) % 360, baseSaturation * 0.3f, 0.1f),
                secondaryContainer = hslToColor((hue + 15) % 360, baseSaturation * 0.3f, 0.25f),
                onSecondaryContainer = hslToColor((hue + 15) % 360, baseSaturation * 0.3f, 0.85f),
                tertiary = hslToColor((hue + 60) % 360, baseSaturation * 0.5f, 0.75f),
                onTertiary = hslToColor((hue + 60) % 360, baseSaturation * 0.5f, 0.15f),
                tertiaryContainer = hslToColor((hue + 60) % 360, baseSaturation * 0.5f, 0.25f),
                onTertiaryContainer = hslToColor((hue + 60) % 360, baseSaturation * 0.5f, 0.85f),
                background = hslToColor(hue, 0.04f, 0.08f),
                onBackground = hslToColor(hue, 0.04f, 0.9f),
                surface = hslToColor(hue, 0.04f, 0.08f),
                onSurface = hslToColor(hue, 0.04f, 0.9f),
                surfaceVariant = hslToColor(hue, 0.08f, 0.22f),
                onSurfaceVariant = hslToColor(hue, 0.08f, 0.8f),
                outline = hslToColor(hue, 0.08f, 0.5f),
                outlineVariant = hslToColor(hue, 0.08f, 0.3f),
                surfaceContainerLowest = hslToColor(hue, 0.04f, 0.04f),
                surfaceContainerLow = hslToColor(hue, 0.04f, 0.10f),
                surfaceContainer = hslToColor(hue, 0.04f, 0.12f),
                surfaceContainerHigh = hslToColor(hue, 0.04f, 0.15f),
                surfaceContainerHighest = hslToColor(hue, 0.04f, 0.18f),
            )
        } else {
            val primary = hslToColor(hue, baseSaturation.coerceAtLeast(0.5f), 0.4f)
            val secondary = hslToColor((hue + 15) % 360, baseSaturation * 0.4f, 0.45f)
            val tertiary = hslToColor((hue + 60) % 360, baseSaturation * 0.6f, 0.45f)
            lightColorScheme(
                primary = primary,
                onPrimary = contrastOnColor(primary),
                primaryContainer = hslToColor(hue, baseSaturation * 0.8f, 0.9f),
                onPrimaryContainer = hslToColor(hue, baseSaturation, 0.1f),
                secondary = secondary,
                onSecondary = contrastOnColor(secondary),
                secondaryContainer = hslToColor((hue + 15) % 360, baseSaturation * 0.35f, 0.92f),
                onSecondaryContainer = hslToColor((hue + 15) % 360, baseSaturation * 0.5f, 0.1f),
                tertiary = tertiary,
                onTertiary = contrastOnColor(tertiary),
                tertiaryContainer = hslToColor((hue + 60) % 360, baseSaturation * 0.5f, 0.92f),
                onTertiaryContainer = hslToColor((hue + 60) % 360, baseSaturation * 0.6f, 0.1f),
                background = hslToColor(hue, 0.03f, 0.99f),
                onBackground = Color(0xFF1C1B1F),
                surface = hslToColor(hue, 0.03f, 0.99f),
                onSurface = Color(0xFF1C1B1F),
                surfaceVariant = hslToColor(hue, 0.08f, 0.94f),
                onSurfaceVariant = hslToColor(hue, 0.08f, 0.25f),
                outline = hslToColor(hue, 0.08f, 0.45f),
                outlineVariant = hslToColor(hue, 0.08f, 0.8f),
                surfaceContainerLowest = Color.White,
                surfaceContainerLow = hslToColor(hue, 0.03f, 0.96f),
                surfaceContainer = hslToColor(hue, 0.03f, 0.94f),
                surfaceContainerHigh = hslToColor(hue, 0.03f, 0.92f),
                surfaceContainerHighest = hslToColor(hue, 0.03f, 0.90f),
            )
        }
    }

    private fun contrastOnColor(background: Color): Color {
        val bgArgb = background.toArgb()
        val whiteContrast = androidx.core.graphics.ColorUtils.calculateContrast(android.graphics.Color.WHITE, bgArgb)
        val darkInk = Color(0xFF1A1C1E)
        val darkContrast = androidx.core.graphics.ColorUtils.calculateContrast(darkInk.toArgb(), bgArgb)
        return if (whiteContrast >= 4.5 || whiteContrast >= darkContrast) Color.White else darkInk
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
