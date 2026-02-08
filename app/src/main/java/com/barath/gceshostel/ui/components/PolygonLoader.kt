package com.barath.gceshostel.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath

@Composable
fun PolygonLoader(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 48.dp,
    strokeWidth: Dp = 3.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "PolygonLoader")

    // Rotation Animation
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "Rotation"
    )

    // Scale/Pulse Animation
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Scale"
    )

    // Create Polygon (Soft Star)
    val polygon = remember {
        RoundedPolygon.star(
            numVerticesPerRadius = 12,
            innerRadius = 0.6f,
            rounding = CornerRounding(radius = 0.5f)
        )
    }

    Canvas(modifier = modifier.size(size)) {
        // Convert graphics-shapes Polygon to Compose Path
        // In alpha05+, toPath() is efficient. Use drawWithCache ideally but simple Canvas acceptable for loader.
        val path = polygon.toPath().asComposePath()

        // Center and Scale the Path to fit the canvas size
        // The Polygon is normalized 0..1 centered? No, typically unit circle.
        // We need to scale it to size.

        // Calculate scale factor to fit
        val minDimension = size.toPx()
        val matrix = Matrix()

        withTransform({
            rotate(rotation)
            scale(scale, scale)
            // Center is (size/2, size/2)
            // Polygon center is typically (0,0) or (0.5, 0.5) depending on creation. 
            // RoundedPolygon.star creates centered at 0,0 with radius 1 usually? 
            // Actually it resides in a unit square usually?
            // Let's assume bounds are ~[-1, 1] or [0, 1]. Debugging required usually.
            // Documentation says: Center is 0,0. Radius 1.

            translate(left = minDimension / 2, top = minDimension / 2)
            scale(minDimension / 2, minDimension / 2) // Scale 1.0 -> 24.0 (half size)
        }) {
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokeWidth.toPx())
            )
        }
    }
}
