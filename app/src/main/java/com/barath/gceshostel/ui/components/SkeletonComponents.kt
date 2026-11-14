package com.barath.gceshostel.ui.components

import android.graphics.Matrix
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile

private val LocalSharedShimmerTranslate = compositionLocalOf<State<Float>?> { null }

@Composable
private fun rememberShimmerTranslateState(): State<Float> {
    LocalSharedShimmerTranslate.current?.let { return it }
    val transition = rememberInfiniteTransition(label = "shimmer")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1100f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerTranslate"
    )
}

@Composable
fun ProvideSharedShimmer(content: @Composable () -> Unit) {
    val transition = rememberInfiniteTransition(label = "sharedShimmer")
    val translateState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1100f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sharedShimmerTranslate"
    )
    CompositionLocalProvider(LocalSharedShimmerTranslate provides translateState, content = content)
}

@Composable
fun Modifier.shimmerBackground(): Modifier {
    val tokens = LocalHostelTokens.current
    val translateState = rememberShimmerTranslateState()
    return this.drawWithCache {
        val base = tokens.tonalWellFill.copy(alpha = 0.85f)
        val highlight = tokens.cardSurface.copy(alpha = 0.95f)
        val shader = LinearGradientShader(
            from = Offset(-240f, 0f),
            to = Offset(0f, 80f),
            colors = listOf(base, highlight, base),
            tileMode = TileMode.Clamp
        )
        val brush = ShaderBrush(shader)
        val shaderMatrix = Matrix()
        onDrawBehind {
            shaderMatrix.setTranslate(translateState.value, 0f)
            shader.setLocalMatrix(shaderMatrix)
            drawRect(brush = brush)
        }
    }
}

@Composable
fun shimmerBrush(): Brush {
    val tokens = LocalHostelTokens.current
    val base = tokens.tonalWellFill
    val highlight = tokens.cardSurface
    val shimmerColors = listOf(
        base.copy(alpha = 0.85f),
        highlight.copy(alpha = 0.95f),
        base.copy(alpha = 0.85f)
    )

    val translateAnim = rememberShimmerTranslateState().value

    return Brush.linearGradient(
        colors = shimmerColors,
        start = Offset(translateAnim - 240f, 0f),
        end = Offset(translateAnim, 80f)
    )
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    cornerRadius: Dp = 8.dp
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .shimmerBackground()
    )
}

@Composable
fun SkeletonCard(
    modifier: Modifier = Modifier,
    lines: Int = 3,
    hasTitle: Boolean = true
) {
    val tokens = LocalHostelTokens.current
    ProvideSharedShimmer {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = ShapeBentoTile,
            color = tokens.cardSurface,
            border = BorderStroke(1.dp, tokens.cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasTitle) {
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.5f), height = 20.dp, cornerRadius = 6.dp)
                    Spacer(Modifier.height(4.dp))
                }
                repeat(lines) { index ->
                    ShimmerBox(
                        modifier = Modifier.fillMaxWidth(if (index == lines - 1) 0.7f else 1f),
                        height = 14.dp
                    )
                }
            }
        }
    }
}
