@file:OptIn(
    ExperimentalMaterial3Api::class,
)

package com.barath.gceshostel.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext

val DarkColorScheme = darkColorScheme(
    primary            = MaleDarkPrimary,
    onPrimary          = MaleDarkOnPrimary,
    primaryContainer   = MaleDarkPrimaryContainer,
    onPrimaryContainer = MaleDarkOnPrimaryContainer,
    inversePrimary     = MaleLightPrimary,

    secondary            = MaleDarkSecondary,
    onSecondary          = MaleDarkOnSecondary,
    secondaryContainer   = MaleDarkSecondaryContainer,
    onSecondaryContainer = MaleDarkOnSecondaryContainer,

    tertiary            = MaleDarkTertiary,
    onTertiary          = MaleDarkOnTertiary,
    tertiaryContainer   = MaleDarkTertiaryContainer,
    onTertiaryContainer = MaleDarkOnTertiaryContainer,

    background   = MaleDarkBackground,
    onBackground = MaleDarkOnBackground,
    surface      = MaleDarkSurface,
    onSurface    = MaleDarkOnSurface,
    surfaceVariant      = MaleDarkSurfaceVariant,
    onSurfaceVariant    = MaleDarkOnSurfaceVariant,
    surfaceTint         = MaleDarkPrimary,
    inverseSurface      = MaleLightSurface,
    inverseOnSurface    = MaleLightOnSurface,

    error            = Color(0xFFFFB4AB),
    onError          = Color(0xFF690005),
    errorContainer   = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    outline        = MaleDarkOutline,
    outlineVariant = MaleDarkSurfaceVariant,
    scrim          = Color.Black,
    surfaceBright            = MaleDarkSurfaceBright,
    surfaceDim               = MaleDarkSurfaceDim,
    surfaceContainer         = MaleDarkSurfaceContainer,
    surfaceContainerHigh     = MaleDarkSurfaceContainerHigh,
    surfaceContainerHighest  = MaleDarkSurfaceContainerHighest,
    surfaceContainerLow      = MaleDarkSurfaceContainerLow,
    surfaceContainerLowest   = MaleDarkSurfaceContainerLowest,
)

val LightColorScheme = lightColorScheme(
    primary            = MaleLightPrimary,
    onPrimary          = MaleLightOnPrimary,
    primaryContainer   = MaleLightPrimaryContainer,
    onPrimaryContainer = MaleLightOnPrimaryContainer,
    inversePrimary     = MaleDarkPrimary,

    secondary            = MaleLightSecondary,
    onSecondary          = MaleLightOnSecondary,
    secondaryContainer   = MaleLightSecondaryContainer,
    onSecondaryContainer = MaleLightOnSecondaryContainer,

    tertiary            = MaleLightTertiary,
    onTertiary          = MaleLightOnTertiary,
    tertiaryContainer   = MaleLightTertiaryContainer,
    onTertiaryContainer = MaleLightOnTertiaryContainer,

    background   = MaleLightBackground,
    onBackground = MaleLightOnBackground,
    surface      = MaleLightSurface,
    onSurface    = MaleLightOnSurface,
    surfaceVariant      = MaleLightSurfaceVariant,
    onSurfaceVariant    = MaleLightOnSurfaceVariant,
    surfaceTint         = MaleLightPrimary,
    inverseSurface      = MaleDarkSurface,
    inverseOnSurface    = MaleDarkOnSurface,

    error            = Color(0xFFBA1A1A),
    onError          = Color.White,
    errorContainer   = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),

    outline        = MaleLightOutline,
    outlineVariant = MaleLightSurfaceVariant,
    scrim          = Color.Black,
    surfaceBright            = MaleLightSurfaceBright,
    surfaceDim               = MaleLightSurfaceDim,
    surfaceContainer         = MaleLightSurfaceContainer,
    surfaceContainerHigh     = MaleLightSurfaceContainerHigh,
    surfaceContainerHighest  = MaleLightSurfaceContainerHighest,
    surfaceContainerLow      = MaleLightSurfaceContainerLow,
    surfaceContainerLowest   = MaleLightSurfaceContainerLowest,
)

val FemaleDarkColorScheme = darkColorScheme(
    primary            = FemaleDarkPrimary,
    onPrimary          = FemaleDarkOnPrimary,
    primaryContainer   = FemaleDarkPrimaryContainer,
    onPrimaryContainer = FemaleDarkOnPrimaryContainer,
    inversePrimary     = FemaleLightPrimary,

    secondary            = FemaleDarkSecondary,
    onSecondary          = FemaleDarkOnSecondary,
    secondaryContainer   = FemaleDarkSecondaryContainer,
    onSecondaryContainer = FemaleDarkOnSecondaryContainer,

    tertiary            = FemaleDarkTertiary,
    onTertiary          = FemaleDarkOnTertiary,
    tertiaryContainer   = FemaleDarkTertiaryContainer,
    onTertiaryContainer = FemaleDarkOnTertiaryContainer,

    background   = FemaleDarkBackground,
    onBackground = FemaleDarkOnBackground,
    surface      = FemaleDarkSurface,
    onSurface    = FemaleDarkOnSurface,
    surfaceVariant      = FemaleDarkSurfaceVariant,
    onSurfaceVariant    = FemaleDarkOnSurfaceVariant,
    surfaceTint         = FemaleDarkPrimary,
    inverseSurface      = FemaleLightSurface,
    inverseOnSurface    = FemaleLightOnSurface,

    error            = Color(0xFFFFB4AB),
    onError          = Color(0xFF690005),
    errorContainer   = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    outline        = FemaleDarkOutline,
    outlineVariant = FemaleDarkSurfaceVariant,
    scrim          = Color.Black,
    surfaceBright            = FemaleDarkSurfaceBright,
    surfaceDim               = FemaleDarkSurfaceDim,
    surfaceContainer         = FemaleDarkSurfaceContainer,
    surfaceContainerHigh     = FemaleDarkSurfaceContainerHigh,
    surfaceContainerHighest  = FemaleDarkSurfaceContainerHighest,
    surfaceContainerLow      = FemaleDarkSurfaceContainerLow,
    surfaceContainerLowest   = FemaleDarkSurfaceContainerLowest,
)

val FemaleLightColorScheme = lightColorScheme(
    primary            = FemaleLightPrimary,
    onPrimary          = FemaleLightOnPrimary,
    primaryContainer   = FemaleLightPrimaryContainer,
    onPrimaryContainer = FemaleLightOnPrimaryContainer,
    inversePrimary     = FemaleDarkPrimary,

    secondary            = FemaleLightSecondary,
    onSecondary          = FemaleLightOnSecondary,
    secondaryContainer   = FemaleLightSecondaryContainer,
    onSecondaryContainer = FemaleLightOnSecondaryContainer,

    tertiary            = FemaleLightTertiary,
    onTertiary          = FemaleLightOnTertiary,
    tertiaryContainer   = FemaleLightTertiaryContainer,
    onTertiaryContainer = FemaleLightOnTertiaryContainer,

    background   = FemaleLightBackground,
    onBackground = FemaleLightOnBackground,
    surface      = FemaleLightSurface,
    onSurface    = FemaleLightOnSurface,
    surfaceVariant      = FemaleLightSurfaceVariant,
    onSurfaceVariant    = FemaleLightOnSurfaceVariant,
    surfaceTint         = FemaleLightPrimary,
    inverseSurface      = FemaleDarkSurface,
    inverseOnSurface    = FemaleDarkOnSurface,

    error            = Color(0xFFBA1A1A),
    onError          = Color.White,
    errorContainer   = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),

    outline        = FemaleLightOutline,
    outlineVariant = FemaleLightSurfaceVariant,
    scrim          = Color.Black,
    surfaceBright            = FemaleLightSurfaceBright,
    surfaceDim               = FemaleLightSurfaceDim,
    surfaceContainer         = FemaleLightSurfaceContainer,
    surfaceContainerHigh     = FemaleLightSurfaceContainerHigh,
    surfaceContainerHighest  = FemaleLightSurfaceContainerHighest,
    surfaceContainerLow      = FemaleLightSurfaceContainerLow,
    surfaceContainerLowest   = FemaleLightSurfaceContainerLowest,
)

val LocalHostelTokens = staticCompositionLocalOf { BoysCeruleanLightPalette }

/**
 * Generates matching HostelPaletteTokens from any arbitrary CustomTheme ColorScheme so custom
 * themes seamlessly share the same bento elevation, border, and surface hierarchy as built-in modes.
 */
fun buildCustomHostelTokens(colorScheme: ColorScheme, isDark: Boolean): HostelPaletteTokens {
    val lightTintedCanvas = lerp(colorScheme.surfaceContainerLow, colorScheme.primaryContainer, 0.36f)
    val lightTonalWell = lerp(colorScheme.surfaceContainerLowest, colorScheme.primaryContainer, 0.52f)
    val lightCardBorder = lerp(colorScheme.outlineVariant, colorScheme.primary, 0.24f)

    return HostelPaletteTokens(
        isDark = isDark,
        canvasBg = if (isDark) colorScheme.background else lightTintedCanvas,
        canvasElevated = colorScheme.surfaceContainerLow,
        blobAccentPrimary = colorScheme.primaryContainer.copy(alpha = if (isDark) 0.55f else 0.90f),
        blobAccentSecondary = colorScheme.secondaryContainer.copy(alpha = if (isDark) 0.45f else 0.80f),
        cardSurface = if (isDark) colorScheme.surfaceContainer else Color.White,
        cardBorder = if (isDark) colorScheme.outlineVariant else lightCardBorder,
        tonalWellFill = if (isDark) colorScheme.surfaceContainerHigh else lightTonalWell,
        dividerHairline = colorScheme.outlineVariant.copy(alpha = 0.7f),
        brandPrimary = colorScheme.primary,
        onBrandPrimary = colorScheme.onPrimary,
        brandContainerActive = colorScheme.primaryContainer,
        onBrandContainerActive = colorScheme.onPrimaryContainer,
        headingInk = colorScheme.onBackground,
        bodyInk = colorScheme.onSurface.copy(alpha = 0.90f),
        subtitleInk = colorScheme.onSurfaceVariant,
        crestGoldHalo = if (isDark) Color(0xFFD4AC4A) else Color(0xFFF3C668),
        committeeGoldBg = if (isDark) Color(0xFFF5C451).copy(alpha = 0.14f) else Color(0xFFFDEAB5),
        committeeGoldBorder = if (isDark) Color(0xFFE5B84B).copy(alpha = 0.42f) else Color(0xFFD9A02E),
        committeeGoldInk = if (isDark) Color(0xFFF2D488) else Color(0xFF523400),
        errorSoftBg = if (isDark) Color(0xFFFF6B7A).copy(alpha = 0.14f) else Color(0xFFFFD8D6),
        errorSoftInk = if (isDark) Color(0xFFFF9CA8) else Color(0xFFB81D24),
        successBg = if (isDark) Color(0xFF34D399).copy(alpha = 0.14f) else Color(0xFFCCF2DC),
        successInk = if (isDark) Color(0xFF7CE0B8) else Color(0xFF075E33),
        warningBg = if (isDark) Color(0xFFF5C451).copy(alpha = 0.14f) else Color(0xFFFEE9B2),
        warningInk = if (isDark) Color(0xFFF2D488) else Color(0xFF914700),
        lockedChipBg = colorScheme.surfaceContainerHighest,
        lockedChipInk = colorScheme.onSurfaceVariant
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GCESHostelTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isFemale: Boolean = false,
    dynamicColor: Boolean = false,
    customColorScheme: ColorScheme? = null,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        customColorScheme != null -> customColorScheme
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isFemale && darkTheme -> FemaleDarkColorScheme
        isFemale && !darkTheme -> FemaleLightColorScheme
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val isDynamicActive = customColorScheme == null && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val hostelTokens = remember(colorScheme, customColorScheme, isDynamicActive, darkTheme, isFemale) {
        when {
            customColorScheme != null || isDynamicActive -> buildCustomHostelTokens(colorScheme, darkTheme)
            isFemale && darkTheme -> GirlsBlossomDarkPalette
            isFemale && !darkTheme -> GirlsBlossomLightPalette
            darkTheme -> BoysCeruleanDarkPalette
            else -> BoysCeruleanLightPalette
        }
    }

    CompositionLocalProvider(LocalHostelTokens provides hostelTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
