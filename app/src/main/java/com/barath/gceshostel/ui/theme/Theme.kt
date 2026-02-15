@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.barath.gceshostel.ui.theme

// --- General Theme (Blue/Teal/Orange) ---
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val DarkColorScheme = darkColorScheme(
    // Primary (Blue)
    primary = Color(0xFF81D4FA),
    onPrimary = Color(0xFF003545),
    primaryContainer = Color(0xFF004B5F),
    onPrimaryContainer = Color(0xFFC3E7FF),
    inversePrimary = Color(0xFF0277BD), // Matches Light Primary

    secondary = Color(0xFF80CBC4),
    onSecondary = Color(0xFF003734),
    secondaryContainer = Color(0xFF004F45), // Deep Pine Green (Perfected)
    onSecondaryContainer = Color(0xFF9DECE1), // Soft Mint

    tertiary = Color(0xFFFFCC80),
    onTertiary = Color(0xFF4B2C00),
    tertiaryContainer = Color(0xFF6C4000),
    onTertiaryContainer = Color(0xFFFFDCC1),

    background = Color(0xFF0E131A),
    onBackground = Color(0xFFE1E2E1),
    surface = Color(0xFF0E131A),
    onSurface = Color(0xFFE1E2E1),
    surfaceVariant = Color(0xFF40484C), // Neutral variant for cards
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
    surfaceContainer = Color(0xFF1D2022), // Balanced Slate
    surfaceContainerHigh = Color(0xFF272A2C), // Slightly lighter
    surfaceContainerHighest = Color(0xFF323537), // Lighter still
    surfaceContainerLow = Color(0xFF191C1E), // Slightly darker
    surfaceContainerLowest = Color(0xFF0C0F11), // Darkest slate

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
    // Primary (Blue)
    primary = Color(0xFF0277BD),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1E4FF),
    onPrimaryContainer = Color(0xFF001D36),
    inversePrimary = Color(0xFF81D4FA), // Matches Dark Primary

    // Secondary (Teal)
    secondary = Color(0xFF00695C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC4E7E3), // Fresh Mint (Perfected)
    onSecondaryContainer = Color(0xFF00201C),

    tertiary = Color(0xFFFD9517),
    onTertiary = Color(0xFF321200),
    tertiaryContainer = Color(0xFFFFDCC1),
    onTertiaryContainer = Color(0xFF321200),

    // Background & Surface
    background = Color(0xFFF0F9FF),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFF0F9FF),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFDCE4E8), // Neutral variant for cards
    onSurfaceVariant = Color(0xFF40484C),
    surfaceTint = Color(0xFF0277BD),
    inverseSurface = Color(0xFF313033),
    inverseOnSurface = Color(0xFFF4F0F4),

    // Error
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),

    // Outline & Scrim
    outline = Color(0xFF70787C),
    outlineVariant = Color(0xFFC0C8CC),
    scrim = Color.Black,

    // Surface Containers
    surfaceBright = Color(0xFFF9F9F9),
    surfaceDim = Color(0xFFDADADA),
    surfaceContainer = Color(0xFFEEEEEE),
    surfaceContainerHigh = Color(0xFFE8E8E8),
    surfaceContainerHighest = Color(0xFFE2E2E2),
    surfaceContainerLow = Color(0xFFF3F3F3),
    surfaceContainerLowest = Color(0xFFFFFFFF),

    // Fixed Colors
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
// --- Female Theme (Perfected) ---

val FemaleDarkColorScheme = darkColorScheme(
    // Primary (Pink)
    primary = FemaleDarkPrimary, // e.g., Color(0xFFFFB7CF)
    onPrimary = Color(0xFF5D0033), // Dark Maroon for text on Primary
    primaryContainer = Color(0xFF8A205A), // Deep Raspberry
    onPrimaryContainer = Color(0xFFFFD9E3), // Soft Pink text

    inversePrimary = FemaleLightPrimary,

    // Secondary (Purple)
    secondary = FemaleDarkSecondary, // e.g., Color(0xFFD0BCFF)
    onSecondary = Color(0xFF6F1E72),
    // FIX 1: Darkened the container to match Male's "Deep Pine" logic
    secondaryContainer = Color(0xFF4F378B), // Deep Velvet Purple
    onSecondaryContainer = Color(0xFFEADDFF), // Soft Lavender

    // Tertiary (Gold/Yellow)
    tertiary = FemaleDarkTertiary, // e.g., Color(0xFFE5C16C)
    onTertiary = Color(0xFF3E2E00),
    tertiaryContainer = Color(0xFF584400),
    onTertiaryContainer = Color(0xFFFFEE9D),

    // Background & Surface
    background = Color(0xFF181215), // Very Dark Rose-Grey (Matches Male depth)
    onBackground = Color(0xFFECE0E4),
    surface = Color(0xFF181215),
    onSurface = Color(0xFFECE0E4),

    // Cards & Elements
    surfaceVariant = Color(0xFF4E444B),
    onSurfaceVariant = Color(0xFFD0C3CC),
    surfaceTint = FemaleDarkPrimary,
    inverseSurface = Color(0xFFECE0E4),
    inverseOnSurface = Color(0xFF362F32),

    // Error
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    // Outline
    outline = Color(0xFF9A8D96),
    outlineVariant = Color(0xFF4E444B),
    scrim = Color.Black,

    // Surfaces
    surfaceBright = Color(0xFF42373C),
    surfaceDim = Color(0xFF181215),
    surfaceContainer = Color(0xFF251F22), // Balanced Dark Rose
    surfaceContainerHigh = Color(0xFF2F292D),
    surfaceContainerHighest = Color(0xFF3A3438),
    surfaceContainerLow = Color(0xFF201A1D),
    surfaceContainerLowest = Color(0xFF120D10),

    // Fixed Colors (Kept your logic, ensured contrast)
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
    // Primary (Pink)
    primary = FemaleLightPrimary, // e.g., Color(0xFF984061)
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9E3), // Pastel Pink
    // FIX 2: Dark text on Light Container (Crucial fix)
    onPrimaryContainer = Color(0xFF3E001D), // Dark Maroon (Visible!)
    inversePrimary = FemaleDarkPrimary,

    // Secondary (Purple)
    secondary = FemaleLightSecondary, // e.g., Color(0xFF6750A4)
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEADDFF), // Soft Lavender
    onSecondaryContainer = Color(0xFF21005D), // Dark Indigo

    // Tertiary (Gold)
    tertiary = FemaleLightTertiary, // e.g., Color(0xFF745B00)
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDF9E),
    onTertiaryContainer = Color(0xFF251A00),

    // Background & Surface
    background = Color(0xFFFFF8FA), // Rose White (Matches Male's F0F9FF)
    onBackground = Color(0xFF201A1D),
    surface = Color(0xFFFFF8FA),
    onSurface = Color(0xFF201A1D),

    // Cards
    surfaceVariant = Color(0xFFF4DDDD), // Soft Pinkish Grey
    onSurfaceVariant = Color(0xFF524347), // Muted Brown-Grey
    surfaceTint = FemaleLightPrimary,
    inverseSurface = Color(0xFF362F32),
    inverseOnSurface = Color(0xFFFAEEEF),

    // Error
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFF89288),
    onErrorContainer = Color(0xFF410002),

    // Outline
    outline = Color(0xFF857377),
    outlineVariant = Color(0xFFD7C1C6),
    scrim = Color.Black,

    // Surfaces
    surfaceBright = Color(0xFFFFF8F9),
    surfaceDim = Color(0xFFE4D7D9),
    surfaceContainer = Color(0xFFF8EBED), // Warm light background
    surfaceContainerHigh = Color(0xFFF2E5E7),
    surfaceContainerHighest = Color(0xFFECE0E2),
    surfaceContainerLow = Color(0xFFFEF1F3),
    surfaceContainerLowest = Color(0xFFFFFFFF),

    // Fixed Colors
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

        // Female Theme logic
        isFemale && darkTheme -> FemaleDarkColorScheme
        isFemale && !darkTheme -> FemaleLightColorScheme

        // Default / Male Theme logic
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes, // Inject Expressive Shapes
        // motionScheme = MotionScheme.expressive(), // System Motion (Experimental usage causing build issues)
        content = content
    )
}