package com.barath.gceshostel.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star

/**
 * Expressive Design Tokens following the Alpha specification.
 */
object ExpressiveTokens {
    // --- Shapes (Polygons) ---
    // Note: These need to be created in a Composable or verified Context usually, 
    // but RoundedPolygon is mathematical so it should be fine here.
    
    // A soft 12-point star for Hero Greetings / Avatars
    val ShapeHero = RoundedPolygon.star(
        numVerticesPerRadius = 12,
        innerRadius = 0.7f,
        rounding = CornerRounding(radius = 0.4f)
    )

    // A burst shape for loading indicators
    val ShapeBurst = RoundedPolygon.star(
        numVerticesPerRadius = 8,
        innerRadius = 0.5f,
        rounding = CornerRounding(radius = 0.2f)
    )

    // --- Spatial Motion (Springs) ---
    // For Enter/Exit transitions (Spatial)
    val SpringSpatial = spring<Float>(
        dampingRatio = 0.75f, // LowBouncy
        stiffness = Spring.StiffnessLow
    )

    // For Effects (Color, Opacity)
    val SpringEffects = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )
}
