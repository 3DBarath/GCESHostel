package com.barath.gceshostel.ui.screen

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.*
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.Student
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.viewmodel.AttendanceUiState
import com.barath.gceshostel.ui.viewmodel.AttendanceViewModel
import com.barath.gceshostel.ui.viewmodel.UiEvent
import kotlin.math.roundToInt

@Composable
fun AttendanceRoute(innerPadding: PaddingValues, onShowToast: (String) -> Unit) {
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
            val currentAttendance = state.attendance
            AttendanceScreen(
                innerPadding = innerPadding,
                uiState = uiState,
                isPresent = currentAttendance,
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
    innerPadding: PaddingValues,
    uiState: AttendanceUiState,
    isPresent: Boolean,
    onToggleAttendance: (Boolean) -> Unit
) {
    var localIsPresent by remember(isPresent) { mutableStateOf(isPresent) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
    ) {
        Spacer(Modifier.height(128.dp))
        Header(localIsPresent)
        Spacer(Modifier.height(128.dp))
        SwipeToToggle(isPresent = localIsPresent, isLoading = uiState.isLoading, onToggle = {
            if (!uiState.isLoading) {
                localIsPresent = it
            }
            onToggleAttendance(it)
        })

        Spacer(Modifier.height(32.dp))
        Text(
            text = if (localIsPresent) "Slide to mark yourself when leaving campus" else
                "Slide to mark yourself when arrived on campus",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.tertiary
        )
    }
}

@Composable
fun Header(isPresent: Boolean) {
    val color by animateColorAsState(
        if (isPresent) Color(0xFF4CAF50)
        else Color(0xFFD85B5B)
    )
    val icon = if (isPresent) Icons.Default.Apartment else Icons.Default.Home
    val text = if (isPresent) "YOU ARE AT HOSTEL" else "YOU ARE AT HOME"
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = "Icon", modifier = Modifier.size(80.dp), tint = color)
        Spacer(Modifier.height(16.dp))
        Text(text = text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = color)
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
        if (isPresent) Color(0xFFE8F5E9) else Color(0xFFFFEBEE)
    )
    val thumbColor by animateColorAsState(
        if (isPresent) Color(0xFF2E7D32) else Color(0xFFD32F2F)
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
            Text(
                text = if (isPresent) " SLIDE TO LEAVE" else "SLIDE TO ENTER ",
                color = thumbColor.copy(0.5f),
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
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
                        color = Color.White,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(32.dp)
                    )
                } else {
                    if (checked) {
                        Icon(Icons.Default.KeyboardDoubleArrowLeft, contentDescription = "", tint = Color.White)
                    } else {
                        Icon(Icons.Default.KeyboardDoubleArrowRight, contentDescription = "", tint = Color.White)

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
        Scaffold {
            AttendanceScreen(
                isPresent = false,
                innerPadding = it,
                uiState = AttendanceUiState(),
                onToggleAttendance = {})
        }
    }
}