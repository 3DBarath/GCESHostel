package com.barath.gceshostel.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import kotlin.math.hypot

/**
 * Draws the [snapshot] (old theme screenshot) on top of the screen.
 * An expanding transparent circle punches through it from [origin],
 * revealing the new theme that was rendered underneath.
 *
 * Uses BlendMode.DstOut on an offscreen compositing layer — the circle
 * "erases" the old bitmap, progressively exposing the new theme below.
 */
@Composable
fun CircularRevealOverlay(
    snapshot: ImageBitmap,
    origin: Offset,
    onRevealFinished: () -> Unit
) {
    val animatedRadius = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        animatedRadius.animateTo(
            targetValue = 1f, // normalised; multiplied by diagonal in Canvas draw
            animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
        )
        onRevealFinished()
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                // Offscreen layer is required so BlendMode.DstOut punches
                // through the drawn image rather than the Window background.
                compositingStrategy = CompositingStrategy.Offscreen
            }
    ) {
        val diagonal = hypot(size.width, size.height)

        // 1. Paint the old-theme screenshot across the entire surface
        drawImage(
            image = snapshot,
            dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt())
        )

        // 2. Erase an ever-growing circle from the origin point.
        //    DstOut: wherever this circle is drawn, it clears the destination
        //    pixels, making them transparent — so the new theme shows through.
        drawCircle(
            color = Color.Black,
            radius = animatedRadius.value * diagonal,
            center = origin,
            blendMode = BlendMode.DstOut
        )
    }
}
