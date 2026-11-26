package com.barath.gceshostel.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.ui.theme.AppShapes
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.MotionTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.rememberReducedMotion
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Shared [IndicationNodeFactory] providing tactile spring press-scale feedback without
 * allocating per-composable [animateFloatAsState] state.
 */
object HostelPressScaleIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        PressScaleNode(interactionSource)

    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = System.identityHashCode(this)

    private class PressScaleNode(
        private val interactionSource: InteractionSource
    ) : Modifier.Node(), DrawModifierNode {
        private val scaleAnim = Animatable(1f)

        override fun onAttach() {
            coroutineScope.launch {
                interactionSource.interactions.collectLatest { interaction ->
                    when (interaction) {
                        is PressInteraction.Press -> {
                            scaleAnim.animateTo(0.97f, MotionTokens.springStiff())
                        }
                        is PressInteraction.Release, is PressInteraction.Cancel -> {
                            scaleAnim.animateTo(1f, MotionTokens.springStiff())
                        }
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            val s = scaleAnim.value
            if (s == 1f) {
                drawContent()
            } else {
                scale(scaleX = s, scaleY = s) {
                    this@draw.drawContent()
                }
            }
        }
    }
}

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
    val reducedMotion = rememberReducedMotion()
    val resolvedContainer = if (containerColor != Color.Unspecified) containerColor else tokens.cardSurface
    val resolvedContent = if (contentColor != Color.Unspecified) contentColor else tokens.headingInk

    val interactionSource = remember { MutableInteractionSource() }

    val clickModifier = if (onClick != null) {
        Modifier
            .clip(shape)
            .then(if (reducedMotion) Modifier else Modifier.indication(interactionSource, HostelPressScaleIndication))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple()
            ) { onClick() }
    } else {
        Modifier
    }

    val resolvedShadow = if (tokens.isDark) 0.dp else maxOf(elevation, 1.dp)

    Surface(
        modifier = modifier.then(clickModifier),
        shape = shape,
        color = resolvedContainer,
        contentColor = resolvedContent,
        tonalElevation = if (tokens.isDark) 0.dp else elevation,
        shadowElevation = resolvedShadow,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Box(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Deprecated(
    message = "Use LoadingButton directly",
    replaceWith = ReplaceWith(
        "LoadingButton(onClick = onClick, modifier = modifier, enabled = enabled, loading = loading, shape = shape, contentPadding = contentPadding, content = content)"
    )
)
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
    val resolvedContainer = if (containerColor != Color.Unspecified) containerColor else MaterialTheme.colorScheme.primary
    val resolvedContent = if (contentColor != Color.Unspecified) contentColor else MaterialTheme.colorScheme.onPrimary
    LoadingButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        loading = loading,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = resolvedContainer,
            contentColor = resolvedContent
        ),
        contentPadding = contentPadding,
        content = content
    )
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
    val reducedMotion = rememberReducedMotion()
    val shape = ShapeBentoTile
    val resolvedColor = if (containerColor != Color.Unspecified) containerColor else tokens.cardSurface
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .then(if (reducedMotion) Modifier else Modifier.indication(interactionSource, HostelPressScaleIndication)),
        interactionSource = interactionSource,
        shape = shape,
        color = resolvedColor,
        contentColor = tokens.headingInk,
        tonalElevation = if (tokens.isDark) 0.dp else 1.dp,
        shadowElevation = if (tokens.isDark) 0.dp else 1.dp,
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
                        .clip(ShapeInnerSlot)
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
    val reducedMotion = rememberReducedMotion()
    val skipAnimation = isInspection || reducedMotion
    val offset = remember { Animatable(if (skipAnimation) 0f else 18f) }
    val alphaAnim = remember { Animatable(if (skipAnimation) 1f else 0f) }

    LaunchedEffect(skipAnimation) {
        if (skipAnimation) {
            offset.snapTo(0f)
            alphaAnim.snapTo(1f)
        } else {
            val delay = (index.coerceIn(0, 6) * 28L)
            if (delay > 0L) kotlinx.coroutines.delay(delay)
            launch {
                offset.animateTo(0f, MotionTokens.springSpatial())
            }
            launch {
                alphaAnim.animateTo(1f, tween(durationMillis = 200))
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
