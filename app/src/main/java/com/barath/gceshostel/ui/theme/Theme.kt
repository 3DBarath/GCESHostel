@file:OptIn(
    ExperimentalMaterial3Api::class,
)

package com.barath.gceshostel.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val DarkColorScheme = darkColorScheme(
    primary = MaleDarkPrimary,
    onPrimary = Color(0xFF003258),
    primaryContainer = Color(0xFF00497D),
    onPrimaryContainer = Color(0xFFD1E4FF),
    inversePrimary = MaleLightPrimary,

    secondary = MaleDarkSecondary,
    onSecondary = Color(0xFF00354A),
    secondaryContainer = Color(0xFF004D6A),
    onSecondaryContainer = Color(0xFFC7E7FF),

    tertiary = MaleDarkTertiary,
    onTertiary = Color(0xFF332D41),
    tertiaryContainer = Color(0xFF4A4458),
    onTertiaryContainer = Color(0xFFE8DEFF),

    background = MaleDarkBackground,
    onBackground = Color(0xFFE2E2E6),
    surface = MaleDarkSurface,
    onSurface = Color(0xFFE2E2E6),
    surfaceVariant = Color(0xFF43474E),
    onSurfaceVariant = Color(0xFFC3C7CF),
    surfaceTint = MaleDarkPrimary,
    inverseSurface = Color(0xFFE2E2E6),
    inverseOnSurface = Color(0xFF2E3033),

    error = MaleDarkError,
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    outline = Color(0xFF8D9199),
    outlineVariant = Color(0xFF43474E),
    scrim = Color.Black,

    surfaceBright = Color(0xFF37393C),
    surfaceDim = Color(0xFF111318),
    surfaceContainer = Color(0xFF1D2024),
    surfaceContainerHigh = Color(0xFF282A2F),
    surfaceContainerHighest = Color(0xFF33353A),
    surfaceContainerLow = Color(0xFF191C20),
    surfaceContainerLowest = Color(0xFF0C0E13),
)

val LightColorScheme = lightColorScheme(
    primary = MaleLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1E4FF),
    onPrimaryContainer = Color(0xFF001D36),
    inversePrimary = MaleDarkPrimary,

    secondary = MaleLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC7E7FF),
    onSecondaryContainer = Color(0xFF001E2E),

    tertiary = MaleLightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE8DEFF),
    onTertiaryContainer = Color(0xFF1E192B),

    background = MaleLightBackground,
    onBackground = Color(0xFF1A1C1E),
    surface = MaleLightSurface,
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFDFE2EB),
    onSurfaceVariant = Color(0xFF43474E),
    surfaceTint = MaleLightPrimary,
    inverseSurface = Color(0xFF2E3033),
    inverseOnSurface = Color(0xFFF1F0F4),

    error = MaleLightError,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),

    outline = Color(0xFF73777F),
    outlineVariant = Color(0xFFC3C7CF),
    scrim = Color.Black,

    surfaceBright = Color(0xFFFAF9FD),
    surfaceDim = Color(0xFFDAD9DD),
    surfaceContainer = Color(0xFFEEEEF2),
    surfaceContainerHigh = Color(0xFFE8E8EC),
    surfaceContainerHighest = Color(0xFFE2E2E6),
    surfaceContainerLow = Color(0xFFF4F3F7),
    surfaceContainerLowest = Color(0xFFFFFFFF),
)


val FemaleDarkColorScheme = darkColorScheme(
    primary = FemaleDarkPrimary,
    onPrimary = Color(0xFF650039),
    primaryContainer = Color(0xFF8D0052),
    onPrimaryContainer = Color(0xFFFFD8E5),

    inversePrimary = FemaleLightPrimary,

    secondary = FemaleDarkSecondary,
    onSecondary = Color(0xFF581333),
    secondaryContainer = Color(0xFF742A4A),
    onSecondaryContainer = Color(0xFFFFD8E4),

    tertiary = FemaleDarkTertiary,
    onTertiary = Color(0xFF492532),
    tertiaryContainer = Color(0xFF633B49),
    onTertiaryContainer = Color(0xFFFFD8E4),

    background = FemaleDarkBackground,
    onBackground = Color(0xFFEBE0E3),
    surface = FemaleDarkSurface,
    onSurface = Color(0xFFEBE0E3),

    surfaceVariant = Color(0xFF514347),
    onSurfaceVariant = Color(0xFFD5C2C7),
    surfaceTint = FemaleDarkPrimary,
    inverseSurface = Color(0xFFEBE0E3),
    inverseOnSurface = Color(0xFF352D30),

    error = FemaleDarkError,
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    outline = Color(0xFF9E8D91),
    outlineVariant = Color(0xFF514347),
    scrim = Color.Black,

    surfaceBright = Color(0xFF41373A),
    surfaceDim = Color(0xFF181215),
    surfaceContainer = Color(0xFF251D20),
    surfaceContainerHigh = Color(0xFF2F282A),
    surfaceContainerHighest = Color(0xFF3A3235),
    surfaceContainerLow = Color(0xFF1F181B),
    surfaceContainerLowest = Color(0xFF120D10),
)

val FemaleLightColorScheme = lightColorScheme(
    primary = FemaleLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD8E5),
    onPrimaryContainer = Color(0xFF3D0020),
    inversePrimary = FemaleDarkPrimary,

    secondary = FemaleLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD8E4),
    onSecondaryContainer = Color(0xFF3A061F),

    tertiary = FemaleLightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD8E4),
    onTertiaryContainer = Color(0xFF31111E),

    background = FemaleLightBackground,
    onBackground = Color(0xFF201A1C),
    surface = FemaleLightSurface,
    onSurface = Color(0xFF201A1C),

    surfaceVariant = Color(0xFFF2DDE2),
    onSurfaceVariant = Color(0xFF514347),
    surfaceTint = FemaleLightPrimary,
    inverseSurface = Color(0xFF352D30),
    inverseOnSurface = Color(0xFFFAEEEF),

    error = FemaleLightError,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),

    outline = Color(0xFF837377),
    outlineVariant = Color(0xFFD5C2C7),
    scrim = Color.Black,

    surfaceBright = Color(0xFFFFF8F8),
    surfaceDim = Color(0xFFE2D6D9),
    surfaceContainer = Color(0xFFF7EBEF),
    surfaceContainerHigh = Color(0xFFF0E5E7),
    surfaceContainerHighest = Color(0xFFEBE0E3),
    surfaceContainerLow = Color(0xFFFDF1F4),
    surfaceContainerLowest = Color(0xFFFFFFFF),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GCESHostelTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isFemale: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        isFemale && darkTheme -> FemaleDarkColorScheme
        isFemale && !darkTheme -> FemaleLightColorScheme

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}