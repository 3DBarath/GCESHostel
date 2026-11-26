package com.barath.gceshostel.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring

@Deprecated("Use HostelPolygons and MotionTokens directly")
object ExpressiveTokens {
    val ShapeHero get() = HostelPolygons.HeroStar
    val ShapeBurst get() = HostelPolygons.BurstStar
    val ShapeOrganic get() = HostelPolygons.OrganicStar
    val ShapeStarSoft get() = HostelPolygons.SoftStar

    val SpringSpatial = spring<Float>(
        dampingRatio = 0.75f,
        stiffness = Spring.StiffnessLow
    )

    @Deprecated("Use MotionTokens.springStiff()", ReplaceWith("MotionTokens.springStiff<Float>()"))
    val SpringEffects get() = MotionTokens.springStiff<Float>()
}
