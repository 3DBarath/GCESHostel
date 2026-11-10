package com.barath.gceshostel.ui.screen.status

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import com.barath.common.data.Student
import com.barath.common.dto.DailyStatusResponse
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar
import com.barath.gceshostel.ui.screen.daily_count.WeeklyPlanDialog
import com.barath.gceshostel.ui.screen.menu.parseMenuText
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens

// =========================================================================
// 1. STATIC GEOMETRY TOKENS (Performance Guardrail: Pre-allocated instances)
// =========================================================================
private val BentoCardShape = RoundedCornerShape(28.dp)
private val InnerSlotShape = RoundedCornerShape(16.dp)
private val CapsuleShape = RoundedCornerShape(100.dp)
private val MealSelectorPillShape = RoundedCornerShape(18.dp)
private val DecorativeSquircleShape = RoundedCornerShape(24.dp)

private val ScallopedBackdropPolygon = RoundedPolygon.star(
    numVerticesPerRadius = 12,
    innerRadius = 0.75f,
    rounding = CornerRounding(radius = 0.45f)
)

private val ScallopedMedallionPolygon = RoundedPolygon.star(
    numVerticesPerRadius = 14,
    innerRadius = 0.82f,
    rounding = CornerRounding(radius = 0.4f)
)

// Semantic Absent Tokens
private val AbsentContainer = Color(0xFFFEF3C7)
private val AbsentInk = Color(0xFFB45309)

// =========================================================================
// 2. ENTRY POINT & ROUTE
// =========================================================================
@Composable
fun MyStatusRoute(
    onShowToast: (String) -> Unit,
    viewModel: MyStatusViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(key1 = true) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is MyStatusUiEvent.ShowToast -> onShowToast(event.message)
            }
        }
    }

    MyStatusScreen(
        uiState = uiState,
        onToggleAttendance = viewModel::onToggleAttendance,
        onUpdateDaily = { bf, ln, dn -> viewModel.updateNextDayStatus(bf, ln, dn, onShowToast) },
        onUpdateWeekly = { plan, onSuccess -> viewModel.updateWeeklyPlan(plan, onShowToast, onSuccess) }
    )
}

/**
 * MyStatusScreen:
 * Studio-grade Material 3 Expressive Daylight sanctuary for Student Attendance & Nutrition Routine.
 *
 * RATIONALE — TASTE ANCHORS & PALETTE ARCHITECTURE:
 * - Google Material 3 Expressive Daylight: CanvasBg base with soft scalloped backdrop halos
 *   and tilted pastel squircles pinned to the upper screen corners.
 * - Apple Health & Fitness Bento Modules: Pure white 28dp Bento cards with tactile meal pills,
 *   collapsed metadata layer for menu items, and rich typographic weight.
 * - Duolingo Tactile Feedback: Inviting presence stamps, spring-damped toggle transitions,
 *   and warm sunset amber advisories in place of punitive red alert wireframes.
 * - Responsive Viewport Adaptation: Side-by-side layout on wide viewports (tablet/expanded width)
 *   and clean vertical stack on compact phone screens.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyStatusScreen(
    uiState: MyStatusUiState,
    onToggleAttendance: (Boolean) -> Unit,
    onUpdateDaily: (Boolean, Boolean, Boolean) -> Unit,
    onUpdateWeekly: (WeeklyDietPlanRequest, () -> Unit) -> Unit
) {
    val tokens = LocalHostelTokens.current
    var showWeeklyDialog by remember { mutableStateOf(false) }

    val canPostAttendance = uiState.user?.permission?.attendanceCap?.canPost == true
    val canEnterMealCount = uiState.user?.permission?.countPermission?.canEnter == true

    Scaffold(
        topBar = NavBackTopBar("Attendance & Routine", LocalOnBack.current),
        containerColor = Color.Transparent
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.canvasBg)
        ) {
            // Expressive Daylight Backdrop: Layered organic blobs pinned to upper corners
            StatusDaylightBackdrop(tokens = tokens)

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                val isWideViewport = maxWidth >= 680.dp

                if (isWideViewport) {
                    // Expanded Landscape / Tablet Layout: Dual-Column Bento Grid
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 16.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Left Column: Presence Sanctuary & Advisories
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            if (uiState.user != null && !canPostAttendance && !canEnterMealCount) {
                                SoftPermissionAdvisoryCard(tokens = tokens)
                            } else {
                                if (canPostAttendance) {
                                    AttendanceStatusCard(
                                        isPresent = uiState.attendanceState,
                                        isLoading = uiState.attendanceLoading,
                                        onToggleAttendance = onToggleAttendance
                                    )
                                }

                                if (canEnterMealCount && !uiState.attendanceState && canPostAttendance) {
                                    DiningPausedAdvisoryCard(tokens = tokens)
                                }
                            }
                        }

                        // Right Column: Tomorrow's Dining Bento & Weekly Routine
                        Column(
                            modifier = Modifier.weight(1.2f),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            if (canEnterMealCount && (uiState.attendanceState || !canPostAttendance)) {
                                TomorrowDiningBentoCard(
                                    uiState = uiState,
                                    tokens = tokens,
                                    onUpdateDaily = onUpdateDaily
                                )
                            }

                            if (canEnterMealCount) {
                                WeeklyRoutineTriggerCard(
                                    weeklyUpdateCount = uiState.weeklyUpdateCount,
                                    tokens = tokens,
                                    onOpenWeeklyRoutine = { showWeeklyDialog = true }
                                )
                            }
                        }
                    }
                } else {
                    // Compact Phone Layout: Seamless Vertical Sanctuary Stack
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (uiState.user != null && !canPostAttendance && !canEnterMealCount) {
                            SoftPermissionAdvisoryCard(tokens = tokens)
                        } else {
                            if (canPostAttendance) {
                                AttendanceStatusCard(
                                    isPresent = uiState.attendanceState,
                                    isLoading = uiState.attendanceLoading,
                                    onToggleAttendance = onToggleAttendance
                                )
                            }

                            if (canEnterMealCount && !uiState.attendanceState && canPostAttendance) {
                                DiningPausedAdvisoryCard(tokens = tokens)
                            }

                            if (canEnterMealCount && (uiState.attendanceState || !canPostAttendance)) {
                                TomorrowDiningBentoCard(
                                    uiState = uiState,
                                    tokens = tokens,
                                    onUpdateDaily = onUpdateDaily
                                )
                            }

                            if (canEnterMealCount) {
                                WeeklyRoutineTriggerCard(
                                    weeklyUpdateCount = uiState.weeklyUpdateCount,
                                    tokens = tokens,
                                    onOpenWeeklyRoutine = { showWeeklyDialog = true }
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }

    if (showWeeklyDialog) {
        WeeklyPlanDialog(
            initialPlan = uiState.weeklyPlan,
            isLoading = uiState.planLoading,
            onDismiss = { showWeeklyDialog = false },
            onSubmit = { plan ->
                onUpdateWeekly(plan) {
                    showWeeklyDialog = false
                }
            }
        )
    }
}

// =========================================================================
// 3. TOMORROW'S DINING BENTO CARD (Three-Column Tactile Pill Selector)
// =========================================================================
/**
 * Tomorrow's Dining Bento:
 * Enclosed in a 28dp pure white card with gentle elevation.
 * Displays Breakfast, Lunch, and Dinner inside a three-column horizontal pill selector
 * indicating active and skipped states with tactile color shifts.
 */
@Composable
private fun TomorrowDiningBentoCard(
    uiState: MyStatusUiState,
    tokens: HostelPaletteTokens,
    onUpdateDaily: (Boolean, Boolean, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var isEditing by remember(uiState.dailyStatus) { mutableStateOf(false) }

    val status = uiState.dailyStatus
    var bf by remember(status) { mutableStateOf(status?.next_day_bf ?: false) }
    var ln by remember(status) { mutableStateOf(status?.next_day_ln ?: false) }
    var dn by remember(status) { mutableStateOf(status?.next_day_dn ?: false) }

    val menus = uiState.tomorrowMenu
    val bfItem = remember(menus) {
        menus.find { it.mealTime.name == "BREAKFAST" }?.items?.firstOrNull() ?: "Not Decided Yet"
    }
    val lnItem = remember(menus) {
        menus.find { it.mealTime.name == "LUNCH" }?.items?.firstOrNull() ?: "Not Decided Yet"
    }
    val dnItem = remember(menus) {
        menus.find { it.mealTime.name == "DINNER" }?.items?.firstOrNull() ?: "Not Decided Yet"
    }

    val activeCount = remember(bf, ln, dn) {
        listOf(bf, ln, dn).count { it }
    }

    val areTogglesEnabled = !uiState.isVerified || isEditing
    val hasConfirmed = uiState.hasConfirmedToday
    val canEdit = uiState.canEdit

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = BentoCardShape,
        colors = CardDefaults.elevatedCardColors(containerColor = tokens.cardSurface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Row: Title & Active Summary Stamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.dailyStatus?.plan_label ?: "Tomorrow's Dining",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = tokens.headingInk
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Auto-synced from routine • Tap to toggle",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                }

                Surface(
                    shape = CapsuleShape,
                    color = tokens.tonalWellFill
                ) {
                    Text(
                        text = "$activeCount of 3 Active",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = tokens.brandPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (uiState.planLoading && uiState.dailyStatus == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = tokens.brandPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else {
                // Three-Column Tactile Meal Pill Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MealColumnPill(
                        name = "Breakfast",
                        mealCode = "BF",
                        dishName = bfItem,
                        icon = Icons.Default.WbSunny,
                        isActive = bf,
                        isEnabled = areTogglesEnabled,
                        tokens = tokens,
                        onClick = { bf = !bf },
                        modifier = Modifier.weight(1f)
                    )
                    MealColumnPill(
                        name = "Lunch",
                        mealCode = "LN",
                        dishName = lnItem,
                        icon = Icons.Default.Restaurant,
                        isActive = ln,
                        isEnabled = areTogglesEnabled,
                        tokens = tokens,
                        onClick = { ln = !ln },
                        modifier = Modifier.weight(1f)
                    )
                    MealColumnPill(
                        name = "Dinner",
                        mealCode = "DN",
                        dishName = dnItem,
                        icon = Icons.Default.NightsStay,
                        isActive = dn,
                        isEnabled = areTogglesEnabled,
                        tokens = tokens,
                        onClick = { dn = !dn },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Collapsed Metadata Layer: Clean summary of planned menu items
                Surface(
                    shape = InnerSlotShape,
                    color = tokens.tonalWellFill.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = tokens.brandPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (activeCount == 0) "No meals planned for tomorrow"
                            else "Planned: " + listOfNotNull(
                                if (bf) "BF ($bfItem)" else null,
                                if (ln) "LN ($lnItem)" else null,
                                if (dn) "DN ($dnItem)" else null
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.subtitleInk,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Action Controls: Confirm / Edit State with Friendly Limit Handling
                if (!hasConfirmed || isEditing) {
                    val isChanged = bf != (status?.next_day_bf ?: false) ||
                            ln != (status?.next_day_ln ?: false) ||
                            dn != (status?.next_day_dn ?: false)
                    val isEnabled = !hasConfirmed || isChanged

                    LoadingButton(
                        onClick = { onUpdateDaily(bf, ln, dn) },
                        loading = uiState.planLoading,
                        enabled = isEnabled,
                        modifier = Modifier.fillMaxWidth(),
                        shape = CapsuleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.brandPrimary,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = if (isEditing) "Update Plan" else "Confirm Plan",
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CapsuleShape,
                                color = tokens.tonalWellFill,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = tokens.brandPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Verified for Tomorrow",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.brandPrimary
                                    )
                                }
                            }

                            if (canEdit) {
                                Surface(
                                    shape = CapsuleShape,
                                    color = tokens.brandContainerActive,
                                    modifier = Modifier
                                        .clickable { isEditing = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit",
                                            tint = tokens.brandPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Edit",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.brandPrimary
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Daily updates used: ${uiState.confirmationCount}/5",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (!canEdit) AbsentInk else tokens.subtitleInk
                            )
                        }

                        if (!canEdit) {
                            Surface(
                                shape = InnerSlotShape,
                                color = AbsentContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Daily update limit reached (5/5). Resets automatically tomorrow.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AbsentInk,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * MealColumnPill:
 * Tactile pill representing an individual meal (BF, LN, DN) in the 3-column layout.
 * Shifts smoothly between Active and Skipped states with zero 1dp borders.
 */
@Composable
private fun MealColumnPill(
    name: String,
    mealCode: String,
    dishName: String,
    icon: ImageVector,
    isActive: Boolean,
    isEnabled: Boolean,
    tokens: HostelPaletteTokens,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillBgColor by animateColorAsState(
        targetValue = if (isActive) tokens.brandContainerActive else tokens.tonalWellFill.copy(alpha = 0.55f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "mealPillBg"
    )

    val pillInkColor by animateColorAsState(
        targetValue = if (isActive) tokens.brandPrimary else tokens.subtitleInk.copy(alpha = 0.65f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "mealPillInk"
    )

    Box(
        modifier = modifier
            .clip(MealSelectorPillShape)
            .background(pillBgColor)
            .clickable(enabled = isEnabled, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Icon glyph with active dot
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (isActive) tokens.cardSurface else tokens.tonalWellFill),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = name,
                    tint = pillInkColor,
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (isActive) tokens.headingInk else tokens.subtitleInk,
                maxLines = 1
            )

            // Tactile Status Pill
            Surface(
                shape = CapsuleShape,
                color = if (isActive) tokens.brandPrimary else tokens.subtitleInk.copy(alpha = 0.12f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Default.Check else Icons.Default.Close,
                        contentDescription = null,
                        tint = if (isActive) Color.White else tokens.subtitleInk.copy(alpha = 0.7f),
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = if (isActive) "OPT IN" else "SKIP",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isActive) Color.White else tokens.subtitleInk.copy(alpha = 0.7f)
                    )
                }
            }

            Text(
                text = parseMenuText(dishName),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp,
                color = tokens.subtitleInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

// =========================================================================
// 4. WEEKLY ROUTINE TRIGGER BENTO CARD
// =========================================================================
@Composable
private fun WeeklyRoutineTriggerCard(
    weeklyUpdateCount: Int,
    tokens: HostelPaletteTokens,
    onOpenWeeklyRoutine: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLimitReached = weeklyUpdateCount >= 5

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = BentoCardShape,
        colors = CardDefaults.elevatedCardColors(containerColor = tokens.cardSurface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(InnerSlotShape)
                        .background(tokens.blobAccentPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = null,
                        tint = tokens.brandPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Weekly Diet Routine",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = tokens.headingInk
                    )
                    Text(
                        text = "Configure default recurring meals (Mon–Sun)",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                }

                Surface(
                    shape = CapsuleShape,
                    color = if (isLimitReached) tokens.tonalWellFill else tokens.brandPrimary,
                    modifier = Modifier.clickable(enabled = !isLimitReached, onClick = onOpenWeeklyRoutine)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Configure",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isLimitReached) tokens.subtitleInk.copy(alpha = 0.5f) else Color.White
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = if (isLimitReached) tokens.subtitleInk.copy(alpha = 0.5f) else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Weekly updates used: $weeklyUpdateCount/5",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLimitReached) AbsentInk else tokens.subtitleInk
                )

                if (isLimitReached) {
                    Text(
                        text = "Weekly limit reached",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = AbsentInk
                    )
                }
            }
        }
    }
}

// =========================================================================
// 5. SOFT PERMISSION ADVISORY CARD (Zero punitive red-alert wireframes)
// =========================================================================
/**
 * Soft Permission Advisory:
 * When student permissions restrict attendance or count updates, render a warm, friendly
 * pastel bento container with a soft lock medallion and polite advisory copy.
 */
@Composable
private fun SoftPermissionAdvisoryCard(
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        shape = BentoCardShape,
        colors = CardDefaults.elevatedCardColors(containerColor = tokens.cardSurface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Soft lock medallion in BlobAccentPrimary (gentle pastel halo)
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(tokens.blobAccentPrimary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Managed Permissions",
                    modifier = Modifier.size(32.dp),
                    tint = tokens.brandPrimary
                )
            }

            Text(
                text = "Attendance & Dining Managed",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = tokens.headingInk,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Your account attendance and dining entries are currently coordinated by hostel administration. Please reach out to your hostel warden if you require self-serve update privileges.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.subtitleInk,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )
        }
    }
}

/**
 * Informational card when attendance is currently 'Away', advising the student
 * that dining plan adjustments unlock upon toggling back to 'At Hostel'.
 */
@Composable
private fun DiningPausedAdvisoryCard(
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = BentoCardShape,
        color = tokens.tonalWellFill,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(tokens.cardSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = tokens.brandPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Dining Plan Paused While Away",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
                Text(
                    text = "Swipe status above to 'At Hostel' to manage tomorrow's meals.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk
                )
            }
        }
    }
}

// =========================================================================
// 6. EXPRESSIVE DAYLIGHT BACKDROP (Pinned corner halos)
// =========================================================================
@Composable
private fun StatusDaylightBackdrop(
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    val rawPolygonPath = remember { ScallopedBackdropPolygon.toPath().asComposePath() }

    Box(modifier = modifier.fillMaxSize()) {
        // Scalloped Cookie Halo Blob in BlobAccentPrimary on Top-Left
        Canvas(
            modifier = Modifier
                .size(260.dp)
                .offset(x = (-50).dp, y = (-30).dp)
                .graphicsLayer { clip = false }
        ) {
            val sizePx = size.minDimension * 1.15f
            val left = (size.width - sizePx) / 2f
            val top = (size.height - sizePx) / 2f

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

        // Tilted squircle in BlobAccentSecondary on Top-Right rotated 14deg
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(140.dp)
                .offset(x = 30.dp, y = 10.dp)
                .rotate(14f)
                .clip(DecorativeSquircleShape)
                .background(tokens.blobAccentSecondary.copy(alpha = 0.75f))
        )
    }
}

// =========================================================================
// 7. DAYLIGHT PREVIEWS
// =========================================================================
@Preview(name = "My Status Screen - Present State", showBackground = true)
@Composable
fun MyStatusScreenPresentPreview() {
    GCESHostelTheme(darkTheme = false) {
        MyStatusScreen(
            uiState = MyStatusUiState(
                attendanceState = true,
                dailyStatus = DailyStatusResponse(
                    next_day_bf = true,
                    next_day_ln = true,
                    next_day_dn = false,
                    confirmationCount = 1,
                    hasConfirmedToday = true,
                    isVerified = false,
                    plan_label = "Tomorrow's Dining"
                ),
                confirmationCount = 1,
                weeklyUpdateCount = 2,
                hasConfirmedToday = true,
                canEdit = true,
                user = null
            ),
            onToggleAttendance = {},
            onUpdateDaily = { _, _, _ -> },
            onUpdateWeekly = { _, _ -> }
        )
    }
}

@Preview(name = "My Status Screen - Absent State", showBackground = true)
@Composable
fun MyStatusScreenAbsentPreview() {
    GCESHostelTheme(darkTheme = false) {
        MyStatusScreen(
            uiState = MyStatusUiState(
                attendanceState = false,
                dailyStatus = DailyStatusResponse(
                    next_day_bf = false,
                    next_day_ln = false,
                    next_day_dn = false,
                    confirmationCount = 0,
                    hasConfirmedToday = false,
                    isVerified = false,
                    plan_label = "Tomorrow's Dining"
                ),
                confirmationCount = 0,
                weeklyUpdateCount = 0,
                hasConfirmedToday = false,
                canEdit = true,
                user = null
            ),
            onToggleAttendance = {},
            onUpdateDaily = { _, _, _ -> },
            onUpdateWeekly = { _, _ -> }
        )
    }
}
