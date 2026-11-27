package com.barath.gceshostel.ui.screen.status

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AdminLevel
import com.barath.common.data.Staff
import com.barath.common.data.Student
import com.barath.common.dto.DailyMessStatsDto
import com.barath.common.dto.MealWastageEntry
import com.barath.common.dto.MessWastageDto
import com.barath.common.dto.MessWastageRequest
import com.barath.common.dto.SQLAttendance
import com.barath.common.dto.SQLToken
import com.barath.common.dto.TokenStatsItem
import com.barath.common.dto.TokenStatsResponse
import com.barath.gceshostel.ui.components.ExpressiveButton
import com.barath.gceshostel.ui.components.ExpressiveCard
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.HostelCircleIconButton
import com.barath.gceshostel.ui.components.HostelSegmentedTabBar
import com.barath.gceshostel.ui.components.HostelSegmentedTabItem
import com.barath.gceshostel.ui.components.HostelSubScreenScaffold
import com.barath.gceshostel.ui.components.PolygonLoader
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.Haptics
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.MotionTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.theme.rememberReducedMotion
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val STATUS_DAY_OF_WEEK_FORMATTER = DateTimeFormatter.ofPattern("EEEE", Locale.US)
private val STATUS_YEAR_LIST = listOf(1, 2, 3, 4)
private val WASTAGE_OPTIONS = listOf("NONE", "WASTAGE", "SHORTAGE")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewStatusRoute(
    onShowToast: (String) -> Unit,
    windowSizeClass: WindowSizeClass? = null,
    viewModel: ViewStatusViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val user by viewModel.user.collectAsStateWithLifecycle()
    val isCompactHeight = windowSizeClass?.heightSizeClass == WindowHeightSizeClass.Compact

    val canViewTokenStats = user?.permission?.tokenCap?.canView == true
    val tabs = remember(canViewTokenStats) {
        val list = mutableListOf("Attendance", "Food Count")
        if (canViewTokenStats) {
            list.add("Token Count")
        }
        list
    }
    val segmentedTabs = remember(tabs) {
        tabs.map { title ->
            HostelSegmentedTabItem(
                label = title,
                testTag = "status_tab_${title.lowercase().replace(" ", "_")}"
            )
        }
    }

    val safeTab = if (uiState.selectedTab >= tabs.size) 0 else uiState.selectedTab

    if (uiState.selectedClassForSubscribers != null) {
        val target = uiState.selectedClassForSubscribers!!
        val currentUser = user
        val userGender = if (currentUser is Student && currentUser.admin_level != AdminLevel.DEV_ADMIN && currentUser.admin_level != AdminLevel.HEAD) {
            currentUser.gender.name
        } else {
            ""
        }
        val cacheKey = "${target.tokenName}_${target.year}_${target.dept}_${userGender}_${uiState.tokenDate ?: ""}"
        val isLoading = uiState.subscribersLoading.contains(cacheKey)
        ClassSubscribersFullScreen(
            target = target,
            subscribers = uiState.subscribers,
            isLoading = isLoading,
            selectedDate = uiState.tokenDate,
            userGender = userGender,
            onBack = { viewModel.selectClassForSubscribers(null) }
        )
    } else if (uiState.selectedTokenForBreakdown != null) {
        val tokenStat = uiState.selectedTokenForBreakdown!!
        ClassBreakdownFullScreen(
            tokenStat = tokenStat,
            user = user,
            onBack = { viewModel.selectTokenForBreakdown(null) },
            onSelectClass = { target -> viewModel.selectClassForSubscribers(target) }
        )
    } else {
        HostelSubScreenScaffold(
            title = "View Status",
            onNavBack = LocalOnBack.current,
            actions = {
                HostelCircleIconButton(
                    icon = Icons.Filled.Refresh,
                    contentDescription = "Refresh status",
                    onClick = { viewModel.refreshCurrentTab(onShowToast) },
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("status_refresh_button")
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize()
                ) {
                    HostelSegmentedTabBar(
                        tabs = segmentedTabs,
                        selectedIndex = safeTab,
                        onTabSelected = { viewModel.onTabChanged(it) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        containerColor = tokens.cardSurface,
                        activePillColor = tokens.brandContainerActive,
                        activeContentColor = tokens.onBrandContainerActive
                    )

                        when (tabs.getOrNull(safeTab)) {
                            "Attendance" -> AttendanceTabContent(
                                attendanceData = uiState.attendanceData,
                                date = uiState.attendanceDate,
                                dayOfWeek = uiState.attendanceDayOfWeek,
                                isLoading = uiState.attendanceLoading,
                                error = uiState.attendanceError,
                                onRetry = { viewModel.loadAttendanceData(onShowToast) },
                                isCompactHeight = isCompactHeight
                            )

                            "Food Count" -> FoodCountTabContent(
                                stats = uiState.countStats,
                                isLoading = uiState.countLoading,
                                error = uiState.countError,
                                selectedDate = uiState.countDate,
                                onDateSelected = { viewModel.loadCountStats(it) },
                                onRetry = { viewModel.loadCountStats() },
                                canEdit = run {
                                    val u = user
                                    u is Student && (u.admin_level == AdminLevel.HEAD || u.admin_level == AdminLevel.DEV_ADMIN)
                                },
                                wastage = uiState.wastage,
                                wastageLoading = uiState.wastageLoading,
                                wastageSaving = uiState.wastageSaving,
                                onLoadWastage = { date -> viewModel.loadWastage(date, onShowToast) },
                                onSaveWastage = { req, onDone -> viewModel.saveWastage(req, onShowToast, onDone) }
                            )

                            "Token Count" -> TokenCountTabContent(
                                stats = uiState.tokenStats,
                                isLoading = uiState.tokenLoading,
                                error = uiState.tokenError,
                                subscribers = uiState.subscribers,
                                subscribersLoading = uiState.subscribersLoading,
                                user = user,
                                selectedDate = uiState.tokenDate,
                                onDateSelected = { viewModel.loadTokenStats(it) },
                                onOpenBreakdown = { token -> onTokenBreakdown(token, user, viewModel) },
                                onRetry = { viewModel.loadTokenStats() }
                            )
                        }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// ATTENDANCE TAB
// ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceTabContent(
    attendanceData: List<SQLAttendance>,
    date: String = "",
    dayOfWeek: String = "",
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    isCompactHeight: Boolean = false
) {
    val tokens = LocalHostelTokens.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            isLoading -> PolygonLoader(color = tokens.brandPrimary)
            error != null -> ErrorState(onRetry)

            else -> {
                var selectedGender by remember { mutableStateOf("All") }
                val options = remember { listOf("All", "Male", "Female") }

                val filteredData = remember(attendanceData, selectedGender) {
                    val validData = attendanceData.filter { it.year != 0 }
                    if (selectedGender == "All") validData
                    else validData.filter { it.gender.equals(selectedGender, ignoreCase = true) }
                }

                val stats by remember(filteredData) {
                    derivedStateOf {
                        var presentTotal = 0
                        var capacityTotal = 0
                        val yearPresentMap = HashMap<Int, Int>()
                        val yearDeptMutable = HashMap<Int, HashMap<String, IntArray>>()

                        for (entry in filteredData) {
                            presentTotal += entry.presentCount
                            capacityTotal += entry.totalDeptWise
                            yearPresentMap[entry.year] = (yearPresentMap[entry.year] ?: 0) + entry.presentCount
                            val deptMap = yearDeptMutable.getOrPut(entry.year) { HashMap() }
                            val counts = deptMap.getOrPut(entry.dept) { IntArray(2) }
                            counts[0] += entry.presentCount
                            counts[1] += entry.totalDeptWise
                        }

                        val sortedYears = yearDeptMutable.keys.sorted().map { yr ->
                            val deptList = yearDeptMutable[yr]!!.entries
                                .map { (dept, counts) -> dept to DeptAttendanceStats(counts[0], counts[1]) }
                                .sortedByDescending { it.second.present }
                            yr to deptList
                        }

                        AttendanceSummaryStats(
                            present = presentTotal,
                            capacity = capacityTotal,
                            byYear = yearPresentMap,
                            sortedYears = sortedYears
                        )
                    }
                }

                val view = LocalView.current
                PullToRefreshBox(
                    isRefreshing = isLoading,
                    onRefresh = onRetry,
                    modifier = Modifier.fillMaxSize()
                ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "gender_filter_row", contentType = "gender_filter_row") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(options, key = { it }, contentType = { "gender_chip" }) { option ->
                                val selected = selectedGender == option
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        Haptics.clockTick(view)
                                        selectedGender = option
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("attendance_gender_filter_${option.lowercase()}"),
                                    shape = ShapePill,
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = tokens.cardSurface,
                                        labelColor = tokens.bodyInk,
                                        selectedContainerColor = tokens.brandContainerActive,
                                        selectedLabelColor = tokens.onBrandContainerActive,
                                        selectedLeadingIconColor = tokens.onBrandContainerActive
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = tokens.cardBorder,
                                        selectedBorderColor = tokens.brandPrimary.copy(alpha = 0.45f)
                                    ),
                                    label = {
                                        Text(
                                            option,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = if (selected) {
                                        { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                                    } else null
                                )
                            }
                        }
                    }

                    item(key = "attendance_hero", contentType = "attendance_hero") {
                        AttendanceHeroCard(
                            present = stats.present,
                            total = stats.capacity,
                            label = if (selectedGender == "All") "Total Attendance" else "$selectedGender Attendance",
                            date = date,
                            dayOfWeek = dayOfWeek,
                            compact = isCompactHeight
                        )
                    }

                    if (stats.sortedYears.isEmpty()) {
                        item(key = "attendance_empty", contentType = "empty_state") {
                            EmptyState("No attendance records available", onRefresh = onRetry)
                        }
                    } else {
                        items(
                            items = stats.sortedYears,
                            key = { (year, _) -> "year_$year" },
                            contentType = { "year_card" }
                        ) { (year, depts) ->
                            YearAttendanceCard(
                                year = year,
                                yearTotal = stats.byYear[year] ?: 0,
                                departments = depts,
                                totalStudents = stats.present,
                                modifier = Modifier.animateItem()
                            )
                        }
                    }

                    item(key = "attendance_nav_spacer", contentType = "spacer") { Spacer(Modifier.navigationBarsPadding()) }
                }
                }
            }
        }
    }
}

@Composable
fun AttendanceHeroCard(
    present: Int,
    total: Int,
    label: String,
    date: String = "",
    dayOfWeek: String = "",
    compact: Boolean = false
) {
    val tokens = LocalHostelTokens.current
    val reducedMotion = rememberReducedMotion()
    val percentage = if (total > 0) (present.toFloat() / total).coerceIn(0f, 1f) else 0f
    val animatedPctState = animateFloatAsState(
        targetValue = percentage,
        animationSpec = if (reducedMotion) snap() else MotionTokens.fluidTween(900),
        label = "pct"
    )

    val primaryColor = tokens.brandPrimary
    val trackColor = tokens.tonalWellFill

    val (badgeBg, badgeInk, badgeLabel) = when {
        percentage >= 0.75f -> Triple(tokens.successBg, tokens.successInk, "High Occupancy")
        percentage >= 0.5f -> Triple(tokens.warningBg, tokens.warningInk, "Moderate Occupancy")
        else -> Triple(tokens.errorSoftBg, tokens.errorSoftInk, "Low Occupancy")
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    label.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.subtitleInk,
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        present.toString(),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Black,
                        color = tokens.brandPrimary
                    )
                    Text(
                        "/ $total",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.subtitleInk,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                if (date.isNotBlank() && dayOfWeek.isNotBlank()) {
                    Text(
                        text = "$dayOfWeek, $date",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.bodyInk,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Surface(
                    color = badgeBg,
                    shape = ShapePill
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = badgeInk,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .size(if (compact) 76.dp else 94.dp)
                    .drawWithCache {
                        val stroke = Stroke(10.dp.toPx(), cap = StrokeCap.Round)
                        onDrawBehind {
                            val sweepAngle = animatedPctState.value * 270f
                            drawArc(
                                color = trackColor,
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                style = stroke
                            )
                            drawArc(
                                color = primaryColor,
                                startAngle = 135f,
                                sweepAngle = sweepAngle,
                                useCenter = false,
                                style = stroke
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "${(percentage * 100).toInt()}%",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = tokens.headingInk
                )
            }
        }
        HorizontalDivider(color = tokens.dividerHairline)
    }
}

private class AttendanceSummaryStats(
    val present: Int,
    val capacity: Int,
    val byYear: Map<Int, Int>,
    val sortedYears: List<Pair<Int, List<Pair<String, DeptAttendanceStats>>>>
)

data class DeptAttendanceStats(val present: Int, val capacity: Int)

@Composable
fun YearAttendanceCard(
    year: Int,
    yearTotal: Int,
    departments: List<Pair<String, DeptAttendanceStats>>,
    totalStudents: Int,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    val yearLabel = when (year) {
        1 -> "1st Year"
        2 -> "2nd Year"
        3 -> "3rd Year"
        4 -> "4th Year"
        else -> "Year $year"
    }
    val yearIcon: ImageVector = when (year) {
        1 -> Icons.Filled.LooksOne
        2 -> Icons.Filled.LooksTwo
        3 -> Icons.Filled.Looks3
        4 -> Icons.Filled.Looks4
        else -> Icons.Filled.School
    }
    val yearPct = if (totalStudents > 0) yearTotal.toFloat() / totalStudents else 0f

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ShapeBentoTile,
        color = tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.52f else 0.72f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(ShapeInnerSlot)
                        .background(tokens.tonalWellFill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        yearIcon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = tokens.brandPrimary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        yearLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk
                    )
                    Text(
                        "${(yearPct * 100).toInt()}% of present students",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                }
                Surface(
                    color = tokens.brandContainerActive,
                    shape = ShapePill
                ) {
                    Text(
                        yearTotal.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = tokens.onBrandContainerActive,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            HorizontalDivider(color = tokens.dividerHairline)

            departments.forEach { (dept, deptStats) ->
                DepartmentRow(dept, deptStats.present, deptStats.capacity)
            }
        }
    }
}

@Composable
fun DepartmentRow(department: String, count: Int, capacity: Int) {
    val tokens = LocalHostelTokens.current
    val reducedMotion = rememberReducedMotion()
    val percentage = if (capacity > 0) (count.toFloat() / capacity).coerceIn(0f, 1f) else 0f
    val animPctState = animateFloatAsState(
        targetValue = percentage,
        animationSpec = if (reducedMotion) snap() else MotionTokens.fluidTween(800),
        label = "deptPct"
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                department,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = tokens.bodyInk
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "${(percentage * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.subtitleInk
                )
                Surface(
                    color = tokens.tonalWellFill,
                    shape = ShapeInnerSlot
                ) {
                    Text(
                        "$count / $capacity",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.brandPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(ShapePill)
                .background(tokens.tonalWellFill)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .layout { measurable, constraints ->
                        val w = (constraints.maxWidth * animPctState.value)
                            .roundToInt()
                            .coerceIn(0, constraints.maxWidth)
                        val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                        layout(w, placeable.height) {
                            placeable.placeRelative(0, 0)
                        }
                    }
                    .clip(ShapePill)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                tokens.brandPrimary.copy(alpha = 0.65f),
                                tokens.brandPrimary
                            )
                        )
                    )
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────
// FOOD COUNT TAB
// ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodCountTabContent(
    stats: DailyMessStatsDto?,
    isLoading: Boolean,
    error: String?,
    selectedDate: String? = null,
    onDateSelected: (String?) -> Unit = {},
    onRetry: () -> Unit,
    canEdit: Boolean = false,
    wastage: MessWastageDto? = null,
    wastageLoading: Boolean = false,
    wastageSaving: Boolean = false,
    onLoadWastage: (String) -> Unit = {},
    onSaveWastage: (MessWastageRequest, () -> Unit) -> Unit = { _, _ -> }
) {
    val tokens = LocalHostelTokens.current
    var showDatePicker by remember { mutableStateOf(false) }
    var showWastageDialog by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate?.let {
                try {
                    LocalDate.parse(it, DateTimeFormatter.ISO_LOCAL_DATE)
                        .atStartOfDay(ZoneOffset.UTC)
                        .toInstant()
                        .toEpochMilli()
                } catch (e: Exception) {
                    null
                }
            } ?: (System.currentTimeMillis() + 86400000L)
        )

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val formattedDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                            .format(DateTimeFormatter.ISO_LOCAL_DATE)
                        onDateSelected(formattedDate)
                    }
                    showDatePicker = false
                }) {
                    Text("Apply date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    val currentTargetDateStr = when {
        !selectedDate.isNullOrBlank() -> selectedDate
        !stats?.plan_date.isNullOrBlank() -> stats!!.plan_date
        else -> remember { LocalDate.now().plusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE) }
    }

    val maxAllowedDateStr = remember { LocalDate.now().plusDays(2).format(DateTimeFormatter.ISO_LOCAL_DATE) }
    val isNextEnabled = currentTargetDateStr < maxAllowedDateStr && error == null
    val dayOfWeekTitle = remember(currentTargetDateStr) { getDayOfWeekName(currentTargetDateStr) }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            shape = ShapeBentoTile,
            color = tokens.cardSurface,
            border = BorderStroke(1.dp, tokens.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(tokens.tonalWellFill),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Restaurant,
                            contentDescription = null,
                            tint = tokens.brandPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = dayOfWeekTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = tokens.headingInk
                        )
                        Text(
                            text = currentTargetDateStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.subtitleInk
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onDateSelected(offsetDateString(currentTargetDateStr, -1)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("food_prev_day_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ChevronLeft,
                            contentDescription = "Previous Day",
                            tint = tokens.brandPrimary
                        )
                    }

                    IconButton(
                        onClick = { onDateSelected(offsetDateString(currentTargetDateStr, 1)) },
                        enabled = isNextEnabled,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("food_next_day_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = "Next Day",
                            tint = if (isNextEnabled) tokens.brandPrimary else tokens.subtitleInk.copy(alpha = 0.35f)
                        )
                    }

                    IconButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("food_pick_date_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = "Select Date",
                            tint = tokens.brandPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (selectedDate != null) {
                        IconButton(
                            onClick = { onDateSelected(null) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("food_clear_date_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear Custom Date",
                                tint = tokens.scoreCoralInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when {
                isLoading -> PolygonLoader(color = tokens.brandPrimary)
                error != null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(tokens.scoreCoralBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = tokens.scoreCoralInk,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Text(
                            text = "No food count data available for $currentTargetDateStr",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.subtitleInk,
                            textAlign = TextAlign.Center
                        )
                        ExpressiveButton(
                            onClick = onRetry,
                            shape = ShapePill
                        ) {
                            Text("Retry", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                stats != null -> FoodCountContent(
                    stats = stats,
                    canEdit = canEdit,
                    onOpenWastage = { showWastageDialog = true }
                )

                else -> EmptyState("No food count data available for $currentTargetDateStr", onRefresh = onRetry)
            }
        }
    }

    if (showWastageDialog) {
        val todayStr = remember { LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE) }
        WastageDialog(
            initialDate = todayStr,
            wastage = wastage,
            isLoading = wastageLoading,
            isSaving = wastageSaving,
            onDateChanged = onLoadWastage,
            onSave = onSaveWastage,
            onDismiss = { showWastageDialog = false }
        )
    }
}

private data class FoodCountMealData(
    val name: String,
    val icon: ImageVector,
    val total: Long,
    val male: Long, val female: Long,
    val maleVerified: Long, val femaleVerified: Long,
    val maleAuto: Long, val femaleAuto: Long,
    val wastageType: String = "NONE",
    val wastageQty: Int = 0
)

@Composable
fun FoodCountContent(
    stats: DailyMessStatsDto,
    canEdit: Boolean = false,
    onOpenWastage: () -> Unit = {}
) {
    val tokens = LocalHostelTokens.current
    val meals = remember(stats) {
        listOf(
            FoodCountMealData("Breakfast", Icons.Filled.FreeBreakfast, stats.total_bf, stats.male_bf, stats.female_bf, stats.male_bf_verified, stats.female_bf_verified, stats.male_bf_auto, stats.female_bf_auto, stats.bf_wastage_type, stats.bf_wastage_qty),
            FoodCountMealData("Lunch", Icons.Filled.LunchDining, stats.total_ln, stats.male_ln, stats.female_ln, stats.male_ln_verified, stats.female_ln_verified, stats.male_ln_auto, stats.female_ln_auto, stats.ln_wastage_type, stats.ln_wastage_qty),
            FoodCountMealData("Dinner", Icons.Filled.DinnerDining, stats.total_dn, stats.male_dn, stats.female_dn, stats.male_dn_verified, stats.female_dn_verified, stats.male_dn_auto, stats.female_dn_auto, stats.dn_wastage_type, stats.dn_wastage_qty)
        )
    }
    val grandTotal = stats.total_bf + stats.total_ln + stats.total_dn

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (canEdit) {
            item(key = "wastage_cta", contentType = "wastage_cta") {
                Surface(
                    onClick = onOpenWastage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("enter_wastage_button"),
                    shape = ShapeBentoTile,
                    color = tokens.brandContainerActive,
                    border = BorderStroke(1.dp, tokens.brandPrimary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Filled.EditNote,
                            contentDescription = null,
                            tint = tokens.onBrandContainerActive,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Enter Food Wastage / Shortage",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.onBrandContainerActive
                        )
                    }
                }
            }
        }

        item(key = "food_hero", contentType = "food_hero") {
            FoodHeroCard(
                grandTotal = grandTotal,
                planLabel = stats.plan_label,
                planDate = stats.plan_date,
                meals = meals
            )
        }

        if (stats.total_unverified > 0) {
            item(key = "unverified_banner", contentType = "warning_banner") {
                Surface(
                    color = tokens.warningBg,
                    shape = ShapeBentoTile,
                    border = BorderStroke(1.dp, tokens.warningInk.copy(alpha = 0.22f))
                ) {
                    Row(
                        modifier = Modifier
                            .padding(14.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Filled.Info,
                            contentDescription = null,
                            tint = tokens.warningInk,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            "${stats.total_unverified} students pending verification",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.warningInk
                        )
                    }
                }
            }
        }

        items(meals, key = { it.name }, contentType = { "meal_detail" }) { meal ->
            MealDetailCard(
                mealName = meal.name,
                icon = meal.icon,
                total = meal.total,
                male = meal.male,
                female = meal.female,
                maleVerified = meal.maleVerified,
                femaleVerified = meal.femaleVerified,
                maleAuto = meal.maleAuto,
                femaleAuto = meal.femaleAuto,
                grandTotal = grandTotal,
                wastageType = meal.wastageType,
                wastageQty = meal.wastageQty
            )
        }

        item(key = "food_nav_spacer", contentType = "spacer") { Spacer(Modifier.navigationBarsPadding()) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WastageDialog(
    initialDate: String,
    wastage: MessWastageDto?,
    isLoading: Boolean,
    isSaving: Boolean,
    onDateChanged: (String) -> Unit,
    onSave: (MessWastageRequest, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    var dialogDate by remember { mutableStateOf(initialDate) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var bfType by remember { mutableStateOf("NONE") }
    var bfQty by remember { mutableStateOf("") }
    var lnType by remember { mutableStateOf("NONE") }
    var lnQty by remember { mutableStateOf("") }
    var dnType by remember { mutableStateOf("NONE") }
    var dnQty by remember { mutableStateOf("") }

    LaunchedEffect(dialogDate) { onDateChanged(dialogDate) }
    val todayStr = remember { LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE) }
    val isFutureDate = dialogDate > todayStr
    LaunchedEffect(wastage) {
        if (wastage != null && wastage.date == dialogDate) {
            bfType = wastage.breakfast.type
            bfQty = wastage.breakfast.qty.takeIf { it > 0 }?.toString() ?: ""
            lnType = wastage.lunch.type
            lnQty = wastage.lunch.qty.takeIf { it > 0 }?.toString() ?: ""
            dnType = wastage.dinner.type
            dnQty = wastage.dinner.qty.takeIf { it > 0 }?.toString() ?: ""
        }
    }

    val initialWastage = wastage?.takeIf { it.date == dialogDate }
    val isDirty = bfType != (initialWastage?.breakfast?.type ?: "NONE") ||
        bfQty != (initialWastage?.breakfast?.qty?.takeIf { it > 0 }?.toString() ?: "") ||
        lnType != (initialWastage?.lunch?.type ?: "NONE") ||
        lnQty != (initialWastage?.lunch?.qty?.takeIf { it > 0 }?.toString() ?: "") ||
        dnType != (initialWastage?.dinner?.type ?: "NONE") ||
        dnQty != (initialWastage?.dinner?.qty?.takeIf { it > 0 }?.toString() ?: "")

    val requestClose = {
        if (!isSaving) {
            if (isDirty) showDiscardConfirm = true else onDismiss()
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            containerColor = tokens.cardSurface,
            title = {
                Text(
                    "Discard unsaved changes?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
            },
            text = {
                Text(
                    "Your wastage and shortage entries for $dialogDate have not been saved.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.subtitleInk
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardConfirm = false
                    onDismiss()
                }) {
                    Text("Discard", color = tokens.errorSoftInk, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text("Keep editing", color = tokens.headingInk)
                }
            }
        )
    }

    if (showDatePicker) {
        val todayUtcMidnight = remember {
            LocalDate.parse(todayStr, DateTimeFormatter.ISO_LOCAL_DATE)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = try {
                LocalDate.parse(dialogDate, DateTimeFormatter.ISO_LOCAL_DATE)
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
            } catch (e: Exception) {
                null
            } ?: System.currentTimeMillis(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis <= todayUtcMidnight
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        dialogDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                            .format(DateTimeFormatter.ISO_LOCAL_DATE)
                    }
                    showDatePicker = false
                }) { Text("Apply date") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Dialog(
        onDismissRequest = requestClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BackHandler(enabled = !isSaving) { requestClose() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.canvasBg)
        ) {
            HostelAmbientBackdrop(tokens = tokens)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = requestClose,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("wastage_close_button")
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = tokens.headingInk
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Wastage / Shortage",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = tokens.headingInk
                            )
                            Text(
                                "$dialogDate • ${getDayOfWeekName(dialogDate)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.brandPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("wastage_date_picker_button")
                        ) {
                            Icon(
                                Icons.Filled.DateRange,
                                contentDescription = "Choose day",
                                tint = tokens.brandPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = tokens.dividerHairline)

                    if (isLoading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            PolygonLoader(color = tokens.brandPrimary)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                WastageMealSection(
                                    title = "Breakfast",
                                    icon = Icons.Filled.FreeBreakfast,
                                    type = bfType,
                                    onTypeChange = { bfType = it },
                                    qty = bfQty,
                                    onQtyChange = { bfQty = it.filter(Char::isDigit).take(5) },
                                    enabled = !isSaving
                                )
                            }
                            item {
                                WastageMealSection(
                                    title = "Lunch",
                                    icon = Icons.Filled.LunchDining,
                                    type = lnType,
                                    onTypeChange = { lnType = it },
                                    qty = lnQty,
                                    onQtyChange = { lnQty = it.filter(Char::isDigit).take(5) },
                                    enabled = !isSaving
                                )
                            }
                            item {
                                WastageMealSection(
                                    title = "Dinner",
                                    icon = Icons.Filled.DinnerDining,
                                    type = dnType,
                                    onTypeChange = { dnType = it },
                                    qty = dnQty,
                                    onQtyChange = { dnQty = it.filter(Char::isDigit).take(5) },
                                    enabled = !isSaving
                                )
                            }
                        }

                        ExpressiveButton(
                            onClick = {
                                onSave(
                                    MessWastageRequest(
                                        date = dialogDate,
                                        breakfast = MealWastageEntry(bfType, bfQty.toIntOrNull() ?: 0),
                                        lunch = MealWastageEntry(lnType, lnQty.toIntOrNull() ?: 0),
                                        dinner = MealWastageEntry(dnType, dnQty.toIntOrNull() ?: 0)
                                    ),
                                    onDismiss
                                )
                            },
                            enabled = !isFutureDate,
                            loading = isSaving,
                            shape = ShapePill,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .height(52.dp)
                                .testTag("wastage_save_button")
                        ) {
                            Text("Save for $dialogDate", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WastageMealSection(
    title: String,
    icon: ImageVector,
    type: String,
    onTypeChange: (String) -> Unit,
    qty: String,
    onQtyChange: (String) -> Unit,
    enabled: Boolean
) {
    val tokens = LocalHostelTokens.current
    ExpressiveCard(
        onClick = null,
        modifier = Modifier.fillMaxWidth(),
        containerColor = tokens.cardSurface
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(ShapeInnerSlot)
                        .background(tokens.tonalWellFill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = tokens.brandPrimary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
            }
            val view = LocalView.current
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WASTAGE_OPTIONS.forEach { option ->
                    val selected = type == option
                    FilterChip(
                        selected = selected,
                        onClick = {
                            Haptics.clockTick(view)
                            onTypeChange(option)
                        },
                        enabled = enabled,
                        shape = ShapePill,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = tokens.tonalWellFill,
                            labelColor = tokens.bodyInk,
                            selectedContainerColor = tokens.brandContainerActive,
                            selectedLabelColor = tokens.onBrandContainerActive
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = enabled,
                            selected = selected,
                            borderColor = tokens.cardBorder,
                            selectedBorderColor = tokens.brandPrimary.copy(alpha = 0.4f)
                        ),
                        label = {
                            Text(
                                option.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }
            if (type == "WASTAGE" || type == "SHORTAGE") {
                OutlinedTextField(
                    value = qty,
                    onValueChange = onQtyChange,
                    enabled = enabled,
                    label = { Text(if (type == "WASTAGE") "Wasted plates" else "Short plates") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = ShapeInnerSlot,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tokens.brandPrimary,
                        unfocusedBorderColor = tokens.cardBorder,
                        focusedLabelColor = tokens.brandPrimary,
                        unfocusedLabelColor = tokens.subtitleInk
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun FoodHeroCard(
    grandTotal: Long,
    planLabel: String = "",
    planDate: String = "",
    meals: List<Any>
) {
    val tokens = LocalHostelTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
            val dayName = getDayOfWeekName(planDate.ifBlank { planLabel }).uppercase()
            val labelText = if (dayName.isNotBlank()) "TOTAL MEALS FOR $dayName" else "TOTAL MEALS TODAY"
            Surface(
                color = tokens.tonalWellFill,
                shape = ShapePill
            ) {
                Text(
                    labelText,
                    style = MaterialTheme.typography.labelMedium,
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.Bold,
                    color = tokens.brandPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
            Text(
                grandTotal.toString(),
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Black,
                color = tokens.headingInk
            )
            Text(
                "across breakfast, lunch & dinner",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.subtitleInk
            )
            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = tokens.dividerHairline)
        }
}

@Composable
fun MealDetailCard(
    mealName: String,
    icon: ImageVector,
    total: Long,
    male: Long, female: Long,
    maleVerified: Long, femaleVerified: Long,
    maleAuto: Long, femaleAuto: Long,
    grandTotal: Long,
    wastageType: String = "NONE",
    wastageQty: Int = 0
) {
    val tokens = LocalHostelTokens.current
    val reducedMotion = rememberReducedMotion()
    val mealPct = if (grandTotal > 0) (total.toFloat() / grandTotal).coerceIn(0f, 1f) else 0f
    val animMealPctState = animateFloatAsState(
        targetValue = mealPct,
        animationSpec = if (reducedMotion) snap() else MotionTokens.fluidTween(900),
        label = "mealPct"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeBentoTile,
        color = tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.52f else 0.72f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ShapeInnerSlot)
                        .background(tokens.tonalWellFill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = tokens.brandPrimary, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    mealName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk,
                    modifier = Modifier.weight(1f)
                )
                Surface(color = tokens.brandPrimary, shape = ShapePill) {
                    Text(
                        total.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = tokens.onBrandPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            }

            if (wastageType == "WASTAGE" || wastageType == "SHORTAGE") {
                val isWastage = wastageType == "WASTAGE"
                Surface(
                    color = if (isWastage) tokens.scoreCoralBg else tokens.warningBg,
                    shape = ShapeInnerSlot
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            if (isWastage) Icons.Filled.DeleteOutline else Icons.Filled.WarningAmber,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (isWastage) tokens.scoreCoralInk else tokens.warningInk
                        )
                        Text(
                            if (isWastage) "Wastage: $wastageQty" else "Shortage: $wastageQty",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isWastage) tokens.scoreCoralInk else tokens.warningInk
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    "${(mealPct * 100).toInt()}% of daily total",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.subtitleInk
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(ShapePill)
                        .background(tokens.tonalWellFill)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .layout { measurable, constraints ->
                                val w = (constraints.maxWidth * animMealPctState.value)
                                    .roundToInt()
                                    .coerceIn(0, constraints.maxWidth)
                                val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                                layout(w, placeable.height) {
                                    placeable.placeRelative(0, 0)
                                }
                            }
                            .clip(ShapePill)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(tokens.brandPrimary.copy(alpha = 0.6f), tokens.brandPrimary)
                                )
                            )
                    )
                }
            }

            HorizontalDivider(color = tokens.dividerHairline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GenderMealChip(
                    label = "Male",
                    icon = Icons.Filled.Male,
                    count = male,
                    verified = maleVerified,
                    auto = maleAuto,
                    color = tokens.brandPrimary,
                    containerColor = tokens.tonalWellFill,
                    modifier = Modifier.weight(1f)
                )
                GenderMealChip(
                    label = "Female",
                    icon = Icons.Filled.Female,
                    count = female,
                    verified = femaleVerified,
                    auto = femaleAuto,
                    color = tokens.brandPrimary,
                    containerColor = tokens.tonalWellFill,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun GenderMealChip(
    label: String,
    icon: ImageVector,
    count: Long,
    verified: Long,
    auto: Long,
    color: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = ShapeInnerSlot
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(icon, null, tint = color, modifier = Modifier.size(15.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = color,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                count.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = tokens.headingInk
            )
            Text(
                "Verified $verified · Auto $auto",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.subtitleInk
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────
// Shared helpers
// ─────────────────────────────────────────────────────────────

@Composable
private fun ErrorState(onRetry: () -> Unit) {
    val tokens = LocalHostelTokens.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(24.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(tokens.scoreCoralBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.CloudOff,
                contentDescription = null,
                tint = tokens.scoreCoralInk,
                modifier = Modifier.size(32.dp)
            )
        }
        Text(
            "Something went wrong",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = tokens.headingInk
        )
        ExpressiveButton(onClick = onRetry, shape = ShapePill) {
            Text("Retry", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun EmptyState(
    message: String,
    onRefresh: (() -> Unit)? = null
) {
    val tokens = LocalHostelTokens.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(28.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(tokens.tonalWellFill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Inbox,
                contentDescription = null,
                tint = tokens.brandPrimary,
                modifier = Modifier.size(30.dp)
            )
        }
        Text(
            message,
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.subtitleInk,
            textAlign = TextAlign.Center
        )
        if (onRefresh != null) {
            OutlinedButton(
                onClick = onRefresh,
                shape = ShapePill,
                border = BorderStroke(1.dp, tokens.cardBorder),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Refresh", style = MaterialTheme.typography.labelLarge, color = tokens.headingInk)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// TOKEN COUNT TAB
// ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TokenCountTabContent(
    stats: TokenStatsResponse?,
    isLoading: Boolean,
    error: String?,
    subscribers: Map<String, List<SQLToken>>,
    subscribersLoading: Set<String>,
    user: com.barath.common.data.User?,
    selectedDate: String?,
    onDateSelected: (String?) -> Unit,
    onOpenBreakdown: (TokenStatsItem) -> Unit,
    onRetry: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate?.let {
                try {
                    LocalDate.parse(it, DateTimeFormatter.ISO_LOCAL_DATE)
                        .atStartOfDay(ZoneOffset.UTC)
                        .toInstant()
                        .toEpochMilli()
                } catch (e: Exception) {
                    null
                }
            } ?: System.currentTimeMillis()
        )

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val formattedDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                            .format(DateTimeFormatter.ISO_LOCAL_DATE)
                        onDateSelected(formattedDate)
                    }
                    showDatePicker = false
                }) {
                    Text("Apply date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            isLoading -> PolygonLoader(color = tokens.brandPrimary)
            error != null -> ErrorState(onRetry)
            stats != null -> TokenCountContent(
                stats = stats,
                user = user,
                selectedDate = selectedDate,
                onDateClick = { showDatePicker = true },
                onClearDate = { onDateSelected(null) },
                onOpenBreakdown = onOpenBreakdown
            )
            else -> EmptyState("No token stats available", onRefresh = onRetry)
        }
    }
}

@Composable
fun TokenCountContent(
    stats: TokenStatsResponse,
    user: com.barath.common.data.User?,
    selectedDate: String?,
    onDateClick: () -> Unit,
    onClearDate: () -> Unit,
    onOpenBreakdown: (TokenStatsItem) -> Unit
) {
    val tokens = LocalHostelTokens.current
    val isStaff = user is Staff
    val displayedStats = remember(stats.stats, isStaff) {
        if (isStaff) {
            stats.stats.filter { !it.tokenName.contains("egg", ignoreCase = true) }
        } else {
            stats.stats
        }
    }
    val grandTotal = remember(displayedStats) { displayedStats.sumOf { it.totalCount } }
    val dayTitle = remember(stats.date, stats.dayName) {
        getDayOfWeekName(if (stats.date.isNotBlank()) stats.date else stats.dayName)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "token_date_header", contentType = "token_date_header") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeBentoTile,
                color = tokens.cardSurface,
                border = BorderStroke(1.dp, tokens.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(tokens.tonalWellFill),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Restaurant,
                                contentDescription = null,
                                tint = tokens.brandPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = dayTitle.ifBlank { "Tokens" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.headingInk
                            )
                            if (stats.date.isNotBlank()) {
                                Text(
                                    text = stats.date,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.subtitleInk
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selectedDate != null) {
                            IconButton(
                                onClick = onClearDate,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("token_clear_date_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear Custom Date",
                                    tint = tokens.scoreCoralInk,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onDateClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("token_pick_date_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DateRange,
                                contentDescription = "Select Date",
                                tint = tokens.brandPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        item(key = "token_hero", contentType = "token_hero") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = tokens.cardSurface,
                shape = ShapeHeroCard,
                border = BorderStroke(1.dp, tokens.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 24.dp, vertical = 22.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val dayName = dayTitle.uppercase()
                    Surface(color = tokens.tonalWellFill, shape = ShapePill) {
                        Text(
                            if (dayName.isNotBlank()) "TOTAL ACTIVE TOKENS FOR $dayName" else "TOTAL ACTIVE TOKENS",
                            style = MaterialTheme.typography.labelMedium,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.Bold,
                            color = tokens.brandPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    Text(
                        grandTotal.toString(),
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Black,
                        color = tokens.headingInk
                    )
                    Text(
                        text = if (dayName.isNotBlank()) "subscribed for $dayName's menu items" else "subscribed for menu items",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                }
            }
        }

        items(displayedStats, key = { it.tokenName }, contentType = { "token_detail" }) { tokenStat ->
            TokenDetailCard(
                stat = tokenStat,
                user = user,
                onOpenBreakdown = onOpenBreakdown
            )
        }

        item(key = "token_nav_spacer", contentType = "spacer") { Spacer(Modifier.navigationBarsPadding()) }
    }
}

@Composable
fun TokenDetailCard(
    stat: TokenStatsItem,
    user: com.barath.common.data.User?,
    onOpenBreakdown: (TokenStatsItem) -> Unit
) {
    val tokens = LocalHostelTokens.current
    var expandedYear by remember { mutableStateOf<Int?>(null) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeBentoTile,
        color = tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.52f else 0.72f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ShapeInnerSlot)
                        .background(tokens.tonalWellFill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.ConfirmationNumber,
                        contentDescription = null,
                        tint = tokens.brandPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    stat.tokenName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk,
                    modifier = Modifier.weight(1f)
                )
                Surface(color = tokens.brandPrimary, shape = ShapePill) {
                    Text(
                        stat.totalCount.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = tokens.onBrandPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            }

            HorizontalDivider(color = tokens.dividerHairline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    color = tokens.tonalWellFill,
                    shape = ShapeInnerSlot
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Male, null, tint = tokens.brandPrimary, modifier = Modifier.size(14.dp))
                            Text(
                                "Male",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.brandPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            stat.maleCount.toString(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = tokens.headingInk
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    color = tokens.tonalWellFill,
                    shape = ShapeInnerSlot
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Female, null, tint = tokens.brandPrimary, modifier = Modifier.size(14.dp))
                            Text(
                                "Female",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.brandPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            stat.femaleCount.toString(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = tokens.headingInk
                        )
                    }
                }
            }

            HorizontalDivider(color = tokens.dividerHairline)

            Text(
                "YEAR BREAKDOWN (TAP TO EXPAND)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp,
                color = tokens.subtitleInk
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                STATUS_YEAR_LIST.forEach { year ->
                    val count = stat.yearBreakdown[year] ?: 0L
                    val yearLabel = when (year) {
                        1 -> "1st"
                        2 -> "2nd"
                        3 -> "3rd"
                        4 -> "4th"
                        else -> "${year}th"
                    }
                    val isExpanded = expandedYear == year
                    Surface(
                        onClick = { expandedYear = if (isExpanded) null else year },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 58.dp)
                            .testTag("token_year_${stat.tokenName}_$year"),
                        shape = ShapeInnerSlot,
                        color = if (isExpanded) tokens.brandContainerActive else tokens.tonalWellFill,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isExpanded) tokens.brandPrimary.copy(alpha = 0.5f) else tokens.cardBorder
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                yearLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isExpanded) tokens.onBrandContainerActive else tokens.subtitleInk
                            )
                            Text(
                                count.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = if (isExpanded) tokens.onBrandContainerActive else tokens.headingInk
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = expandedYear != null,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                val year = expandedYear
                if (year != null) {
                    val deptBreakdown = remember(stat.classBreakdown, year) {
                        stat.classBreakdown.entries
                            .mapNotNull { (classKey, count) ->
                                val parts = classKey.split(" ")
                                val y = parts.getOrNull(0)?.toIntOrNull() ?: 0
                                val dept = parts.getOrNull(1) ?: ""
                                if (y == year && dept.isNotBlank()) dept to count else null
                            }
                            .sortedByDescending { it.second }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeInnerSlot,
                        color = tokens.tonalWellFill,
                        border = BorderStroke(1.dp, tokens.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Department Breakdown",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = tokens.brandPrimary
                            )
                            if (deptBreakdown.isEmpty()) {
                                Text(
                                    "No department data for this year",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.subtitleInk
                                )
                            } else {
                                deptBreakdown.forEach { (dept, count) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            dept,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = tokens.headingInk
                                        )
                                        Surface(
                                            color = tokens.brandContainerActive,
                                            shape = ShapePill
                                        ) {
                                            Text(
                                                count.toString(),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = tokens.onBrandContainerActive,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val canAccessBreakdown = if (user is Student) {
                user.admin_level != AdminLevel.NONE
            } else false

            if (canAccessBreakdown) {
                HorizontalDivider(color = tokens.dividerHairline)

                Surface(
                    onClick = { onOpenBreakdown(stat) },
                    shape = ShapeInnerSlot,
                    color = tokens.brandContainerActive,
                    border = BorderStroke(1.dp, tokens.brandPrimary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("view_class_breakdown_${stat.tokenName}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Filled.Class,
                                contentDescription = null,
                                tint = tokens.onBrandContainerActive,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                "View Class Breakdown",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.onBrandContainerActive
                            )
                        }
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = "View Breakdown",
                            tint = tokens.onBrandContainerActive,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun onTokenBreakdown(
    token: TokenStatsItem,
    user: com.barath.common.data.User?,
    viewModel: ViewStatusViewModel
) {
    if (user is Student && (user.admin_level == AdminLevel.HEAD_DEPT || user.admin_level == AdminLevel.NORMAL)) {
        val count = token.classBreakdown["${user.year} ${user.dept}"]
        if (count != null) {
            viewModel.selectClassForSubscribers(
                ClassSubscribersTarget(
                    tokenName = token.tokenName,
                    classKey = "${user.year} ${user.dept}",
                    year = user.year,
                    dept = user.dept,
                    count = count
                )
            )
            return
        }
    }
    viewModel.selectTokenForBreakdown(token)
}

fun canUserAccessClass(user: com.barath.common.data.User?, year: Int, dept: String): Boolean {
    if (user == null) return false
    if (user is Staff) return false
    if (user is Student) {
        return when (user.admin_level) {
            AdminLevel.DEV_ADMIN, AdminLevel.HEAD -> true
            AdminLevel.HEAD_DEPT, AdminLevel.NORMAL -> user.year == year && user.dept.equals(dept, ignoreCase = true)
            else -> false
        }
    }
    return false
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassBreakdownFullScreen(
    tokenStat: TokenStatsItem,
    user: com.barath.common.data.User?,
    onBack: () -> Unit,
    onSelectClass: (ClassSubscribersTarget) -> Unit
) {
    val tokens = LocalHostelTokens.current
    BackHandler(onBack = onBack)

    val accessibleEntries = remember(tokenStat, user) {
        tokenStat.classBreakdown.entries
            .mapNotNull { (classKey, count) ->
                val parts = classKey.split(" ")
                val year = parts.getOrNull(0)?.toIntOrNull() ?: 0
                val dept = parts.getOrNull(1) ?: ""
                if (year > 0 && canUserAccessClass(user, year, dept)) {
                    Triple(classKey, year, dept) to count
                } else null
            }
            .sortedBy { (triple, _) -> triple.first }
    }

    val totalAccessibleCount = remember(accessibleEntries) { accessibleEntries.sumOf { it.second } }

    HostelSubScreenScaffold(
        title = "${tokenStat.tokenName} Breakdown",
        onNavBack = onBack
    ) { padding ->
            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "breakdown_hero", contentType = "breakdown_hero") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = tokens.cardSurface,
                            shape = ShapeHeroCard,
                            border = BorderStroke(1.dp, tokens.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(22.dp)
                                    .fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(color = tokens.tonalWellFill, shape = ShapePill) {
                                    Text(
                                        "ACCESSIBLE SUBSCRIBERS",
                                        style = MaterialTheme.typography.labelMedium,
                                        letterSpacing = 0.8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.brandPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                                Text(
                                    totalAccessibleCount.toString(),
                                    style = MaterialTheme.typography.displayMedium,
                                    fontWeight = FontWeight.Black,
                                    color = tokens.headingInk
                                )
                                Text(
                                    "across ${accessibleEntries.size} accessible class(es)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.subtitleInk
                                )
                            }
                        }
                    }

                    if (accessibleEntries.isEmpty()) {
                        item(key = "breakdown_empty", contentType = "empty_state") {
                            EmptyState("No class breakdown available for your permission scope")
                        }
                    } else {
                        items(
                            items = accessibleEntries,
                            key = { it.first.first },
                            contentType = { "class_breakdown_card" }
                        ) { (triple, count) ->
                            val (classKey, year, dept) = triple
                            val label = classLabel(year, dept)

                            ExpressiveCard(
                                onClick = {
                                    onSelectClass(
                                        ClassSubscribersTarget(
                                            tokenName = tokenStat.tokenName,
                                            classKey = classKey,
                                            year = year,
                                            dept = dept,
                                            count = count
                                        )
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("class_breakdown_${year}_$dept"),
                                containerColor = tokens.cardSurface
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(ShapeInnerSlot)
                                                .background(tokens.tonalWellFill),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Filled.School,
                                                contentDescription = null,
                                                tint = tokens.brandPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = tokens.headingInk
                                            )
                                            Text(
                                                text = "$dept Department · Year $year",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.subtitleInk
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            color = tokens.brandPrimary,
                                            shape = ShapePill
                                        ) {
                                            Text(
                                                text = count.toString(),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = tokens.onBrandPrimary,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Filled.ChevronRight,
                                            contentDescription = "Open Subscribers",
                                            tint = tokens.subtitleInk
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "breakdown_nav_spacer", contentType = "spacer") { Spacer(Modifier.navigationBarsPadding()) }
                }
            }
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassSubscribersFullScreen(
    target: ClassSubscribersTarget,
    subscribers: Map<String, List<SQLToken>>,
    isLoading: Boolean,
    selectedDate: String? = null,
    userGender: String = "",
    onBack: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    BackHandler(onBack = onBack)

    val cacheKey = "${target.tokenName}_${target.year}_${target.dept}_${userGender}_${selectedDate ?: ""}"
    val items = subscribers[cacheKey] ?: emptyList()
    val classTitle = classLabel(target.year, target.dept)

    val duplicateNames = remember(items) {
        items.groupBy { it.name.trim().lowercase() }
            .filterValues { it.size > 1 }
            .keys
    }

    HostelSubScreenScaffold(
        title = "$classTitle · ${target.tokenName}",
        onNavBack = onBack
    ) { padding ->
            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize()
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        color = tokens.cardSurface,
                        shape = ShapeBentoTile,
                        border = BorderStroke(1.dp, tokens.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(tokens.tonalWellFill),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.People,
                                    contentDescription = null,
                                    tint = tokens.brandPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Subscribers",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.headingInk,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = tokens.brandContainerActive,
                                shape = ShapePill
                            ) {
                                Text(
                                    text = "${items.size} Total",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.onBrandContainerActive,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isLoading -> PolygonLoader(color = tokens.brandPrimary)
                            items.isEmpty() -> EmptyState("No subscribers found for this class")
                            else -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 8.dp,
                                        bottom = 28.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    itemsIndexed(
                                        items,
                                        key = { idx, item -> "${item.name}-${item.registerNumber ?: idx}-$idx" },
                                        contentType = { _, _ -> "subscriber_row" }
                                    ) { idx, item ->
                                        val isDuplicate = duplicateNames.contains(item.name.trim().lowercase())
                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            color = tokens.cardSurface,
                                            shape = ShapeBentoTile,
                                            border = BorderStroke(1.dp, tokens.cardBorder)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(tokens.tonalWellFill),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "${idx + 1}",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = tokens.brandPrimary
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = item.name,
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = tokens.headingInk
                                                    )
                                                    if (isDuplicate && !item.registerNumber.isNullOrBlank()) {
                                                        Text(
                                                            text = item.registerNumber!!,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = tokens.subtitleInk
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    item(key = "subscribers_nav_spacer", contentType = "spacer") { Spacer(Modifier.navigationBarsPadding()) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

private fun classLabel(year: Int, dept: String): String {
    return when (year) {
        1 -> "1st Yr $dept"
        2 -> "2nd Yr $dept"
        3 -> "3rd Yr $dept"
        4 -> "4th Yr $dept"
        else -> "Yr $year $dept"
    }
}

private fun getDayOfWeekName(input: String): String {
    if (input.isBlank()) return ""
    val cleaned = input.replace("'s Plan", "", ignoreCase = true)
        .replace("'s Snapshot", "", ignoreCase = true)
        .replace("'s", "", ignoreCase = true)
        .trim()
    return try {
        LocalDate.parse(cleaned, DateTimeFormatter.ISO_LOCAL_DATE)
            .format(STATUS_DAY_OF_WEEK_FORMATTER)
    } catch (e: Exception) {
        cleaned
    }
}

private fun offsetDateString(dateStr: String, days: Int): String {
    val baseDate = try {
        LocalDate.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE)
    } catch (e: Exception) {
        LocalDate.now()
    }
    return baseDate.plusDays(days.toLong()).format(DateTimeFormatter.ISO_LOCAL_DATE)
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "View Status Light", showBackground = true, widthDp = 390, heightDp = 844)
@Preview(
    name = "View Status Dark",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ViewStatusPreview() {
    GCESHostelTheme(isFemale = false) {
        val tokens = LocalHostelTokens.current
        HostelSubScreenScaffold(
            title = "View Status",
            onNavBack = {}
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AttendanceHeroCard(
                    present = 342,
                    total = 420,
                    label = "Present Today",
                    date = "Nov 27, 2026",
                    dayOfWeek = "Friday"
                )
                YearAttendanceCard(
                    year = 3,
                    yearTotal = 98,
                    departments = listOf(
                        "CSE" to DeptAttendanceStats(present = 38, capacity = 42),
                        "ECE" to DeptAttendanceStats(present = 32, capacity = 40),
                        "MECH" to DeptAttendanceStats(present = 28, capacity = 36)
                    ),
                    totalStudents = 342
                )
            }
        }
    }
}
