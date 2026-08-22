package com.barath.gceshostel.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star


object ExpressiveTokens {


    val ShapeHero = RoundedPolygon.star(
        numVerticesPerRadius = 12,
        innerRadius = 0.7f,
        rounding = CornerRounding(radius = 0.4f)
    )


    val ShapeBurst = RoundedPolygon.star(
        numVerticesPerRadius = 8,
        innerRadius = 0.5f,
        rounding = CornerRounding(radius = 0.2f)
    )


    val ShapeOrganic = RoundedPolygon.star(
        numVerticesPerRadius = 5,
        innerRadius = 0.75f,
        rounding = CornerRounding(radius = 1f)
    )


    val ShapeStarSoft = RoundedPolygon.star(
        numVerticesPerRadius = 5,
        innerRadius = 0.4f,
        rounding = CornerRounding(radius = 0.3f)
    )


    val SpringSpatial = spring<Float>(
        dampingRatio = 0.75f,
        stiffness = Spring.StiffnessLow
    )

    @Deprecated("Use MotionTokens.SpringStiff", ReplaceWith("MotionTokens.SpringStiff"))
    val SpringEffects get() = MotionTokens.SpringStiff
}
