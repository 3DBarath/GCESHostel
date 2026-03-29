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

    primary            = Blue80,
    onPrimary          = Color(0xFF003545),
    primaryContainer   = Color(0xFF004F6D),
    onPrimaryContainer = Color(0xFFB3E5FC),
    inversePrimary     = Blue40,

    secondary            = Teal80,
    onSecondary          = Color(0xFF003734),
    secondaryContainer   = Color(0xFF004F48),
    onSecondaryContainer = Color(0xFFB2DFDB),

    tertiary            = Orange80,
    onTertiary          = Color(0xFF4B2C00),
    tertiaryContainer   = Color(0xFF6B3F00),
    onTertiaryContainer = Color(0xFFFFDCC1),

    // Lifted background — visible depth ladder instead of flat black
    background   = Color(0xFF101720),
    onBackground = Color(0xFFE2E8F0),
    surface      = Color(0xFF141C26),
    onSurface    = Color(0xFFE2E8F0),
    surfaceVariant      = Color(0xFF253040),
    onSurfaceVariant    = Color(0xFFBBC8D6),
    surfaceTint         = Blue80,
    inverseSurface      = Color(0xFFE2E8F0),
    inverseOnSurface    = Color(0xFF1C2535),

    error            = Color(0xFFFFB4AB),
    onError          = Color(0xFF690005),
    errorContainer   = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    outline        = Color(0xFF526073),
    outlineVariant = Color(0xFF2D3D50),
    scrim          = Color.Black,

    surfaceBright            = Color(0xFF2E3D52),
    surfaceDim               = Color(0xFF0C1119),
    surfaceContainer         = Color(0xFF1C2535),
    surfaceContainerHigh     = Color(0xFF222D3D),
    surfaceContainerHighest  = Color(0xFF2A3648),
    surfaceContainerLow      = Color(0xFF18202E),
    surfaceContainerLowest   = Color(0xFF0C1119),
)

val LightColorScheme = lightColorScheme(

    primary            = Blue40,
    onPrimary          = Color.White,
    primaryContainer   = Color(0xFFCEEAFF),
    onPrimaryContainer = Color(0xFF001D36),
    inversePrimary     = Blue80,

    secondary            = Teal40,
    onSecondary          = Color.White,
    secondaryContainer   = Color(0xFFBEEDE8),
    onSecondaryContainer = Color(0xFF00201C),

    tertiary            = Orange40,
    onTertiary          = Color(0xFF321200),
    tertiaryContainer   = Color(0xFFFFDCC1),
    onTertiaryContainer = Color(0xFF321200),

    // Off-white tinted background so card surfaces (pure white) visibly pop
    background   = Color(0xFFF2F6FB),
    onBackground = Color(0xFF0F1923),
    surface      = Color(0xFFFFFFFF),
    onSurface    = Color(0xFF0F1923),
    surfaceVariant      = Color(0xFFD8E4EF),
    onSurfaceVariant    = Color(0xFF3D4F5E),
    surfaceTint         = Blue40,
    inverseSurface      = Color(0xFF2E3132),
    inverseOnSurface    = Color(0xFFF4F0F4),

    error            = Color(0xFFBA1A1A),
    onError          = Color.White,
    errorContainer   = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),

    outline        = Color(0xFF6B7E8D),
    outlineVariant = Color(0xFFC3D1DC),
    scrim          = Color.Black,

    surfaceBright            = Color(0xFFFFFFFF),
    surfaceDim               = Color(0xFFD6E2ED),
    surfaceContainer         = Color(0xFFECF3F9),
    surfaceContainerHigh     = Color(0xFFE4EEF6),
    surfaceContainerHighest  = Color(0xFFDCE8F2),
    surfaceContainerLow      = Color(0xFFF5F9FC),
    surfaceContainerLowest   = Color(0xFFFFFFFF),
)


val FemaleDarkColorScheme = darkColorScheme(
    primary            = FemaleDarkPrimary,
    onPrimary          = Color(0xFF4A102A),
    primaryContainer   = Color(0xFF6B1E40),
    onPrimaryContainer = Color(0xFFFFD9E2),
    inversePrimary     = FemaleLightPrimary,

    secondary            = FemaleDarkSecondary,
    onSecondary          = Color(0xFF3B1E26),
    secondaryContainer   = Color(0xFF53333C),
    onSecondaryContainer = Color(0xFFFFD9E2),

    tertiary            = FemaleDarkTertiary,
    onTertiary          = Color(0xFF3B2300),
    tertiaryContainer   = Color(0xFF553800),
    onTertiaryContainer = Color(0xFFFFDEAD),

    // Lifted background — visible depth ladder (warm plum)
    background   = Color(0xFF1A1316),
    onBackground = Color(0xFFEFE2E6),
    surface      = Color(0xFF1E171A),
    onSurface    = Color(0xFFEFE2E6),
    surfaceVariant      = Color(0xFF38292D),
    onSurfaceVariant    = Color(0xFFD6C2C5),
    surfaceTint         = FemaleDarkPrimary,
    inverseSurface      = Color(0xFFEFE2E6),
    inverseOnSurface    = Color(0xFF261D20),

    error            = Color(0xFFFFB4AB),
    onError          = Color(0xFF690005),
    errorContainer   = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    outline        = Color(0xFF948185),
    outlineVariant = Color(0xFF4A3A3E),
    scrim          = Color.Black,

    surfaceBright            = Color(0xFF423538),
    surfaceDim               = Color(0xFF130D0F),
    surfaceContainer         = Color(0xFF261D20),
    surfaceContainerHigh     = Color(0xFF302428),
    surfaceContainerHighest  = Color(0xFF3B2D31),
    surfaceContainerLow      = Color(0xFF1B1417),
    surfaceContainerLowest   = Color(0xFF130D0F),
)

val FemaleLightColorScheme = lightColorScheme(
    primary            = FemaleLightPrimary,
    onPrimary          = Color.White,
    primaryContainer   = Color(0xFFFFD9E2),
    onPrimaryContainer = Color(0xFF3E001D),
    inversePrimary     = FemaleDarkPrimary,

    secondary            = FemaleLightSecondary,
    onSecondary          = Color.White,
    secondaryContainer   = Color(0xFFFFD9E2),
    onSecondaryContainer = Color(0xFF2B151C),

    tertiary            = FemaleLightTertiary,
    onTertiary          = Color(0xFF3E2300),
    tertiaryContainer   = Color(0xFFFFDEAD),
    onTertiaryContainer = Color(0xFF281900),

    // Off-white tinted background so card surfaces (pure white) visibly pop
    background   = Color(0xFFFCF4F6),
    onBackground = Color(0xFF221619),
    surface      = Color(0xFFFFFFFF),
    onSurface    = Color(0xFF221619),
    surfaceVariant      = Color(0xFFEAD4D8),
    onSurfaceVariant    = Color(0xFF524346),
    surfaceTint         = FemaleLightPrimary,
    inverseSurface      = Color(0xFF362B2E),
    inverseOnSurface    = Color(0xFFF7ECED),

    error            = Color(0xFFBA1A1A),
    onError          = Color.White,
    errorContainer   = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),

    outline        = Color(0xFF867276),
    outlineVariant = Color(0xFFD5C1C5),
    scrim          = Color.Black,

    surfaceBright            = Color(0xFFFFFFFF),
    surfaceDim               = Color(0xFFDFD1D4),
    surfaceContainer         = Color(0xFFF4E7EA),
    surfaceContainerHigh     = Color(0xFFEFE2E5),
    surfaceContainerHighest  = Color(0xFFE9DCDE),
    surfaceContainerLow      = Color(0xFFFBEEF1),
    surfaceContainerLowest   = Color(0xFFFFFFFF),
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