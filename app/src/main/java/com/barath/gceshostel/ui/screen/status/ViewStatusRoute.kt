package com.barath.gceshostel.ui.screen.status

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.DailyMessStatsDto
import com.barath.common.dto.SQLAttendance
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar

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
                Icon(Icons.Default.Refresh, "Refresh")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            // Tab Row
            TabRow(selectedTabIndex = uiState.selectedTab) {
                Tab(
                    selected = uiState.selectedTab == 0,
                    onClick = { viewModel.onTabChanged(0) },
                    text = { Text("Attendance") }
                )
                Tab(
                    selected = uiState.selectedTab == 1,
                    onClick = { viewModel.onTabChanged(1) },
                    text = { Text("Food Count") }
                )
            }

            // Tab Content
            when (uiState.selectedTab) {
                0 -> AttendanceTabContent(
                    attendanceData = uiState.attendanceData,
                    isLoading = uiState.attendanceLoading,
                    error = uiState.attendanceError,
                    onRetry = { viewModel.loadAttendanceData(onShowToast) }
                )

                1 -> FoodCountTabContent(
                    stats = uiState.countStats,
                    isLoading = uiState.countLoading,
                    error = uiState.countError,
                    onRetry = { viewModel.loadCountStats() }
                )
            }
        }
    }
}

// ===== ATTENDANCE TAB CONTENT (from ViewAttendance.kt) =====

@Composable
fun AttendanceTabContent(
    attendanceData: List<SQLAttendance>,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        when {
            isLoading -> CircularProgressIndicator()
            error != null -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Error loading attendance data", color = MaterialTheme.colorScheme.error)
                    Text(error)
                    Button(onClick = onRetry) { Text("Retry") }
                }
            }

            else -> {
                var selectedGender by remember { mutableStateOf("Both") }
                val options = listOf("Male", "Female", "Both")

                val filteredData = remember(attendanceData, selectedGender) {
                    if (selectedGender == "Both") {
                        attendanceData
                    } else {
                        attendanceData.filter { it.gender.equals(selectedGender, ignoreCase = true) }
                    }
                }

                val stats = remember(filteredData) {
                    object {
                        val total = filteredData.sumOf { it.totalDeptWise }
                        val byYear = filteredData.groupBy { it.year }
                            .mapValues { it.value.sumOf { d -> d.totalDeptWise } }
                        val byYearAndDept = filteredData.groupBy { it.year }
                            .mapValues { ye -> ye.value.associate { it.dept to it.totalDeptWise } }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    // Gender Filter
                    SingleChoiceSegmentedButtonRow(
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        options.forEachIndexed { index, string ->
                            SegmentedButton(
                                selected = selectedGender == string,
                                onClick = { selectedGender = string },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size)
                            ) {
                                Text(string)
                            }
                        }
                    }

                    // Stats Display
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            Text(
                                "$selectedGender Total: ${stats.total}",
                                style = MaterialTheme.typography.headlineMedium,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            HorizontalDivider()
                        }

                        stats.byYearAndDept.forEach { (year, depts) ->
                            item {
                                Text(
                                    "Year $year (Total: ${stats.byYear[year]})",
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }

                            items(depts.toList()) { (dept, count) ->
                                Text(
                                    "  • $dept: $count",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ===== FOOD COUNT TAB CONTENT (from ViewCountRoute.kt) =====

@Composable
fun FoodCountTabContent(
    stats: DailyMessStatsDto?,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        when {
            isLoading -> CircularProgressIndicator()
            error != null -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Error loading stats", color = MaterialTheme.colorScheme.error)
                    Text(error)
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
            .fillMaxWidth()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Pending Approvals Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Pending Approvals",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${stats.total_unverified} people haven't replied yet. Their default preferences are included below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }

        // Meal Stats Cards
        StatsCard(
            "Breakfast",
            stats.total_bf,
            stats.male_bf, stats.female_bf,
            stats.male_bf_verified, stats.female_bf_verified,
            stats.male_bf_auto, stats.female_bf_auto
        )
        StatsCard(
            "Lunch",
            stats.total_ln,
            stats.male_ln, stats.female_ln,
            stats.male_ln_verified, stats.female_ln_verified,
            stats.male_ln_auto, stats.female_ln_auto
        )
        StatsCard(
            "Dinner",
            stats.total_dn,
            stats.male_dn, stats.female_dn,
            stats.male_dn_verified, stats.female_dn_verified,
            stats.male_dn_auto, stats.female_dn_auto
        )
    }
}

@Composable
fun StatsCard(
    label: String,
    total: Long,
    male: Long, female: Long,
    mVer: Long, fVer: Long,
    mAuto: Long, fAuto: Long
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = total.toString(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)

            // Male Row
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Male", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        "Total: $male",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "$mVer Verified",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "$mAuto Auto",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Female Row
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Female", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        "Total: $female",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "$fVer Verified",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "$fAuto Auto",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
    }
}
