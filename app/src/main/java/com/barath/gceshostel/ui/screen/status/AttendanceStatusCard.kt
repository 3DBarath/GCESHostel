package com.barath.gceshostel.ui.screen.status

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardDoubleArrowLeft
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barath.gceshostel.ui.theme.Haptics
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AttendanceStatusCard(
    isPresent: Boolean,
    isLoading: Boolean,
    onToggleAttendance: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    val badgeBg by animateColorAsState(
        targetValue = if (isPresent) tokens.brandContainerActive else tokens.warningBg,
        label = "statusBadgeBg"
    )
    val badgeInk by animateColorAsState(
        targetValue = if (isPresent) tokens.onBrandContainerActive else tokens.warningInk,
        label = "statusBadgeInk"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ShapeHeroCard,
        color = tokens.cardSurface,
        tonalElevation = 1.dp,
        shadowElevation = if (tokens.isDark) 0.dp else 3.dp,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPresent) Icons.Default.Apartment else Icons.Default.Home,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = badgeInk
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = if (isPresent) "At Hostel" else "Away From Hostel",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk,
                    modifier = Modifier.weight(1f)
                )
            }

            var confirmAway by remember(isPresent) { mutableStateOf(false) }
            if (confirmAway) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { confirmAway = false },
                    title = { Text("Mark yourself away?") },
                    text = { Text("Your hostel status will change to away and your meals will be paused.") },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = { confirmAway = false }) { Text("Keep present") }
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(enabled = !isLoading, onClick = {
                            confirmAway = false
                            onToggleAttendance(false)
                        }) { Text("Mark away") }
                    }
                )
            }
            SwipeToToggle(
                isPresent = isPresent,
                isLoading = isLoading,
                onToggle = { if (it) onToggleAttendance(true) else confirmAway = true }
            )
        }
    }
}

@Composable
fun SwipeToToggle(isPresent: Boolean, isLoading: Boolean, onToggle: (Boolean) -> Unit) {
    val tokens = LocalHostelTokens.current
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    var hintDismissed by rememberSaveable { mutableStateOf(false) }
    val springSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val width = maxWidth
            val height = 58.dp
            val thumbSize = 50.dp
            val padding = 4.dp
            val density = LocalDensity.current

            val widthPx = with(density) { width.toPx() }
            val paddingPx = with(density) { padding.toPx() }
            val thumbPx = with(density) { thumbSize.toPx() }
            val endX = (widthPx - thumbPx - (paddingPx * 2)).coerceAtLeast(0f)

            val animatableX = remember { Animatable(if (isPresent) endX else 0f) }
            val coroutineScope = rememberCoroutineScope()
            var isInitialized by remember { mutableStateOf(false) }

            LaunchedEffect(isPresent, endX) {
                if (endX > 0f) {
                    val targetX = if (isPresent) endX else 0f
                    if (!isInitialized || reducedMotion) {
                        animatableX.snapTo(targetX)
                        isInitialized = true
                    } else if (animatableX.targetValue != targetX) {
                        animatableX.animateTo(targetValue = targetX, animationSpec = springSpec)
                    }
                }
            }

            val thumbColor by animateColorAsState(
                targetValue = if (isPresent) tokens.brandPrimary else tokens.warningInk,
                label = "thumbColor"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(ShapePill)
                    .background(tokens.tonalWellFill)
                    .border(1.dp, tokens.cardBorder, ShapePill)
                    .toggleable(
                        value = isPresent,
                        enabled = !isLoading,
                        role = Role.Switch,
                        onValueChange = { newState ->
                            Haptics.toggle(view, newState)
                            onToggle(newState)
                        }
                    )
                    .semantics {
                        role = Role.Switch
                        stateDescription = if (isPresent) "At Hostel" else "Away From Hostel"
                    }
                    .padding(padding)
                    .testTag("status_attendance_swipe")
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (!isLoading) {
                        Text(
                            text = if (isPresent) "SWIPE TO LEAVE" else "SWIPE TO ENTER",
                            color = tokens.subtitleInk,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(animatableX.value.roundToInt(), 0) }
                        .size(thumbSize)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(thumbColor)
                        .draggable(
                            enabled = !isLoading && endX > 0f,
                            orientation = Orientation.Horizontal,
                            state = rememberDraggableState { delta ->
                                coroutineScope.launch {
                                    animatableX.snapTo((animatableX.value + delta).coerceIn(0f, endX))
                                }
                            },
                            onDragStopped = { velocity ->
                                coroutineScope.launch {
                                    val threshold = endX / 2f
                                    val targetState = animatableX.value > threshold
                                    val targetX = if (targetState) endX else 0f
                                    if (reducedMotion) {
                                        animatableX.snapTo(targetX)
                                    } else {
                                        animatableX.animateTo(
                                            targetValue = targetX,
                                            initialVelocity = velocity,
                                            animationSpec = springSpec
                                        )
                                    }
                                    if (targetState != isPresent) {
                                        Haptics.toggle(view, targetState)
                                        if (!targetState) animatableX.snapTo(endX)
                                        onToggle(targetState)
                                    }
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = tokens.onBrandPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        AnimatedContent(
                            targetState = isPresent,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                            label = "thumbArrow"
                        ) { checked ->
                            Icon(
                                imageVector = if (checked) Icons.Default.KeyboardDoubleArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = tokens.onBrandPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
