package com.barath.gceshostel.ui.screen.status

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.DailyMessStatsDto
import com.barath.common.dto.SQLAttendance
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar
import com.barath.gceshostel.ui.theme.AppShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewStatusRoute(
    onShowToast: (String) -> Unit,
    viewModel: ViewStatusViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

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
            SecondaryTabRow(selectedTabIndex = uiState.selectedTab) {
                Tab(
                    selected = uiState.selectedTab == 0,
                    onClick = { viewModel.onTabChanged(0) },
                    text = { Text("Food Count") }
                )
                Tab(
                    selected = uiState.selectedTab == 1,
                    onClick = { viewModel.onTabChanged(1) },
                    text = { Text("Attendance") }
                )
            }

            when (uiState.selectedTab) {

                0 -> FoodCountTabContent(
                    stats = uiState.countStats,
                    isLoading = uiState.countLoading,
                    error = uiState.countError,
                    onRetry = { viewModel.loadCountStats() }
                )

                1 -> AttendanceTabContent(
                    attendanceData = uiState.attendanceData,
                    isLoading = uiState.attendanceLoading,
                    error = uiState.attendanceError,
                    onRetry = { viewModel.loadAttendanceData(onShowToast) }
                )

            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceTabContent(
    attendanceData: List<SQLAttendance>,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            isLoading -> CircularProgressIndicator()
            error != null -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Error loading data", color = MaterialTheme.colorScheme.error)
                    Button(onClick = onRetry) { Text("Retry") }
                }
            }

            else -> {
                var selectedGender by remember { mutableStateOf("All") }
                val options = listOf("All", "Male", "Female")

                // Filter logic
                val filteredData = remember(attendanceData, selectedGender) {
                    if (selectedGender == "All") attendanceData
                    else attendanceData.filter { it.gender.equals(selectedGender, ignoreCase = true) }
                }

                // Stats calculation
                val stats = remember(filteredData, attendanceData) {
                    val total = filteredData.sumOf { it.totalDeptWise }
                    val grandTotal = attendanceData.sumOf { it.totalDeptWise }

                    // Prevent DivisionByZero
                    val percentage = if (grandTotal > 0) (total.toFloat() / grandTotal * 100) else 0f

                    val byYear = filteredData.groupBy { it.year }
                        .mapValues { entry -> entry.value.sumOf { it.totalDeptWise } }
                    val byYearAndDept = filteredData.groupBy { it.year }
                        .mapValues { entry -> entry.value.associate { it.dept to it.totalDeptWise } }
                    Triple(total, percentage, byYearAndDept to byYear)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            options.forEachIndexed { index, option ->
                                SegmentedButton(
                                    selected = selectedGender == option,
                                    onClick = { selectedGender = option },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size)
                                ) {
                                    Text(option)
                                }
                            }
                        }
                    }

                    item {
                        // UPDATED: grandTotal now uses stats.first (filtered total)
                        // to match the selected tab/segment.
                        HeroStatsCard(
                            total = stats.first,
                            grandTotal = stats.first,
                            percentage = stats.second,
                            selectedGender = selectedGender
                        )
                    }

                    stats.third.first.entries.sortedBy { it.key }.forEach { (year, depts) ->
                        item {
                            YearAttendanceCard(
                                year = year,
                                yearTotal = stats.third.second[year] ?: 0,
                                departments = depts,
                                totalStudents = stats.first // Pass filtered total for relative percentages
                            )
                        }
                    }

                    item { Spacer(Modifier.height(32.dp)) }
                }
            }
        }
    }
}

// --- Food Count Tab ---
@Composable
fun FoodCountTabContent(
    stats: DailyMessStatsDto?,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            isLoading -> CircularProgressIndicator()
            error != null -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error ?: "Unknown error", color = MaterialTheme.colorScheme.error)
                    Button(onClick = onRetry) { Text("Retry") }
                }
            }

            stats != null -> StatsContent(stats)
            else -> Text("No data available")
        }
    }
}

@Composable
fun StatsContent(stats: DailyMessStatsDto) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        if (stats.total_unverified > 0) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                shape = AppShapes.large
            ) {
                Row(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    Text(
                        "${stats.total_unverified} students pending verification.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        // Helper to simplify call sites
        val meals = listOf(
            Triple("Breakfast", Icons.Filled.FreeBreakfast, stats.total_bf) to Triple(
                stats.male_bf to stats.female_bf,
                stats.male_bf_verified to stats.female_bf_verified,
                stats.male_bf_auto to stats.female_bf_auto
            ),
            Triple("Lunch", Icons.Filled.LunchDining, stats.total_ln) to Triple(
                stats.male_ln to stats.female_ln,
                stats.male_ln_verified to stats.female_ln_verified,
                stats.male_ln_auto to stats.female_ln_auto
            ),
            Triple("Dinner", Icons.Filled.DinnerDining, stats.total_dn) to Triple(
                stats.male_dn to stats.female_dn,
                stats.male_dn_verified to stats.female_dn_verified,
                stats.male_dn_auto to stats.female_dn_auto
            )
        )

        meals.forEach { (meta, data) ->
            MealStatsCard(
                mealName = meta.first,
                icon = meta.second,
                total = meta.third,
                male = data.first.first,
                female = data.first.second,
                maleVerified = data.second.first,
                femaleVerified = data.second.second,
                maleAuto = data.third.first,
                femaleAuto = data.third.second
            )
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
fun MealStatsCard(
    mealName: String,
    icon: ImageVector,
    total: Long,
    male: Long,
    female: Long,
    maleVerified: Long,
    femaleVerified: Long,
    maleAuto: Long,
    femaleAuto: Long
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = AppShapes.extraLarge
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            icon,
                            null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(mealName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = total.toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            GenderStatsRow("Male", Icons.Filled.Male, male, maleVerified, maleAuto)
            GenderStatsRow("Female", Icons.Filled.Female, female, femaleVerified, femaleAuto)
        }
    }
}

@Composable
fun GenderStatsRow(
    gender: String,
    icon: ImageVector,
    totalCount: Long,
    verified: Long,
    auto: Long
) {
    val totalProcessed = verified + auto
    val verifiedWeight = if (totalProcessed > 0) verified.toFloat() / totalProcessed else 0f

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Top Row: Label and Total Count
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (gender == "Male") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp)
                )
                Text(gender, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            }
            // Displaying the previously UNUSED totalCount
            Text(
                text = "$totalCount Total",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Middle Row: Visual Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (verified > 0) {
                Box(
                    Modifier
                        .weight(verifiedWeight)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.8f))
                )
            }
            if (auto > 0) {
                Box(
                    Modifier
                        .weight(1f - verifiedWeight)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                )
            }
        }

        // Bottom Row: Detailed numbers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.8f), CircleShape)
                )
                Text("Verified: $verified", style = MaterialTheme.typography.labelMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f), CircleShape)
                )
                Text("Auto: $auto", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

// --- Helper Composables ---
@Composable
fun HeroStatsCard(total: Int, grandTotal: Int, percentage: Float, selectedGender: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = AppShapes.extraLarge
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "STUDENTS PRESENT",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    total.toString(),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "/ $grandTotal",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            if (selectedGender != "All") {
                Text(
                    "$selectedGender View",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
fun YearAttendanceCard(year: Int, yearTotal: Int, departments: Map<String, Int>, totalStudents: Int) {
    val yearIcon = when (year) {
        1 -> Icons.Filled.LooksOne; 2 -> Icons.Filled.LooksTwo; 3 -> Icons.Filled.Looks3; 4 -> Icons.Filled.Looks4; else -> Icons.Filled.School
    }
    val yearPercentage = if (totalStudents > 0) (yearTotal.toFloat() / totalStudents * 100) else 0f

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = AppShapes.large
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(yearIcon, null, modifier = Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Column {
                    Text("Year $year", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${yearPercentage.toInt()}% of displayed students", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.weight(1f))
                Text(yearTotal.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider()
            departments.entries.sortedByDescending { it.value }.forEach { (dept, count) ->
                DepartmentRow(dept, count, yearTotal)
            }
        }
    }
}

@Composable
fun DepartmentRow(department: String, count: Int, yearTotal: Int) {
    val percentage = if (yearTotal > 0) count.toFloat() / yearTotal else 0f
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(department, style = MaterialTheme.typography.bodyMedium)
            Text(count.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { percentage },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
        )
    }
}