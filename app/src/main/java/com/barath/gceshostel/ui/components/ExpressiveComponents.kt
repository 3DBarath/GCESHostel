package com.barath.gceshostel.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.ui.theme.AppShapes
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.MotionTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import kotlinx.coroutines.launch

@Composable
fun ExpressiveCard(
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
    shape: Shape = ShapeBentoTile,
    elevation: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalHostelTokens.current
    val resolvedContainer = if (containerColor != Color.Unspecified) containerColor else tokens.cardSurface
    val resolvedContent = if (contentColor != Color.Unspecified) contentColor else tokens.headingInk

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scaleState = animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.97f else 1f,
        animationSpec = MotionTokens.SpringStiff,
        label = "PressScale"
    )

    val clickModifier = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple()
            ) { onClick() }
    } else {
        Modifier
    }

    val resolvedShadow = if (tokens.isDark) 0.dp else maxOf(elevation, 2.dp)

    Surface(
        modifier = modifier
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .then(clickModifier),
        shape = shape,
        color = resolvedContainer,
        contentColor = resolvedContent,
        tonalElevation = elevation,
        shadowElevation = resolvedShadow,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Box(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun ExpressiveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    shape: Shape = AppShapes.medium,
    containerColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val tokens = LocalHostelTokens.current
    val resolvedContainer = if (containerColor != Color.Unspecified) containerColor else tokens.brandPrimary
    val resolvedContent = if (contentColor != Color.Unspecified) contentColor else tokens.onBrandPrimary

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scaleState = animateFloatAsState(
        targetValue = if (isPressed && !loading) 0.96f else 1f,
        animationSpec = MotionTokens.SpringStiff,
        label = "ButtonPress"
    )

    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            },
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = resolvedContainer,
            contentColor = resolvedContent,
            disabledContainerColor = if (loading) resolvedContainer else resolvedContainer.copy(alpha = 0.45f),
            disabledContentColor = if (loading) resolvedContent else resolvedContent.copy(alpha = 0.6f)
        ),
        interactionSource = interactionSource,
        contentPadding = contentPadding
    ) {
        if (loading) {
            PolygonLoader(
                modifier = Modifier.size(20.dp),
                color = resolvedContent,
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(8.dp))
        }
        ProvideTextStyle(value = MaterialTheme.typography.labelLarge) {
            content()
        }
    }
}

@Composable
fun ExpressiveHeroCard(
    title: String,
    subtitle: String? = null,
    icon: @Composable (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified
) {
    val tokens = LocalHostelTokens.current
    val shape = ShapeBentoTile
    val resolvedColor = if (containerColor != Color.Unspecified) containerColor else tokens.cardSurface

    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = resolvedColor,
        contentColor = tokens.headingInk,
        tonalElevation = 1.dp,
        shadowElevation = if (tokens.isDark) 0.dp else 2.dp,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(tokens.tonalWellFill),
                    contentAlignment = Alignment.Center
                ) {
                    CompositionLocalProvider(LocalContentColor provides tokens.brandPrimary) {
                        icon()
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = tokens.headingInk
                )

                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun StaggeredItem(
    index: Int,
    content: @Composable () -> Unit
) {
    val isInspection = androidx.compose.ui.platform.LocalInspectionMode.current
    val offset = remember { Animatable(if (isInspection) 0f else 18f) }
    val alphaAnim = remember { Animatable(if (isInspection) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!isInspection) {
            val delay = (index.coerceIn(0, 6) * 28)
            launch {
                offset.animateTo(
                    0f,
                    tween(
                        durationMillis = 260,
                        delayMillis = delay,
                        easing = FastOutSlowInEasing
                    )
                )
            }
            launch {
                alphaAnim.animateTo(
                    1f,
                    tween(
                        durationMillis = 200,
                        delayMillis = delay
                    )
                )
            }
        }
    }

    Box(
        modifier = Modifier.graphicsLayer {
            translationY = offset.value
            alpha = alphaAnim.value
        }
    ) {
        content()
    }
}

@Preview(name = "ExpressiveCard Light", showBackground = true)
@Preview(
    name = "ExpressiveCard Dark", showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ExpressiveCardPreview() {
    GCESHostelTheme {
        Surface(color = LocalHostelTokens.current.canvasBg) {
            ExpressiveCard(
                onClick = {},
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Today's Menu", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Breakfast · Lunch · Dinner",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalHostelTokens.current.subtitleInk
                    )
                }
            }
        }
    }
}
