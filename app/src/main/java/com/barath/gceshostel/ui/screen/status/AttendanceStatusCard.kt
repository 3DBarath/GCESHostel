package com.barath.gceshostel.ui.screen.status

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardDoubleArrowLeft
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun AttendanceStatusCard(
    isPresent: Boolean,
    isLoading: Boolean,
    onToggleAttendance: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (isPresent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
        label = "bgColor"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isPresent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        label = "contentColor"
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Section
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(contentColor.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPresent) Icons.Default.Apartment else Icons.Default.Home,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = contentColor
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = "Current Status",
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor.copy(alpha = 0.7f),
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (isPresent) "At Hostel" else "Away From Hostel",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = contentColor
                    )
                }
            }

            // Swipe Toggle Section
            SwipeToToggle(
                isPresent = isPresent,
                isLoading = isLoading,
                onToggle = onToggleAttendance
            )
        }
    }
}

@Composable
fun SwipeToToggle(isPresent: Boolean, isLoading: Boolean, onToggle: (Boolean) -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val width = maxWidth
        val height = 56.dp
        val thumbSize = 48.dp
        val padding = 4.dp
        val density = LocalDensity.current

        val widthPx = with(density) { width.toPx() }
        val paddingPx = with(density) { padding.toPx() }
        val thumbPx = with(density) { thumbSize.toPx() }
        val endX = widthPx - thumbPx - (paddingPx * 2)

        var offsetX by remember(isPresent) { mutableFloatStateOf(if (isPresent) endX else 0f) }

        val trackColor by animateColorAsState(
            targetValue = if (isPresent) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
            else MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f),
            label = "trackColor"
        )
        val thumbColor by animateColorAsState(
            targetValue = if (isPresent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
            label = "thumbColor"
        )
        val onThumbColor by animateColorAsState(
            targetValue = if (isPresent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondary,
            label = "onThumbColor"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(100))
                .background(trackColor)
                .padding(padding)
        ) {
            // Track Text
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (!isLoading) {
                    Text(
                        text = if (isPresent) "Swipe to leave" else "Swipe to enter",
                        color = thumbColor.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }

            // Draggable Thumb
            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX.roundToInt(), 0) }
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(thumbColor)
                    .draggable(
                        enabled = !isLoading,
                        orientation = Orientation.Horizontal,
                        state = rememberDraggableState { delta ->
                            val newOffset = (offsetX + delta).coerceIn(0f, endX)
                            offsetX = newOffset
                        },
                        onDragStopped = {
                            val threshold = endX / 2
                            val targetState = offsetX > threshold
                            offsetX = if (targetState) endX else 0f
                            onToggle(targetState)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = onThumbColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isPresent) Icons.Default.KeyboardDoubleArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Swipe",
                        tint = onThumbColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}
