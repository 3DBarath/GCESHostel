@file:OptIn(
    ExperimentalMaterial3Api::class,
)

package com.barath.gceshostel.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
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

val LocalHostelTokens = staticCompositionLocalOf { BoysCeruleanPalette }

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

    val hostelTokens = if (isFemale) GirlsBlossomPalette else BoysCeruleanPalette

    CompositionLocalProvider(LocalHostelTokens provides hostelTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
