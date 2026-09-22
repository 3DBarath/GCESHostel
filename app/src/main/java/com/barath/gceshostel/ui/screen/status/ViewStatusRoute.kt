package com.barath.gceshostel.ui.screen.status

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.Student
import com.barath.common.data.Staff
import com.barath.common.data.AdminLevel
import com.barath.common.dto.DailyMessStatsDto
import com.barath.common.dto.SQLAttendance
import com.barath.common.dto.TokenStatsResponse
import com.barath.common.dto.TokenStatsItem
import com.barath.common.dto.SQLToken
import com.barath.gceshostel.ui.components.ExpressiveCard
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date
import java.util.TimeZone
import com.barath.gceshostel.ui.theme.AppShapes
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewStatusRoute(
    onShowToast: (String) -> Unit,
    windowSizeClass: WindowSizeClass? = null,
    viewModel: ViewStatusViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val user by viewModel.user.collectAsStateWithLifecycle()
    val isCompactHeight = windowSizeClass?.heightSizeClass == WindowHeightSizeClass.Compact

    val tabs = remember(user) {
        val list = mutableListOf("Attendance", "Food Count")
        if (user?.permission?.tokenCap?.canView == true) {
            list.add("Token Count")
        }
        list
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
        Scaffold(
            topBar = NavBackTopBar("View Status", LocalOnBack.current) {
                IconButton(onClick = { viewModel.refreshCurrentTab(onShowToast) }) {
                    Icon(Icons.Filled.Refresh, "Refresh")
                }
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxWidth()
            ) {
                // Custom pill tab row
                StatusTabRow(
                    tabs = tabs,
                    selectedTab = safeTab,
                    onTabChanged = { viewModel.onTabChanged(it) }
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

@Composable
private fun StatusTabRow(tabs: List<String>, selectedTab: Int, onTabChanged: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        tabs.forEachIndexed { index, title ->
            val isSelected = selectedTab == index
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else Color.Transparent
                    )
                    .clickable { onTabChanged(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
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
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            isLoading -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            error != null -> ErrorState(onRetry)

            else -> {
                var selectedGender by remember { mutableStateOf("All") }
                val options = remember { listOf("All", "Male", "Female") }

                val filteredData = remember(attendanceData, selectedGender) {
                    val validData = attendanceData.filter { it.year != 0 }
                    if (selectedGender == "All") validData
                    else validData.filter { it.gender.equals(selectedGender, ignoreCase = true) }
                }

                // Use derivedStateOf for lazy computation — only computes when read during composition
                val stats by remember(filteredData) {
                    derivedStateOf {
                        val presentTotal = filteredData.sumOf { it.presentCount }
                        val capacityTotal = filteredData.sumOf { it.totalDeptWise }
                        val byYearPresent = filteredData.groupBy { it.year }
                            .mapValues { entry -> entry.value.sumOf { it.presentCount } }
                        val byYearAndDept = filteredData.groupBy { it.year }
                            .mapValues { yearEntry ->
                                yearEntry.value.groupBy { it.dept }
                                    .mapValues { deptEntry ->
                                        DeptAttendanceStats(
                                            present = deptEntry.value.sumOf { it.presentCount },
                                            capacity = deptEntry.value.sumOf { it.totalDeptWise }
                                        )
                                    }
                            }
                        object {
                            val present = presentTotal
                            val capacity = capacityTotal
                            val byYear = byYearPresent
                            val byYearAndDept = byYearAndDept
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Gender filter chips
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 4.dp)
                        ) {
                            items(options, key = { it }) { option ->
                                FilterChip(
                                    selected = selectedGender == option,
                                    onClick = { selectedGender = option },
                                    label = { Text(option) },
                                    leadingIcon = if (selectedGender == option) {
                                        { Icon(Icons.Default.Check, null, modifier = Modifier.size(14.dp)) }
                                    } else null
                                )
                            }
                        }
                    }

                    // Hero stats with radial arc
                    item {
                        AttendanceHeroCard(
                            present = stats.present,
                            total = stats.capacity,
                            label = if (selectedGender == "All") "Total Attendance" else "$selectedGender Attendance",
                            date = date,
                            dayOfWeek = dayOfWeek,
                            compact = isCompactHeight
                        )
                    }

                    // Year breakdown cards
                    stats.byYearAndDept.entries.sortedBy { it.key }.forEach { (year, depts) ->
                        item {
                            YearAttendanceCard(
                                year = year,
                                yearTotal = stats.byYear[year] ?: 0,
                                departments = depts,
                                totalStudents = stats.present
                            )
                        }
                    }

                    item { Spacer(Modifier.height(16.dp)) }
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
    val percentage = if (total > 0) present.toFloat() / total else 0f
    val animatedPct by animateFloatAsState(
        targetValue = percentage,
        animationSpec = tween(1000, easing = FastOutSlowInEasing),
        label = "pct"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    val healthColor = when {
        percentage >= 0.75f -> MaterialTheme.colorScheme.secondary
        percentage >= 0.5f -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = AppShapes.extraLarge
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    label.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                    letterSpacing = 1.sp
                )
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        present.toString(),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "/ $total",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                if (date.isNotBlank() && dayOfWeek.isNotBlank()) {
                    Text(
                        text = "$dayOfWeek, $date",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                Surface(
                    color = healthColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = when {
                            percentage >= 0.75f -> "✓ High Occupancy"
                            percentage >= 0.5f -> "~ Moderate"
                            else -> "⚠ Low Occupancy"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = healthColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Radial arc progress
            Box(
                modifier = Modifier
                    .size(if (compact) 70.dp else 90.dp)
                    .drawBehind {
                        val strokeWidth = 10.dp.toPx()
                        val sweepAngle = animatedPct * 270f
                        drawArc(
                            color = trackColor,
                            startAngle = 135f,
                            sweepAngle = 270f,
                            useCenter = false,
                            style = Stroke(strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = primaryColor,
                            startAngle = 135f,
                            sweepAngle = sweepAngle,
                            useCenter = false,
                            style = Stroke(strokeWidth, cap = StrokeCap.Round)
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "${(percentage * 100).toInt()}%",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

data class DeptAttendanceStats(val present: Int, val capacity: Int)

@Composable
fun YearAttendanceCard(year: Int, yearTotal: Int, departments: Map<String, DeptAttendanceStats>, totalStudents: Int) {
    val yearLabel = when (year) { 1 -> "1st Year"; 2 -> "2nd Year"; 3 -> "3rd Year"; 4 -> "4th Year"; else -> "Year $year" }
    val yearIcon: ImageVector = when (year) {
        1 -> Icons.Filled.LooksOne; 2 -> Icons.Filled.LooksTwo; 3 -> Icons.Filled.Looks3; 4 -> Icons.Filled.Looks4
        else -> Icons.Filled.School
    }
    val yearPct = if (totalStudents > 0) yearTotal.toFloat() / totalStudents else 0f

    ExpressiveCard(
        onClick = {},
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        yearIcon, null,
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(yearLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${(yearPct * 100).toInt()}% of total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    yearTotal.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            departments.entries.sortedByDescending { it.value.present }.forEach { (dept, deptStats) ->
                DepartmentRow(dept, deptStats.present, deptStats.capacity)
            }
        }
    }
}

@Composable
fun DepartmentRow(department: String, count: Int, capacity: Int) {
    val percentage = if (capacity > 0) count.toFloat() / capacity else 0f
    val animPct by animateFloatAsState(
        targetValue = percentage,
        animationSpec = tween(800, easing = FastOutSlowInEasing),
        label = "deptPct"
    )
    val primary = MaterialTheme.colorScheme.primary

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text(department, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${(percentage * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        count.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animPct)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(primary.copy(alpha = 0.6f), primary)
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
    wastage: com.barath.common.dto.MessWastageDto? = null,
    wastageLoading: Boolean = false,
    wastageSaving: Boolean = false,
    onLoadWastage: (String) -> Unit = {},
    onSaveWastage: (com.barath.common.dto.MessWastageRequest, () -> Unit) -> Unit = { _, _ -> }
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showWastageDialog by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val utcFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate?.let {
                try {
                    utcFormat.parse(it)?.time
                } catch (e: Exception) {
                    null
                }
            } ?: (System.currentTimeMillis() + 86400000)
        )

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val formattedDate = utcFormat.format(Date(millis))
                        onDateSelected(formattedDate)
                    }
                    showDatePicker = false
                }) {
                    Text("OK")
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
        else -> SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() + 86400000))
    }

    val maxAllowedDateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() + (2 * 86400000L)))
    val isNextEnabled = currentTargetDateStr < maxAllowedDateStr && error == null

    Column(modifier = Modifier.fillMaxSize()) {
        // Always render Date Navigation Controls at the top
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.Restaurant, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = getDayOfWeekName(currentTargetDateStr),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Previous day button
                IconButton(
                    onClick = {
                        val nextDate = offsetDateString(currentTargetDateStr, -1)
                        onDateSelected(nextDate)
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChevronLeft,
                        contentDescription = "Previous Day",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Next day button - disabled if beyond maximum available date or if error
                IconButton(
                    onClick = {
                        val nextDate = offsetDateString(currentTargetDateStr, 1)
                        onDateSelected(nextDate)
                    },
                    enabled = isNextEnabled,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = "Next Day",
                        tint = if (isNextEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Calendar date picker button
                IconButton(onClick = { showDatePicker = true }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Filled.DateRange,
                        contentDescription = "Select Date",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Clear custom date button
                if (selectedDate != null) {
                    IconButton(onClick = { onDateSelected(null) }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear Custom Date",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when {
                isLoading -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                error != null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(Icons.Filled.CloudOff, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
                        Text(
                            text = "No food count data available for $currentTargetDateStr",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(onClick = onRetry) { Text("Retry") }
                    }
                }
                stats != null -> FoodCountContent(stats = stats, canEdit = canEdit, onOpenWastage = { showWastageDialog = true })
                else -> EmptyState("No food count data available for $currentTargetDateStr")
            }
        }
    }

    if (showWastageDialog) {
        // Wastage/shortage is recorded for the current day, so the dialog always
        // opens on today regardless of which date the Food Count tab is viewing.
        val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis())) }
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

@Composable
fun FoodCountContent(
    stats: DailyMessStatsDto,
    canEdit: Boolean = false,
    onOpenWastage: () -> Unit = {}
) {
    data class MealData(
        val name: String,
        val icon: ImageVector,
        val total: Long,
        val male: Long, val female: Long,
        val maleVerified: Long, val femaleVerified: Long,
        val maleAuto: Long, val femaleAuto: Long,
        val wastageType: String = "NONE",
        val wastageQty: Int = 0
    )
    val meals = listOf(
        MealData("Breakfast", Icons.Filled.FreeBreakfast, stats.total_bf, stats.male_bf, stats.female_bf, stats.male_bf_verified, stats.female_bf_verified, stats.male_bf_auto, stats.female_bf_auto, stats.bf_wastage_type, stats.bf_wastage_qty),
        MealData("Lunch", Icons.Filled.LunchDining, stats.total_ln, stats.male_ln, stats.female_ln, stats.male_ln_verified, stats.female_ln_verified, stats.male_ln_auto, stats.female_ln_auto, stats.ln_wastage_type, stats.ln_wastage_qty),
        MealData("Dinner", Icons.Filled.DinnerDining, stats.total_dn, stats.male_dn, stats.female_dn, stats.male_dn_verified, stats.female_dn_verified, stats.male_dn_auto, stats.female_dn_auto, stats.dn_wastage_type, stats.dn_wastage_qty),
    )
    val grandTotal = stats.total_bf + stats.total_ln + stats.total_dn

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        if (canEdit) {
            item {
                FilledTonalButton(
                    onClick = onOpenWastage,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    Icon(Icons.Filled.EditNote, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Enter Food Wastage / Shortage", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Grand total hero
        item {
            FoodHeroCard(
                grandTotal = grandTotal,
                planLabel = stats.plan_label,
                planDate = stats.plan_date,
                meals = meals
            )
        }

        // Unverified alert
        if (stats.total_unverified > 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    shape = AppShapes.large
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(18.dp))
                        Text(
                            "${stats.total_unverified} students pending verification",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        }

        // Individual meal cards
        items(meals, key = { it.name }) { meal ->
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

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WastageDialog(
    initialDate: String,
    wastage: com.barath.common.dto.MessWastageDto?,
    isLoading: Boolean,
    isSaving: Boolean,
    onDateChanged: (String) -> Unit,
    onSave: (com.barath.common.dto.MessWastageRequest, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var dialogDate by remember { mutableStateOf(initialDate) }
    var showDatePicker by remember { mutableStateOf(false) }
    var bfType by remember { mutableStateOf("NONE") }
    var bfQty by remember { mutableStateOf("") }
    var lnType by remember { mutableStateOf("NONE") }
    var lnQty by remember { mutableStateOf("") }
    var dnType by remember { mutableStateOf("NONE") }
    var dnQty by remember { mutableStateOf("") }

    LaunchedEffect(dialogDate) { onDateChanged(dialogDate) }
    val utcFormat = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }
    // ponytail: wastage is record-only for today/past; yyyy-MM-dd compares lexicographically
    val todayStr = remember { utcFormat.format(Date(System.currentTimeMillis())) }
    val isFutureDate = dialogDate > todayStr
    LaunchedEffect(wastage) {
        if (wastage != null && wastage.date == dialogDate) {
            bfType = wastage.breakfast.type; bfQty = wastage.breakfast.qty.takeIf { it > 0 }?.toString() ?: ""
            lnType = wastage.lunch.type; lnQty = wastage.lunch.qty.takeIf { it > 0 }?.toString() ?: ""
            dnType = wastage.dinner.type; dnQty = wastage.dinner.qty.takeIf { it > 0 }?.toString() ?: ""
        }
    }

    if (showDatePicker) {
        val todayUtcMidnight = remember { utcFormat.parse(todayStr)?.time ?: System.currentTimeMillis() }
        val datePickerState = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = try {
                utcFormat.parse(dialogDate)?.time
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
                        dialogDate = utcFormat.format(Date(millis))
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { if (!isSaving) onDismiss() }) {
                        Icon(Icons.Filled.Close, "Close")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Wastage / Shortage",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "$dialogDate • ${getDayOfWeekName(dialogDate)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(
                            Icons.Filled.DateRange,
                            "Choose day",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                HorizontalDivider()

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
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

                    Button(
                        onClick = {
                            onSave(
                                com.barath.common.dto.MessWastageRequest(
                                    date = dialogDate,
                                    breakfast = com.barath.common.dto.MealWastageEntry(bfType, bfQty.toIntOrNull() ?: 0),
                                    lunch = com.barath.common.dto.MealWastageEntry(lnType, lnQty.toIntOrNull() ?: 0),
                                    dinner = com.barath.common.dto.MealWastageEntry(dnType, dnQty.toIntOrNull() ?: 0)
                                ),
                                onDismiss
                            )
                        },
                        enabled = !isSaving && !isFutureDate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .height(52.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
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
    ExpressiveCard(
        onClick = {},
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("NONE", "WASTAGE", "SHORTAGE").forEach { option ->
                    FilterChip(
                        selected = type == option,
                        onClick = { onTypeChange(option) },
                        enabled = enabled,
                        label = {
                            Text(
                                option.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelMedium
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = AppShapes.extraLarge
    ) {
        Column(
            modifier = Modifier.padding(24.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val dayName = getDayOfWeekName(planDate.ifBlank { planLabel }).uppercase()
            val labelText = if (dayName.isNotBlank()) "TOTAL MEALS FOR $dayName" else "TOTAL MEALS TODAY"
            Text(
                labelText,
                style = MaterialTheme.typography.labelMedium,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
            )
            Text(
                grandTotal.toString(),
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                "across breakfast, lunch & dinner",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
            )
        }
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
    val mealPct = if (grandTotal > 0) total.toFloat() / grandTotal else 0f
    val animMealPct by animateFloatAsState(
        targetValue = mealPct,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "mealPct"
    )
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    ExpressiveCard(
        onClick = {},
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(mealName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        total.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            }

            if (wastageType == "WASTAGE" || wastageType == "SHORTAGE") {
                val isWastage = wastageType == "WASTAGE"
                Surface(
                    color = if (isWastage) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            if (isWastage) Icons.Filled.DeleteOutline else Icons.Filled.WarningAmber,
                            null,
                            modifier = Modifier.size(16.dp),
                            tint = if (isWastage) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            if (isWastage) "Wastage: $wastageQty" else "Shortage: $wastageQty",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isWastage) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            // Share bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "${(mealPct * 100).toInt()}% of daily total",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animMealPct)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(Brush.horizontalGradient(listOf(primary.copy(alpha = 0.5f), primary)))
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            // Male / Female breakdown
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GenderMealChip(
                    label = "Male",
                    icon = Icons.Filled.Male,
                    count = male,
                    verified = maleVerified,
                    auto = maleAuto,
                    color = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.weight(1f)
                )
                GenderMealChip(
                    label = "Female",
                    icon = Icons.Filled.Female,
                    count = female,
                    verified = femaleVerified,
                    auto = femaleAuto,
                    color = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
            }
            Text(count.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = color)
            Text(
                "✓ $verified  Auto $auto",
                style = MaterialTheme.typography.labelSmall,
                color = color.copy(alpha = 0.7f)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────
// Shared helpers
// ─────────────────────────────────────────────────────────────

@Composable
private fun ErrorState(onRetry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Filled.CloudOff, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
        Text("Something went wrong", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        FilledTonalButton(onClick = onRetry) { Text("Retry") }
    }
}

@Composable
private fun EmptyState(message: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Filled.Inbox, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val utcFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate?.let {
                try {
                    utcFormat.parse(it)?.time
                } catch (e: Exception) {
                    null
                }
            } ?: System.currentTimeMillis() // Default to today
        )

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val formattedDate = utcFormat.format(Date(millis))
                        onDateSelected(formattedDate)
                    }
                    showDatePicker = false
                }) {
                    Text("OK")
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
            isLoading -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            error != null -> ErrorState(onRetry)
            stats != null -> TokenCountContent(
                stats = stats,
                user = user,
                selectedDate = selectedDate,
                onDateClick = { showDatePicker = true },
                onClearDate = { onDateSelected(null) },
                onOpenBreakdown = onOpenBreakdown
            )
            else -> EmptyState("No token stats available")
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
    val isStaff = user is Staff
    val displayedStats = if (isStaff) {
        stats.stats.filter { !it.tokenName.contains("egg", ignoreCase = true) }
    } else {
        stats.stats
    }
    val grandTotal = displayedStats.sumOf { it.totalCount }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Plan label + date + calendar selection button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Filled.Restaurant,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = getDayOfWeekName(if (stats.date.isNotBlank()) stats.date else stats.dayName),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (selectedDate != null) {
                        IconButton(onClick = onClearDate, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear Custom Date",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDateClick, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = "Select Date",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Hero summary
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = AppShapes.extraLarge
            ) {
                Column(
                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val dayName = getDayOfWeekName(if (stats.date.isNotBlank()) stats.date else stats.dayName).uppercase()
                    Text(
                        if (dayName.isNotBlank()) "TOTAL ACTIVE TOKENS FOR $dayName" else "TOTAL ACTIVE TOKENS",
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                    Text(
                        grandTotal.toString(),
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (dayName.isNotBlank()) "subscribed for $dayName's menu items" else "subscribed for menu items",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
                    )
                }
            }
        }

        // Token list cards
        items(displayedStats, key = { it.tokenName }) { tokenStat ->
            TokenDetailCard(
                stat = tokenStat,
                user = user,
                onOpenBreakdown = onOpenBreakdown
            )
        }
    }
}

@Composable
fun TokenDetailCard(
    stat: TokenStatsItem,
    user: com.barath.common.data.User?,
    onOpenBreakdown: (TokenStatsItem) -> Unit
) {
    var expandedYear by remember { mutableStateOf<Int?>(null) }

    ExpressiveCard(
        onClick = {},
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.ConfirmationNumber, null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    stat.tokenName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        stat.totalCount.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            // Male / Female breakdown
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.Male, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            Text("Male", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Text(stat.maleCount.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.Female, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            Text("Female", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Text(stat.femaleCount.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            // Year Breakdown
            Text(
                "YEAR BREAKDOWN",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1, 2, 3, 4).forEach { year ->
                    val count = stat.yearBreakdown[year] ?: 0L
                    val yearLabel = when (year) { 1 -> "1st"; 2 -> "2nd"; 3 -> "3rd"; 4 -> "4th"; else -> "${year}th" }
                    val isExpanded = expandedYear == year
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { expandedYear = if (isExpanded) null else year },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isExpanded)
                                MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                yearLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isExpanded) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                count.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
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
                    val deptBreakdown = stat.classBreakdown.entries
                        .mapNotNull { (classKey, count) ->
                            val parts = classKey.split(" ")
                            val y = parts.getOrNull(0)?.toIntOrNull() ?: 0
                            val dept = parts.getOrNull(1) ?: ""
                            if (y == year && dept.isNotBlank()) dept to count else null
                        }
                        .sortedByDescending { it.second }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Department Breakdown",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (deptBreakdown.isEmpty()) {
                            Text(
                                "No department data for this year",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                        fontWeight = FontWeight.Medium
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            count.toString(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // View Class Breakdown Button (visible for HEAD, DEV_ADMIN, HEAD_DEPT, NORMAL)
            val canAccessBreakdown = if (user is Student) {
                user.admin_level != AdminLevel.NONE
            } else false

            if (canAccessBreakdown) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                Surface(
                    onClick = { onOpenBreakdown(stat) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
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
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                "View Class Breakdown",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = "View Breakdown",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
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
    // HEAD_DEPT / NORMAL see only their own class — open their subscriber list directly.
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
    // HEAD / DEV_ADMIN (and any user without a scoped class) get the full class breakdown screen.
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

    val totalAccessibleCount = accessibleEntries.sumOf { it.second }

    Scaffold(
        topBar = NavBackTopBar(
            title = "${tokenStat.tokenName} - Class Breakdown",
            onNavBack = onBack
        ),
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero summary
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = AppShapes.extraLarge
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "ACCESSIBLE SUBSCRIBERS",
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        Text(
                            totalAccessibleCount.toString(),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "across ${accessibleEntries.size} accessible class(es)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
                        )
                    }
                }
            }

            if (accessibleEntries.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No class breakdown available for your permission scope",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(accessibleEntries, key = { it.first.first }) { (triple, count) ->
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
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.School,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "$dept Department • Year $year",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = count.toString(),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = "Open Subscribers",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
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
    BackHandler(onBack = onBack)

    val cacheKey = "${target.tokenName}_${target.year}_${target.dept}_${userGender}_${selectedDate ?: ""}"
    val items = subscribers[cacheKey] ?: emptyList()
    val classTitle = classLabel(target.year, target.dept)

    val duplicateNames = remember(items) {
        items.groupBy { it.name.trim().lowercase() }
            .filterValues { it.size > 1 }
            .keys
    }

    Scaffold(
        topBar = NavBackTopBar(
            title = "$classTitle - ${target.tokenName}",
            onNavBack = onBack
        ),
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            // Subscriber count header
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = AppShapes.large
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Filled.People,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Subscribers",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "${items.size} Subscribers",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isLoading -> {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                    items.isEmpty() -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Inbox,
                                null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                "No subscribers found for this class",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(items, key = { idx, item -> "${item.name}-${item.registerNumber ?: idx}-$idx" }) { idx, item ->
                                val isDuplicate = duplicateNames.contains(item.name.trim().lowercase())
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${idx + 1}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium
                                            )
                                            if (isDuplicate && !item.registerNumber.isNullOrBlank()) {
                                                Text(
                                                    text = item.registerNumber!!,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    }
                                }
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
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val date = sdf.parse(cleaned)
        if (date != null) {
            SimpleDateFormat("EEEE", Locale.US).format(date)
        } else cleaned
    } catch (e: Exception) {
        cleaned
    }
}

private fun offsetDateString(dateStr: String, days: Int): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val time = try {
        sdf.parse(dateStr)?.time ?: System.currentTimeMillis()
    } catch (e: Exception) {
        System.currentTimeMillis()
    }
    return sdf.format(Date(time + (days * 86400000L)))
}
