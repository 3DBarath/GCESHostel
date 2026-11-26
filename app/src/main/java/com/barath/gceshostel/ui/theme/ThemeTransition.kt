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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.IntSize
import kotlin.math.hypot

enum class RevealMode {
    /** Circle expands outward from origin → new theme revealed inside (→ Light) */
    EXPAND,

    /** Circle shrinks inward toward origin → old theme collapses into button (→ Dark) */
    CONTRACT
}

/**
 * Circular reveal overlay inspired by Hyprland's wipe animation.
 *
 * EXPAND (→ Light): old dark screenshot sits on top; a transparent hole grows from the Switch
 *   outward, revealing the new light theme underneath.
 *
 * CONTRACT (→ Dark): old light screenshot is drawn clipped to a circle that shrinks back
 *   into the Switch; the new dark theme shows around it from the edges inward.
 */
@Composable
fun CircularRevealOverlay(
    snapshot: ImageBitmap,
    origin: Offset,
    revealMode: RevealMode = RevealMode.EXPAND,
    onRevealFinished: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    // EXPAND: 0→1 (circle grows)   CONTRACT: 1→0 (circle shrinks)
    val animatedFraction = remember {
        Animatable(if (revealMode == RevealMode.EXPAND) 0f else 1f)
    }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            animatedFraction.snapTo(if (revealMode == RevealMode.EXPAND) 1f else 0f)
        } else {
            animatedFraction.animateTo(
                targetValue = if (revealMode == RevealMode.EXPAND) 1f else 0f,
                animationSpec = tween(durationMillis = 580, easing = FastOutSlowInEasing)
            )
        }
        onRevealFinished()
    }

    val clipCircle = remember { Path() }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                // Offscreen layer required for BlendMode.DstOut to punch through correctly
                compositingStrategy = CompositingStrategy.Offscreen
            }
    ) {
        val diagonal = hypot(size.width, size.height)
        val currentRadius = animatedFraction.value * diagonal
        val dstSize = IntSize(size.width.toInt(), size.height.toInt())

        when (revealMode) {
            RevealMode.EXPAND -> {
                // 1. Draw old dark screenshot covering entire surface
                drawImage(image = snapshot, dstSize = dstSize)
                // 2. Punch an expanding transparent hole → new light theme shows through
                drawCircle(
                    color = Color.Black,
                    radius = currentRadius,
                    center = origin,
                    blendMode = BlendMode.DstOut
                )
            }

            RevealMode.CONTRACT -> {
                // Draw old light screenshot ONLY inside the shrinking circle.
                // New dark theme shows in the uncovered area from the very start.
                clipCircle.rewind()
                clipCircle.addOval(Rect(center = origin, radius = currentRadius))
                clipPath(clipCircle) {
                    drawImage(image = snapshot, dstSize = dstSize)
                }
            }
        }
    }
}
