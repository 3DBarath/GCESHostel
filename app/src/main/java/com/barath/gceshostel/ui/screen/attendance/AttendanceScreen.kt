package com.barath.gceshostel.ui.screen.attendance

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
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
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// =========================================================================
// 1. GEOMETRY TOKENS & STABLE SHAPES (Performance Guardrail: Pre-allocated)
// =========================================================================
private val PresenceHeroCardShape = RoundedCornerShape(32.dp)
private val ToggleTrackShape = RoundedCornerShape(100.dp)
private val ToggleThumbShape = CircleShape
private val GuidancePillShape = RoundedCornerShape(100.dp)
private val DecorativeSquircleShape = RoundedCornerShape(28.dp)

/**
 * 14-point organic scalloped medallion polygon for the presence status icon halo.
 * Designed with soft inner radius and corner rounding to produce a high-craft squircle silhouette.
 */
private val ScallopedMedallionPolygon = RoundedPolygon.star(
    numVerticesPerRadius = 14,
    innerRadius = 0.82f,
    rounding = CornerRounding(radius = 0.4f)
)

/**
 * 12-point scalloped backdrop polygon providing gentle high-key daylight luminance.
 */
private val ScallopedBackdropPolygon = RoundedPolygon.star(
    numVerticesPerRadius = 12,
    innerRadius = 0.75f,
    rounding = CornerRounding(radius = 0.45f)
)

// =========================================================================
// 2. ROUTE & ENTRY POINT
// =========================================================================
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
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Access Denied",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

// =========================================================================
// 3. MAIN ATTENDANCE SCREEN
// =========================================================================
/**
 * M3 Expressive Daylight Presence Sanctuary:
 * - Expressive Daylight Backdrop over CanvasBg with layered organic pastel blobs
 * - Elevated 32dp Bento Hero Card in pure white with soft 8dp ambient elevation
 * - Borderless tonal guidance pill below the hero card
 */
@Composable
fun AttendanceScreen(
    uiState: AttendanceUiState,
    isPresent: Boolean,
    onToggleAttendance: (Boolean) -> Unit,
    windowSizeClass: WindowSizeClass? = null,
) {
    val tokens = LocalHostelTokens.current
    val isCompactHeight = windowSizeClass?.heightSizeClass == WindowHeightSizeClass.Compact

    Scaffold(
        topBar = NavBackTopBar("Attendance", onNavBack = LocalOnBack.current),
        containerColor = Color.Transparent
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.canvasBg)
        ) {
            // Layered Expressive Daylight Backdrop Blobs pinned to upper corners
            ExpressiveDaylightBackdrop(tokens = tokens)

            // Main Content Area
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

                // Daylight Presence Bento Card (32dp rounded card, CardPure fill, 8dp ambient elevation, 24dp padding)
                ElevatedCard(
                    shape = PresenceHeroCardShape,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = tokens.cardSurface
                    ),
                    elevation = CardDefaults.elevatedCardElevation(
                        defaultElevation = 8.dp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentWidth(Alignment.CenterHorizontally)
                        .widthIn(max = 440.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 16.dp else 24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(if (isCompactHeight) 16.dp else 24.dp)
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

                if (isCompactHeight) {
                    Spacer(Modifier.height(8.dp))
                } else {
                    Spacer(Modifier.height(20.dp))
                }

                // Tactile Guidance Chip in borderless pill container
                TactileGuidanceChip(
                    isPresent = isPresent,
                    subtitleInk = tokens.subtitleInk,
                    tonalFill = tokens.tonalWellFill
                )

                if (!isCompactHeight) {
                    Spacer(Modifier.weight(0.6f))
                }
            }
        }
    }
}

// =========================================================================
// 4. HEADER: SCALLOPED PRESENCE MEDALLION & REFINED TYPOGRAPHY
// =========================================================================
/**
 * Header Section:
 * - Scalloped Presence Medallion: 14-point organic squircle rotated -14deg.
 * - Smooth color animation between PresentHalo and warm sunset AbsentHalo (never punitive error red).
 * - ExtraBold Display Scale Presence status with all-caps spaced date stamp in SubtitleInk.
 *
 * RATIONALE — COLOR TOKEN MAPPINGS:
 * - Present State:
 *   - Halo: tokens.blobAccentPrimary (Cerulean #D8EEFE in Boys, Blossom #FCE0EC in Girls).
 *   - Container: tokens.tonalWellFill (TonalSurface #E3F1FA in Boys, #FCE4EE in Girls).
 *   - Ink: tokens.brandPrimary (#00668A in Boys, #9C1D56 in Girls).
 * - Absent / Leave State:
 *   - Halo: AbsentHalo (#FDE68A) warm sunset amber pastel.
 *   - Container: AbsentContainer (#FEF3C7) warm sunset amber container.
 *   - Ink: AbsentInk (#B45309) warm sunset amber ink.
 *   Leaving campus or visiting home is a standard lifestyle event, not an application error.
 */
@Composable
fun Header(isPresent: Boolean, todayDate: String, compact: Boolean = false) {
    val tokens = LocalHostelTokens.current

    val presentHalo = tokens.blobAccentPrimary
    val presentContainer = tokens.tonalWellFill
    val presentInk = tokens.brandPrimary

    val absentHalo = Color(0xFFFDE68A)
    val absentContainer = Color(0xFFFEF3C7)
    val absentInk = Color(0xFFB45309)

    // Spring-physics color transitions (smooth 400f damping)
    val animatedHaloColor by animateColorAsState(
        targetValue = if (isPresent) presentHalo else absentHalo,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "animatedHaloColor"
    )
    val animatedContainerColor by animateColorAsState(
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

    // Path caching across recompositions to guarantee zero-overhead rendering
    val rawMedallionPath = remember { ScallopedMedallionPolygon.toPath().asComposePath() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 16.dp)
    ) {
        // Scalloped Presence Medallion
        Box(
            modifier = Modifier.size(medallionSize),
            contentAlignment = Alignment.Center
        ) {
            // 14-point organic squircle rotated -14deg
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .rotate(-14f)
                    .graphicsLayer { clip = false }
            ) {
                val sizePx = size.minDimension
                val left = size.width / 2f - sizePx / 2f
                val top = size.height / 2f - sizePx / 2f

                val matrix = Matrix().apply {
                    translate(left, top)
                    scale(sizePx, sizePx)
                }
                val finalPath = Path().apply {
                    addPath(rawMedallionPath)
                    transform(matrix)
                }
                drawPath(path = finalPath, color = animatedHaloColor, style = Fill)
            }

            // Inner soft container glow
            Box(
                modifier = Modifier
                    .size(iconSize + 20.dp)
                    .clip(CircleShape)
                    .background(animatedContainerColor.copy(alpha = 0.75f)),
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

        // Refined Presence Typography
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
        ) {
            // All-caps spaced date stamp in SubtitleInk
            Text(
                text = todayDate.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                color = tokens.subtitleInk
            )

            // Confident ExtraBold display status scale
            Text(
                text = if (isPresent) "AT HOSTEL" else "AT HOME",
                style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = animatedInkColor
            )

            // Tactile presence confirmation pill
            Surface(
                shape = GuidancePillShape,
                color = animatedContainerColor.copy(alpha = 0.85f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(animatedInkColor)
                    )
                    Text(
                        text = if (isPresent) "Currently on Campus" else "Signed Out • Away",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = animatedInkColor
                    )
                }
            }
        }
    }
}

// =========================================================================
// 5. TACTILE DUAL-ENDPOINT TOGGLE TRACK (SWIPE-TO-TOGGLE)
// =========================================================================
/**
 * Tactile Dual-Endpoint Toggle Track with Spring-Damped Thumb Physics:
 * - 100dp capsule track well colored with TonalSurface (#E3F1FA boys, #FCE4EE girls).
 * - Subtle resting glyphs at each endpoint: Home on the left, Hostel on the right.
 * - Directional prompt microcopy in SubtitleInk.
 * - Spring-damped interactive thumb snapping with physical mass and momentum.
 *
 * RATIONALE — SPRING PHYSICS PARAMETERS:
 * - DampingRatioMediumBouncy (0.75f): Encodes Duolingo tactile physics, providing an inviting,
 *   organic snap with subtle tactile rebound without unsettling oscillations.
 * - StiffnessMediumLow (200f/400f): Encodes Apple Health & Fitness switch controls, creating a
 *   deliberate, high-end sensation of weight and inertia when moving between states.
 * - Phase-Deferred Offset: State value read strictly within Modifier.offset { IntOffset(...) } lambda,
 *   completely deferring layout execution and eliminating continuous card recompositions during drag.
 */
@Composable
fun SwipeToToggle(isPresent: Boolean, isLoading: Boolean, onToggle: (Boolean) -> Unit) {
    val tokens = LocalHostelTokens.current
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
    val absentInk = Color(0xFFB45309)

    val animatedThumbColor by animateColorAsState(
        targetValue = if (isPresent) presentInk else absentInk,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "thumbColor"
    )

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

        // Initial alignment and reactive server updates without jarring slide-ins on screen open
        LaunchedEffect(isPresent, endX) {
            if (endX > 0f) {
                val targetX = if (isPresent) endX else 0f
                if (!isInitialized) {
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

        // Outer Toggle Track: 100dp capsule well in TonalSurface (borderless)
        Box(
            modifier = Modifier
                .width(trackWidth)
                .height(height)
                .clip(ToggleTrackShape)
                .background(tokens.tonalWellFill)
                .padding(padding)
        ) {
            // Subtle resting endpoint glyph: Left (Home)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp)
                    .size(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = "Home Endpoint",
                    tint = tokens.subtitleInk.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp)
                )
            }

            // Subtle resting endpoint glyph: Right (Hostel)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp)
                    .size(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Apartment,
                    contentDescription = "Hostel Endpoint",
                    tint = tokens.subtitleInk.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp)
                )
            }

            // Directional Track Prompt Microcopy
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (!isLoading) {
                    Text(
                        text = if (isPresent) "SLIDE TO LEAVE" else "SLIDE TO ENTER",
                        color = tokens.subtitleInk.copy(alpha = 0.55f),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                }
            }

            // Interactive Spring-Damped Thumb:
            // Phase-deferred lambda offset completely avoids recomposing parent card during gestures
            Box(
                modifier = Modifier
                    .offset { IntOffset(animatableX.value.roundToInt(), 0) }
                    .size(thumbSize)
                    .shadow(
                        elevation = 6.dp,
                        shape = ToggleThumbShape,
                        ambientColor = animatedThumbColor.copy(alpha = 0.35f),
                        spotColor = animatedThumbColor.copy(alpha = 0.25f)
                    )
                    .clip(ToggleThumbShape)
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

                                // Spring-physics snap on release
                                animatableX.animateTo(
                                    targetValue = targetX,
                                    initialVelocity = velocity,
                                    animationSpec = springSpec
                                )

                                if (targetState != isPresent) {
                                    onToggle(targetState)
                                }
                            }
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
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
                            contentDescription = if (checked) "Slide to leave" else "Slide to enter",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================
// 6. TACTILE GUIDANCE CHIP
// =========================================================================
/**
 * Reassuring directional guidance chip placed in a borderless pill container below the card.
 */
@Composable
fun TactileGuidanceChip(
    isPresent: Boolean,
    subtitleInk: Color,
    tonalFill: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = GuidancePillShape,
        color = tonalFill.copy(alpha = 0.65f),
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
                tint = subtitleInk.copy(alpha = 0.7f),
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

// =========================================================================
// 7. EXPRESSIVE DAYLIGHT BACKDROP (Soft layered organic blobs)
// =========================================================================
@Composable
private fun ExpressiveDaylightBackdrop(
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    val rawPolygonPath = remember { ScallopedBackdropPolygon.toPath().asComposePath() }

    Box(modifier = modifier.fillMaxSize()) {
        // Scalloped Halo Blob on Top-Left in BlobAccentPrimary
        Canvas(
            modifier = Modifier
                .size(280.dp)
                .offset(x = (-60).dp, y = (-40).dp)
                .graphicsLayer { clip = false }
        ) {
            val sizePx = size.minDimension * 1.2f
            val left = size.width / 2f - sizePx / 2f
            val top = size.height / 2f - sizePx / 2f

            val matrix = Matrix().apply {
                translate(left, top)
                scale(sizePx, sizePx)
            }
            val finalPath = Path().apply {
                addPath(rawPolygonPath)
                transform(matrix)
            }
            drawPath(path = finalPath, color = tokens.blobAccentPrimary.copy(alpha = 0.85f), style = Fill)
        }

        // Tilted Squircle Blob on Top-Right in BlobAccentSecondary rotated -14deg
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 40.dp, y = 20.dp)
                .size(180.dp)
                .rotate(-14f)
                .clip(DecorativeSquircleShape)
                .background(tokens.blobAccentSecondary.copy(alpha = 0.75f))
        )
    }
}

// =========================================================================
// 8. PREVIEWS
// =========================================================================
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
