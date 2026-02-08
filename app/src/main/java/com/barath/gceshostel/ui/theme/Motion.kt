package com.barath.gceshostel.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

object MotionTokens {
    // --- Springs (Physics) ---
    
    // Stiff: For small interactions (button presses, toggles)
    // Fast response, little overshoot
    val SpringStiff = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )

    // Bouncy: For entrances, new items, friendly feedback
    // Playful, noticeable overshoot
    val SpringBouncy = spring<Float>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessLow
    )

    // --- Tweens (Fluid) ---
    
    // Fluid: For screen transitions or large layout changes
    // Smooth start, fast middle, heavy braking (EaseOutExpo)
    val EasingFluid = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    
    fun <T> fluidTween(durationMillis: Int = 500) = tween<T>(
        durationMillis = durationMillis,
        easing = EasingFluid
    )

    // --- Durations ---
    const val DurationShort = 200
    const val DurationMedium = 400
    const val DurationLong = 600
}
