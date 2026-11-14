package com.barath.gceshostel.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath

private val LoaderStarPath: Path by lazy(LazyThreadSafetyMode.NONE) {
    RoundedPolygon.star(
        numVerticesPerRadius = 12,
        innerRadius = 0.6f,
        rounding = CornerRounding(radius = 0.5f)
    ).toPath().asComposePath()
}

@Composable
fun PolygonLoader(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 48.dp,
    strokeWidth: Dp = 3.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "PolygonLoader")

    val rotationState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "Rotation"
    )

    val scaleState = infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Scale"
    )

    Spacer(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val minDimension = size.toPx()
                val stroke = Stroke(width = strokeWidth.toPx())
                val path = LoaderStarPath
                onDrawBehind {
                    val rotation = rotationState.value
                    val scale = scaleState.value
                    withTransform({
                        rotate(rotation)
                        scale(scale, scale)
                        translate(left = minDimension / 2f, top = minDimension / 2f)
                        scale(minDimension / 2f, minDimension / 2f)
                    }) {
                        drawPath(
                            path = path,
                            color = color,
                            style = stroke
                        )
                    }
                }
            }
    )
}
