@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.barath.gceshostel.ui.theme


import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val DarkColorScheme = darkColorScheme(

    primary = Color(0xFF81D4FA),
    onPrimary = Color(0xFF003545),
    primaryContainer = Color(0xFF004B5F),
    onPrimaryContainer = Color(0xFFC3E7FF),
    inversePrimary = Color(0xFF0277BD),

    secondary = Color(0xFF80CBC4),
    onSecondary = Color(0xFF003734),
    secondaryContainer = Color(0xFF004F45),
    onSecondaryContainer = Color(0xFF9DECE1),

    tertiary = Color(0xFFFFCC80),
    onTertiary = Color(0xFF4B2C00),
    tertiaryContainer = Color(0xFF6C4000),
    onTertiaryContainer = Color(0xFFFFDCC1),

    background = Color(0xFF0E131A),
    onBackground = Color(0xFFE1E2E1),
    surface = Color(0xFF0E131A),
    onSurface = Color(0xFFE1E2E1),
    surfaceVariant = Color(0xFF40484C),
    onSurfaceVariant = Color(0xFFC0C8CC),
    surfaceTint = Color(0xFF81D4FA),
    inverseSurface = Color(0xFFE1E2E1),
    inverseOnSurface = Color(0xFF2E3132),

    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    outline = Color(0xFF8A9296),
    outlineVariant = Color(0xFF40484C),
    scrim = Color.Black,

    surfaceBright = Color(0xFF37393A),
    surfaceDim = Color(0xFF111415),
    surfaceContainer = Color(0xFF1D2022),
    surfaceContainerHigh = Color(0xFF272A2C),
    surfaceContainerHighest = Color(0xFF323537),
    surfaceContainerLow = Color(0xFF191C1E),
    surfaceContainerLowest = Color(0xFF0C0F11),

    primaryFixed = Color(0xFFC3E7FF),
    onPrimaryFixed = Color(0xFF001E2D),
    primaryFixedDim = Color(0xFF81D4FA),
    onPrimaryFixedVariant = Color(0xFF004B5F),

    secondaryFixed = Color(0xFF9DECE1),
    onSecondaryFixed = Color(0xFF00201C),
    secondaryFixedDim = Color(0xFF80CBC4),
    onSecondaryFixedVariant = Color(0xFF004F45),

    tertiaryFixed = Color(0xFFFFDCC1),
    onTertiaryFixed = Color(0xFF2E1500),
    tertiaryFixedDim = Color(0xFFFFCC80),
    onTertiaryFixedVariant = Color(0xFF6C4000),
)

val LightColorScheme = lightColorScheme(

    primary = Color(0xFF0277BD),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1E4FF),
    onPrimaryContainer = Color(0xFF001D36),
    inversePrimary = Color(0xFF81D4FA),


    secondary = Color(0xFF00695C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC4E7E3),
    onSecondaryContainer = Color(0xFF00201C),

    tertiary = Color(0xFFFD9517),
    onTertiary = Color(0xFF321200),
    tertiaryContainer = Color(0xFFFFDCC1),
    onTertiaryContainer = Color(0xFF321200),


    background = Color(0xFFF0F9FF),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFF0F9FF),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFDCE4E8),
    onSurfaceVariant = Color(0xFF40484C),
    surfaceTint = Color(0xFF0277BD),
    inverseSurface = Color(0xFF313033),
    inverseOnSurface = Color(0xFFF4F0F4),


    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),


    outline = Color(0xFF70787C),
    outlineVariant = Color(0xFFC0C8CC),
    scrim = Color.Black,


    surfaceBright = Color(0xFFF9F9F9),
    surfaceDim = Color(0xFFDADADA),
    surfaceContainer = Color(0xFFEEEEEE),
    surfaceContainerHigh = Color(0xFFE8E8E8),
    surfaceContainerHighest = Color(0xFFE2E2E2),
    surfaceContainerLow = Color(0xFFF3F3F3),
    surfaceContainerLowest = Color(0xFFFFFFFF),


    primaryFixed = Color(0xFFD1E4FF),
    onPrimaryFixed = Color(0xFF001D36),
    primaryFixedDim = Color(0xFF81D4FA),
    onPrimaryFixedVariant = Color(0xFF004B5F),

    secondaryFixed = Color(0xFFC4E7E3),
    onSecondaryFixed = Color(0xFF00201C),
    secondaryFixedDim = Color(0xFF80CBC4),
    onSecondaryFixedVariant = Color(0xFF004F45),

    tertiaryFixed = Color(0xFFFFDCC1),
    onTertiaryFixed = Color(0xFF321200),
    tertiaryFixedDim = Color(0xFFFFCC80),
    onTertiaryFixedVariant = Color(0xFF6C4000),
)


val FemaleDarkColorScheme = darkColorScheme(

    primary = FemaleDarkPrimary,
    onPrimary = Color(0xFF5D0033),
    primaryContainer = Color(0xFF8A205A),
    onPrimaryContainer = Color(0xFFFFD9E3),

    inversePrimary = FemaleLightPrimary,


    secondary = FemaleDarkSecondary,
    onSecondary = Color(0xFF6F1E72),

    secondaryContainer = Color(0xFF4F378B),
    onSecondaryContainer = Color(0xFFEADDFF),


    tertiary = FemaleDarkTertiary,
    onTertiary = Color(0xFF3E2E00),
    tertiaryContainer = Color(0xFF584400),
    onTertiaryContainer = Color(0xFFFFEE9D),


    background = Color(0xFF181215),
    onBackground = Color(0xFFECE0E4),
    surface = Color(0xFF181215),
    onSurface = Color(0xFFECE0E4),


    surfaceVariant = Color(0xFF4E444B),
    onSurfaceVariant = Color(0xFFD0C3CC),
    surfaceTint = FemaleDarkPrimary,
    inverseSurface = Color(0xFFECE0E4),
    inverseOnSurface = Color(0xFF362F32),


    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),


    outline = Color(0xFF9A8D96),
    outlineVariant = Color(0xFF4E444B),
    scrim = Color.Black,


    surfaceBright = Color(0xFF42373C),
    surfaceDim = Color(0xFF181215),
    surfaceContainer = Color(0xFF251F22),
    surfaceContainerHigh = Color(0xFF2F292D),
    surfaceContainerHighest = Color(0xFF3A3438),
    surfaceContainerLow = Color(0xFF201A1D),
    surfaceContainerLowest = Color(0xFF120D10),


    primaryFixed = Color(0xFFFFD8EC),
    onPrimaryFixed = Color(0xFF37072A),
    primaryFixedDim = Color(0xFFFFAFD6),
    onPrimaryFixedVariant = Color(0xFF701C59),

    secondaryFixed = Color(0xFFEADDFF),
    onSecondaryFixed = Color(0xFF230F30),
    secondaryFixedDim = Color(0xFFD0BCFF),
    onSecondaryFixedVariant = Color(0xFF4F378B),

    tertiaryFixed = Color(0xFFFFEE9D),
    onTertiaryFixed = Color(0xFF231B00),
    tertiaryFixedDim = Color(0xFFE4C54D),
    onTertiaryFixedVariant = Color(0xFF635500),
)

val FemaleLightColorScheme = lightColorScheme(

    primary = FemaleLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9E3),

    onPrimaryContainer = Color(0xFF3E001D),
    inversePrimary = FemaleDarkPrimary,


    secondary = FemaleLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEADDFF),
    onSecondaryContainer = Color(0xFF21005D),


    tertiary = FemaleLightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDF9E),
    onTertiaryContainer = Color(0xFF251A00),


    background = Color(0xFFFFF8FA),
    onBackground = Color(0xFF201A1D),
    surface = Color(0xFFFFF8FA),
    onSurface = Color(0xFF201A1D),


    surfaceVariant = Color(0xFFF4DDDD),
    onSurfaceVariant = Color(0xFF524347),
    surfaceTint = FemaleLightPrimary,
    inverseSurface = Color(0xFF362F32),
    inverseOnSurface = Color(0xFFFAEEEF),


    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFF89288),
    onErrorContainer = Color(0xFF410002),


    outline = Color(0xFF857377),
    outlineVariant = Color(0xFFD7C1C6),
    scrim = Color.Black,


    surfaceBright = Color(0xFFFFF8F9),
    surfaceDim = Color(0xFFE4D7D9),
    surfaceContainer = Color(0xFFF8EBED),
    surfaceContainerHigh = Color(0xFFF2E5E7),
    surfaceContainerHighest = Color(0xFFECE0E2),
    surfaceContainerLow = Color(0xFFFEF1F3),
    surfaceContainerLowest = Color(0xFFFFFFFF),


    primaryFixed = Color(0xFFFFD8EC),
    onPrimaryFixed = Color(0xFF37072A),
    primaryFixedDim = Color(0xFFFFAFD6),
    onPrimaryFixedVariant = Color(0xFF701C59),

    secondaryFixed = Color(0xFFEADDFF),
    onSecondaryFixed = Color(0xFF230F30),
    secondaryFixedDim = Color(0xFFD0BCFF),
    onSecondaryFixedVariant = Color(0xFF4F378B),

    tertiaryFixed = Color(0xFFFFEE9D),
    onTertiaryFixed = Color(0xFF231B00),
    tertiaryFixedDim = Color(0xFFE4C54D),
    onTertiaryFixedVariant = Color(0xFF635500),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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