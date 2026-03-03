package com.barath.gceshostel.ui.screen.attendance

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.*
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.Student
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import kotlin.math.roundToInt

@Composable
fun AttendanceRoute(onShowToast: (String) -> Unit) {
    val viewModel: AttendanceViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(key1 = true) {
        viewModel.uiEvent.collect { uiEvent ->
            when (uiEvent) {
                is UiEvent.ShowToast -> onShowToast(uiEvent.message)

            }
        }
    }
    when (val state = uiState.user) {
        is Student -> {
            AttendanceScreen(
                uiState = uiState,
                isPresent = state.attendance,
                onToggleAttendance = { newState ->
                    (viewModel::onToggleAttendance)(newState)
                }
            )
        }

        else -> {}
    }
}

@Composable
fun AttendanceScreen(
    uiState: AttendanceUiState,
    isPresent: Boolean,
    onToggleAttendance: (Boolean) -> Unit,
) {
    Scaffold(
        topBar = NavBackTopBar("Attendance", onNavBack = LocalOnBack.current)
    ) { padding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Spacer(Modifier.weight(1f))
            Header(isPresent = isPresent, todayDate = uiState.todayDate)
            Spacer(Modifier.weight(1f))
            SwipeToToggle(isPresent = isPresent, isLoading = uiState.isLoading, onToggle = {
                onToggleAttendance(it)
            })
            Spacer(Modifier.height(16.dp))
            Text(
                text = if (isPresent) "Slide left to mark yourself when leaving campus"
                else "Slide right to mark yourself when arriving at hostel",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
            Spacer(Modifier.weight(0.5f))
        }
    }
}

@Composable
fun Header(isPresent: Boolean, todayDate: String) {
    val color by animateColorAsState(
        if (isPresent) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.error
    )
    val icon = if (isPresent) Icons.Default.Apartment else Icons.Default.Home
    val text = if (isPresent) "AT HOSTEL" else "AT HOME"

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = "Icon", modifier = Modifier.size(80.dp), tint = color)
        Text(text = text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = color)
        Text(
            text = todayDate,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )
    }
}

@Composable
fun SwipeToToggle(isPresent: Boolean, isLoading: Boolean, onToggle: (Boolean) -> Unit) {
    val width = 300.dp
    val height = 64.dp
    val thumbSize = 56.dp
    val padding = 4.dp
    val density = LocalDensity.current
    val widthPx = width.toPx(density)
    val paddingPx = padding.toPx(density)
    val thumbPx = thumbSize.toPx(density)

    val endX = widthPx - thumbPx - (paddingPx * 2)

    var offsetX by remember { mutableFloatStateOf(if (isPresent) endX else 0f) }

    LaunchedEffect(isPresent) {
        offsetX = if (isPresent) endX else 0f
    }
    val trackColor by animateColorAsState(
        if (isPresent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
    )
    val thumbColor by animateColorAsState(
        if (isPresent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    )

    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(100.dp))
            .background(trackColor)
            .padding(padding)
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (!isLoading) {
                Text(
                    text = if (isPresent) " SLIDE TO LEAVE" else "SLIDE TO ENTER ",
                    color = thumbColor.copy(0.5f),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
            }
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .size(thumbSize)
                .shadow(4.dp, CircleShape)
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
                        val targetState = if (offsetX > threshold) true else false
                        offsetX = if (targetState) endX else 0f
                        onToggle(targetState)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(isPresent) { checked ->
                if (isLoading) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(32.dp)
                    )
                } else {
                    if (checked) {
                        Icon(
                            Icons.Default.KeyboardDoubleArrowLeft,
                            contentDescription = "",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            Icons.Default.KeyboardDoubleArrowRight,
                            contentDescription = "",
                            tint = MaterialTheme.colorScheme.onError
                        )

                    }
                }
            }
        }
    }
}

fun Dp.toPx(density: Density): Float {
    return with(density) { this@toPx.toPx() }
}

@Composable
@Preview
fun AttPrev() {
    GCESHostelTheme(darkTheme = true) {
        AttendanceScreen(
            isPresent = false,
            uiState = AttendanceUiState(),
            onToggleAttendance = {})
    }
}