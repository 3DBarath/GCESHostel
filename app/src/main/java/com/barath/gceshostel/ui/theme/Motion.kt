package com.barath.gceshostel.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

object MotionTokens {

    fun <T> springStiff(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> springBouncy(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessLow
    )

    fun <T> springSpatial(): SpringSpec<T> = spring(
        dampingRatio = 0.85f,
        stiffness = 380f
    )

    @Deprecated("Use springStiff<Float>()", ReplaceWith("springStiff<Float>()"))
    val SpringStiff: SpringSpec<Float> get() = springStiff()

    @Deprecated("Use springBouncy<Float>()", ReplaceWith("springBouncy<Float>()"))
    val SpringBouncy: SpringSpec<Float> get() = springBouncy()

    val EasingFluid = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

    fun <T> fluidTween(durationMillis: Int = 500) = tween<T>(
        durationMillis = durationMillis,
        easing = EasingFluid
    )

    const val DurationShort = 200
    const val DurationMedium = 400
    const val DurationLong = 600
}

/**
 * Returns true when the user has disabled system animations via Developer Options
 * (`Settings.Global.ANIMATOR_DURATION_SCALE == 0f`). Spatial animations should snap
 * immediately when this returns true.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}
