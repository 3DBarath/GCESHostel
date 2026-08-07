package com.barath.gceshostel.ui.screen.attendance

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.SQLAttendance
import com.barath.gceshostel.ui.components.SkeletonCard
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar

@Composable
fun ViewAttendanceRoute(onShowToast: (String) -> Unit) {
    val viewModel: ViewAttendanceViewModel = hiltViewModel()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle(initialValue = true)
    viewModel.getAttendanceData(onToast = onShowToast)
    val attendanceData by viewModel.attendanceData.collectAsStateWithLifecycle()
    ViewAttendanceScreen(attendanceData = attendanceData, isLoading = isLoading)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ViewAttendanceScreen(attendanceData: List<SQLAttendance>, isLoading: Boolean = false) {
    Scaffold(
        topBar = NavBackTopBar("Attendance Summary", LocalOnBack.current)
    ) { paddingValues ->
        var selectedGender by remember { mutableStateOf("Both") }
        val options = remember { listOf("Male", "Female", "Both") }
        val filteredData = remember(attendanceData, selectedGender) {
            if (selectedGender == "Both") attendanceData
            else attendanceData.filter { it.gender.equals(selectedGender, ignoreCase = true) }
        }
        // Use derivedStateOf for lazy computation — only computes when read during composition
        val stats by remember(filteredData) {
            derivedStateOf {
                val present = filteredData.sumOf { it.presentCount }
                val capacity = filteredData.sumOf { it.totalDeptWise }
                object {
                    val present = present
                    val capacity = capacity
                    val fillRatio = if (capacity > 0) present.toFloat() / capacity else 0f
                    val byYearPresent = filteredData.groupBy { it.year }
                        .mapValues { it.value.sumOf { d -> d.presentCount } }
                    val byYearCapacity = filteredData.groupBy { it.year }
                        .mapValues { it.value.sumOf { d -> d.totalDeptWise } }
                    val byYearAndDeptPresent = filteredData.groupBy { it.year }
                        .mapValues { ye -> ye.value.groupBy { d -> d.dept }.mapValues { dEntry -> dEntry.value.sumOf { d -> d.presentCount } } }
                    val byYearAndDeptCapacity = filteredData.groupBy { it.year }
                        .mapValues { ye -> ye.value.groupBy { d -> d.dept }.mapValues { dEntry -> dEntry.value.sumOf { d -> d.totalDeptWise } } }
                }
            }
        }

        Column(modifier = Modifier.padding(top = paddingValues.calculateTopPadding())) {
            // Gender filter
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                options.forEachIndexed { index, string ->
                    SegmentedButton(
                        selected = selectedGender == string,
                        onClick = { selectedGender = string },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size)
                    ) { Text(string) }
                }
            }

            if (isLoading) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SkeletonCard(lines = 2, hasTitle = true)
                    SkeletonCard(lines = 3, hasTitle = true)
                    SkeletonCard(lines = 3, hasTitle = true)
                }
            } else if (filteredData.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No attendance records found.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Summary hero card
                    item {
                        val fillColor = when {
                            stats.fillRatio >= 0.8f -> MaterialTheme.colorScheme.primary
                            stats.fillRatio >= 0.5f -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.error
                        }
                        val animatedProgress by animateFloatAsState(
                            targetValue = stats.fillRatio,
                            animationSpec = tween(800),
                            label = "progress"
                        )
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Column {
                                        Text(
                                            "$selectedGender Attendance",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "${stats.present}",
                                            style = MaterialTheme.typography.displaySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = fillColor
                                        )
                                    }
                                    Text(
                                        "/ ${stats.capacity} total",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { animatedProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .semantics { stateDescription = "${(stats.fillRatio * 100).toInt()}% present" },
                                    color = fillColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeCap = StrokeCap.Round
                                )
                                Text(
                                    "${(stats.fillRatio * 100).toInt()}% present",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Per-year cards
                    stats.byYearAndDeptPresent.keys.sorted().forEach { year ->
                        item {
                            val yearPresent = stats.byYearPresent[year] ?: 0
                            val yearCapacity = stats.byYearCapacity[year] ?: 0
                            val yearRatio = if (yearCapacity > 0) yearPresent.toFloat() / yearCapacity else 0f
                            val yearColor = when {
                                yearRatio >= 0.8f -> MaterialTheme.colorScheme.primary
                                yearRatio >= 0.5f -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.error
                            }
                            val animatedYearProgress by animateFloatAsState(
                                targetValue = yearRatio,
                                animationSpec = tween(800),
                                label = "yearProgress$year"
                            )

                            ElevatedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Year $year",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "$yearPresent / $yearCapacity",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = yearColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { animatedYearProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .semantics { stateDescription = "${(yearRatio * 100).toInt()}% present" },
                                        color = yearColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        strokeCap = StrokeCap.Round
                                    )
                                    // Dept chips
                                    val depts = stats.byYearAndDeptPresent[year] ?: emptyMap()
                                    val deptCapacities = stats.byYearAndDeptCapacity[year] ?: emptyMap()
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        depts.entries.sortedBy { it.key }.forEach { (dept, count) ->
                                            val cap = deptCapacities[dept] ?: 0
                                            val deptRatio = if (cap > 0) count.toFloat() / cap else 0f
                                            val chipColor = when {
                                                deptRatio >= 0.8f -> MaterialTheme.colorScheme.primaryContainer
                                                deptRatio >= 0.5f -> MaterialTheme.colorScheme.tertiaryContainer
                                                else -> MaterialTheme.colorScheme.errorContainer
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = chipColor
                                            ) {
                                                Text(
                                                    "$dept: $count",
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Medium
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
