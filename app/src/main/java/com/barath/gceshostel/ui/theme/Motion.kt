package com.barath.gceshostel.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

object MotionTokens {


    val SpringStiff = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )


    val SpringBouncy = spring<Float>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessLow
    )


    val EasingFluid = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

    fun <T> fluidTween(durationMillis: Int = 500) = tween<T>(
        durationMillis = durationMillis,
        easing = EasingFluid
    )


    const val DurationShort = 200
    const val DurationMedium = 400
    const val DurationLong = 600
}
