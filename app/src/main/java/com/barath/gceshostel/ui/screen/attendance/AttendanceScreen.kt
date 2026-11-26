package com.barath.gceshostel.ui.screen.attendance

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.Student
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.Haptics
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val ScallopedMedallionPath: Path by lazy(LazyThreadSafetyMode.NONE) {
    RoundedPolygon.star(
        numVerticesPerRadius = 14,
        innerRadius = 0.82f,
        rounding = CornerRounding(radius = 0.4f)
    ).toPath().asComposePath()
}

@Composable
fun AttendanceRoute(
    onShowToast: (String) -> Unit,
    windowSizeClass: WindowSizeClass
) {
    val viewModel: AttendanceViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(key1 = true) {
        viewModel.uiEvent.collect { uiEvent ->
            when (uiEvent) {
                is UiEvent.ShowToast -> onShowToast(uiEvent.message)
            }
        }
    }

    val user = uiState.user
    if (user != null) {
        if (user.permission.attendanceCap.canPost) {
            AttendanceScreen(
                uiState = uiState,
                isPresent = (user as? Student)?.attendance ?: true,
                windowSizeClass = windowSizeClass,
                onToggleAttendance = { newState ->
                    viewModel.onToggleAttendance(newState)
                }
            )
        } else {
            val tokens = LocalHostelTokens.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.canvasBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Access Denied",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.scoreCoralInk
                )
            }
        }
    }
}

@Composable
fun AttendanceScreen(
    uiState: AttendanceUiState,
    isPresent: Boolean,
    onToggleAttendance: (Boolean) -> Unit,
    windowSizeClass: WindowSizeClass? = null,
) {
    val tokens = LocalHostelTokens.current
    val isCompactHeight = windowSizeClass?.heightSizeClass == WindowHeightSizeClass.Compact

    Box(modifier = Modifier.fillMaxSize()) {
        HostelAmbientBackdrop(tokens = tokens)

        Scaffold(
            topBar = NavBackTopBar("Attendance", onNavBack = LocalOnBack.current),
            containerColor = Color.Transparent
        ) { padding ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (isCompactHeight) Arrangement.spacedBy(12.dp) else Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .then(
                        if (isCompactHeight) Modifier.verticalScroll(rememberScrollState())
                        else Modifier
                    )
                    .padding(horizontal = 20.dp, vertical = if (isCompactHeight) 12.dp else 24.dp)
            ) {
                if (!isCompactHeight) {
                    Spacer(Modifier.weight(0.4f))
                }

                Surface(
                    shape = ShapeHeroCard,
                    color = tokens.cardSurface,
                    tonalElevation = 1.dp,
                    shadowElevation = if (tokens.isDark) 0.dp else 3.dp,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 16.dp else 24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(if (isCompactHeight) 18.dp else 26.dp)
                    ) {
                        Header(
                            isPresent = isPresent,
                            todayDate = uiState.todayDate,
                            compact = isCompactHeight
                        )

                        SwipeToToggle(
                            isPresent = isPresent,
                            isLoading = uiState.isLoading,
                            onToggle = onToggleAttendance
                        )
                    }
                }

                if (!isCompactHeight) {
                    Spacer(Modifier.weight(0.6f))
                }
            }
        }
    }
}

@Composable
fun Header(isPresent: Boolean, todayDate: String, compact: Boolean = false) {
    val tokens = LocalHostelTokens.current

    val presentHalo = tokens.blobAccentPrimary
    val presentContainer = tokens.tonalWellFill
    val presentInk = tokens.brandPrimary

    val absentHalo = tokens.crestGoldHalo
    val absentContainer = tokens.warningBg
    val absentInk = tokens.warningInk

    val animatedHaloColorState = animateColorAsState(
        targetValue = if (isPresent) presentHalo else absentHalo,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "animatedHaloColor"
    )
    val animatedContainerColorState = animateColorAsState(
        targetValue = if (isPresent) presentContainer else absentContainer,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "animatedContainerColor"
    )
    val animatedInkColor by animateColorAsState(
        targetValue = if (isPresent) presentInk else absentInk,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "animatedInkColor"
    )

    val medallionSize = if (compact) 88.dp else 116.dp
    val iconSize = if (compact) 40.dp else 52.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 16.dp)
    ) {
        Box(
            modifier = Modifier.size(medallionSize),
            contentAlignment = Alignment.Center
        ) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .rotate(-14f)
                    .graphicsLayer { clip = false }
                    .drawWithCache {
                        val sizePx = size.minDimension
                        val left = size.width / 2f - sizePx / 2f
                        val top = size.height / 2f - sizePx / 2f

                        val matrix = Matrix().apply {
                            translate(left, top)
                            scale(sizePx, sizePx)
                        }
                        val finalPath = Path().apply {
                            addPath(ScallopedMedallionPath)
                            transform(matrix)
                        }
                        onDrawBehind {
                            drawPath(path = finalPath, color = animatedHaloColorState.value, style = Fill)
                        }
                    }
            )

            Box(
                modifier = Modifier
                    .size(iconSize + 20.dp)
                    .clip(CircleShape)
                    .drawBehind {
                        drawRect(animatedContainerColorState.value.copy(alpha = 0.85f))
                    },
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = isPresent,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(300)) + scaleIn(
                            initialScale = 0.8f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )).togetherWith(
                            fadeOut(animationSpec = tween(200)) + scaleOut(targetScale = 0.8f)
                        )
                    },
                    label = "statusIcon"
                ) { checked ->
                    Icon(
                        imageVector = if (checked) Icons.Default.Apartment else Icons.Default.Home,
                        contentDescription = if (checked) "At Hostel" else "At Home",
                        modifier = Modifier.size(iconSize),
                        tint = animatedInkColor
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
        ) {
            Text(
                text = todayDate,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = tokens.subtitleInk
            )

            Text(
                text = if (isPresent) "At Hostel" else "At Home",
                style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = animatedInkColor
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
    val height = 64.dp
    val thumbSize = 56.dp
    val padding = 4.dp

    val springSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    val presentInk = tokens.brandPrimary
    val absentInk = tokens.warningInk

    val animatedThumbColor by animateColorAsState(
        targetValue = if (isPresent) presentInk else absentInk,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "thumbColor"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
        ) {
            val density = LocalDensity.current
            val trackWidth = min(maxWidth, 400.dp)
            val widthPx = with(density) { trackWidth.toPx() }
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
                        animatableX.animateTo(
                            targetValue = targetX,
                            animationSpec = springSpec
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .width(trackWidth)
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
                    .testTag("attendance_swipe_toggle")
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 12.dp)
                        .size(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = null,
                        tint = tokens.subtitleInk.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp)
                        .size(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Apartment,
                        contentDescription = null,
                        tint = tokens.subtitleInk.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (!isLoading) {
                        Text(
                            text = if (isPresent) "SLIDE TO LEAVE" else "SLIDE TO ENTER",
                            color = tokens.subtitleInk.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(animatableX.value.roundToInt(), 0) }
                        .size(thumbSize)
                        .shadow(
                            elevation = 6.dp,
                            shape = CircleShape,
                            ambientColor = animatedThumbColor.copy(alpha = 0.35f),
                            spotColor = animatedThumbColor.copy(alpha = 0.25f)
                        )
                        .clip(CircleShape)
                        .background(animatedThumbColor)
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
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        AnimatedContent(
                            targetState = isPresent,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(150))
                            },
                            label = "thumbArrowContent"
                        ) { checked ->
                            Icon(
                                imageVector = if (checked) Icons.Default.KeyboardDoubleArrowLeft else Icons.Default.KeyboardDoubleArrowRight,
                                contentDescription = null,
                                tint = tokens.onBrandPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!hintDismissed) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Swipe or tap to toggle attendance",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.subtitleInk
                )
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss hint",
                    tint = tokens.subtitleInk,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(role = Role.Button) { hintDismissed = true }
                )
            }
        }
    }
}

@Composable
fun TactileGuidanceChip(
    isPresent: Boolean,
    subtitleInk: Color,
    tonalFill: Color,
    modifier: Modifier = Modifier,
    borderColor: Color = tonalFill
) {
    Surface(
        shape = ShapePill,
        color = tonalFill.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = subtitleInk.copy(alpha = 0.8f),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (isPresent) "Slide left to mark yourself when leaving campus"
                else "Slide right to mark yourself when arriving at hostel",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = subtitleInk
            )
        }
    }
}

@Composable
@Preview(name = "Present State - Daylight", showBackground = true)
fun AttendanceScreenPresentPreview() {
    GCESHostelTheme(darkTheme = false) {
        AttendanceScreen(
            isPresent = true,
            uiState = AttendanceUiState(isLoading = false, todayDate = "Monday, 10 Nov"),
            onToggleAttendance = {}
        )
    }
}

@Composable
@Preview(name = "Absent State - Daylight", showBackground = true)
fun AttendanceScreenAbsentPreview() {
    GCESHostelTheme(darkTheme = false) {
        AttendanceScreen(
            isPresent = false,
            uiState = AttendanceUiState(isLoading = false, todayDate = "Monday, 10 Nov"),
            onToggleAttendance = {}
        )
    }
}

@Composable
@Preview(name = "Loading State - Daylight", showBackground = true)
fun AttendanceScreenLoadingPreview() {
    GCESHostelTheme(darkTheme = false) {
        AttendanceScreen(
            isPresent = true,
            uiState = AttendanceUiState(isLoading = true, todayDate = "Monday, 10 Nov"),
            onToggleAttendance = {}
        )
    }
}

@Composable
@Preview(name = "Legacy Preview")
fun AttPrev() {
    GCESHostelTheme(darkTheme = false) {
        AttendanceScreen(
            isPresent = false,
            uiState = AttendanceUiState(),
            onToggleAttendance = {}
        )
    }
}
