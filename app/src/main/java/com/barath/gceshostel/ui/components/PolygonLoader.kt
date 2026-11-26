package com.barath.gceshostel.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.ui.theme.HostelPolygons
import com.barath.gceshostel.ui.theme.rememberReducedMotion

@Composable
fun PolygonLoader(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 48.dp,
    strokeWidth: Dp = 3.dp
) {
    val reducedMotion = rememberReducedMotion()
    val infiniteTransition = if (!reducedMotion) rememberInfiniteTransition(label = "PolygonLoader") else null

    val rotationState = infiniteTransition?.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "Rotation"
    )

    val scaleState = infiniteTransition?.animateFloat(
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
                val path = HostelPolygons.LoaderStarPath
                onDrawBehind {
                    val rotation = rotationState?.value ?: 0f
                    val scale = scaleState?.value ?: 1f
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
