package com.barath.gceshostel.ui.screen.attendance

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.SQLAttendance
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.HostelEmblemMedallion
import com.barath.gceshostel.ui.components.SkeletonCard
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapePill

@Composable
fun ViewAttendanceRoute(onShowToast: (String) -> Unit) {
    val viewModel: ViewAttendanceViewModel = hiltViewModel()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle(initialValue = true)
    LaunchedEffect(Unit) {
        viewModel.getAttendanceData(onToast = onShowToast)
    }
    val attendanceData by viewModel.attendanceData.collectAsStateWithLifecycle()
    ViewAttendanceScreen(attendanceData = attendanceData, isLoading = isLoading)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ViewAttendanceScreen(attendanceData: List<SQLAttendance>, isLoading: Boolean = false) {
    val tokens = LocalHostelTokens.current

    Box(modifier = Modifier.fillMaxSize()) {
        HostelAmbientBackdrop(tokens = tokens)

        Scaffold(
            containerColor = Color.Transparent,
            topBar = NavBackTopBar("Attendance Summary", LocalOnBack.current)
        ) { paddingValues ->
            var selectedGender by remember { mutableStateOf("Both") }
            val options = remember { listOf("Male", "Female", "Both") }
            val filteredData = remember(attendanceData, selectedGender) {
                if (selectedGender == "Both") attendanceData
                else attendanceData.filter { it.gender.equals(selectedGender, ignoreCase = true) }
            }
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

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                ) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        options.forEachIndexed { index, option ->
                            SegmentedButton(
                                selected = selectedGender == option,
                                onClick = { selectedGender = option },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                                modifier = Modifier.testTag("view_attendance_gender_${option.lowercase()}"),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = tokens.brandContainerActive,
                                    activeContentColor = tokens.onBrandContainerActive,
                                    inactiveContainerColor = tokens.cardSurface,
                                    inactiveContentColor = tokens.subtitleInk,
                                    activeBorderColor = tokens.brandPrimary.copy(alpha = 0.35f),
                                    inactiveBorderColor = tokens.cardBorder
                                )
                            ) {
                                Text(option, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    if (isLoading) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SkeletonCard(lines = 2, hasTitle = true)
                            SkeletonCard(lines = 3, hasTitle = true)
                            SkeletonCard(lines = 3, hasTitle = true)
                        }
                    } else if (filteredData.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HostelEmblemMedallion(
                                    backgroundColor = tokens.tonalWellFill,
                                    iconTint = tokens.brandPrimary,
                                    icon = Icons.Rounded.Inbox,
                                    size = 76.dp,
                                    iconSize = 32.dp
                                )
                                Text(
                                    "No attendance records found.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = tokens.subtitleInk
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 8.dp,
                                bottom = 32.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                val fillColor = when {
                                    stats.fillRatio >= 0.75f -> tokens.successInk
                                    stats.fillRatio >= 0.5f -> tokens.warningInk
                                    else -> tokens.scoreCoralInk
                                }
                                val animatedProgress by animateFloatAsState(
                                    targetValue = stats.fillRatio,
                                    animationSpec = tween(800),
                                    label = "progress"
                                )
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = ShapeHeroCard,
                                    color = tokens.cardSurface,
                                    border = BorderStroke(1.dp, tokens.cardBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(22.dp),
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
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = tokens.subtitleInk
                                                )
                                                Text(
                                                    "${stats.present}",
                                                    style = MaterialTheme.typography.displaySmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = fillColor
                                                )
                                            }
                                            Text(
                                                "/ ${stats.capacity} total",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = tokens.subtitleInk
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { animatedProgress },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .semantics {
                                                    stateDescription = "${(stats.fillRatio * 100).toInt()}% present"
                                                },
                                            color = fillColor,
                                            trackColor = tokens.tonalWellFill,
                                            strokeCap = StrokeCap.Round
                                        )
                                        Text(
                                            "${(stats.fillRatio * 100).toInt()}% present",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = tokens.subtitleInk
                                        )
                                    }
                                }
                            }

                            stats.byYearAndDeptPresent.keys.sorted().forEach { year ->
                                item(key = year) {
                                    val yearPresent = stats.byYearPresent[year] ?: 0
                                    val yearCapacity = stats.byYearCapacity[year] ?: 0
                                    val yearRatio = if (yearCapacity > 0) yearPresent.toFloat() / yearCapacity else 0f
                                    val yearColor = when {
                                        yearRatio >= 0.75f -> tokens.successInk
                                        yearRatio >= 0.5f -> tokens.warningInk
                                        else -> tokens.scoreCoralInk
                                    }
                                    val animatedYearProgress by animateFloatAsState(
                                        targetValue = yearRatio,
                                        animationSpec = tween(800),
                                        label = "yearProgress$year"
                                    )

                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = ShapeBentoTile,
                                        color = tokens.cardSurface,
                                        border = BorderStroke(1.dp, tokens.cardBorder)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(18.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "Year $year",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = tokens.headingInk
                                                )
                                                Surface(
                                                    color = tokens.tonalWellFill,
                                                    shape = ShapePill
                                                ) {
                                                    Text(
                                                        "$yearPresent / $yearCapacity",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = yearColor,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                            LinearProgressIndicator(
                                                progress = { animatedYearProgress },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .semantics {
                                                        stateDescription = "${(yearRatio * 100).toInt()}% present"
                                                    },
                                                color = yearColor,
                                                trackColor = tokens.tonalWellFill,
                                                strokeCap = StrokeCap.Round
                                            )
                                            val depts = stats.byYearAndDeptPresent[year] ?: emptyMap()
                                            val deptCapacities = stats.byYearAndDeptCapacity[year] ?: emptyMap()
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                depts.entries.sortedBy { it.key }.forEach { (dept, count) ->
                                                    val cap = deptCapacities[dept] ?: 0
                                                    val deptRatio = if (cap > 0) count.toFloat() / cap else 0f
                                                    val (chipBg, chipInk) = when {
                                                        deptRatio >= 0.75f -> tokens.successBg to tokens.successInk
                                                        deptRatio >= 0.5f -> tokens.warningBg to tokens.warningInk
                                                        else -> tokens.scoreCoralBg to tokens.scoreCoralInk
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = chipBg
                                                    ) {
                                                        Text(
                                                            "$dept: $count",
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = chipInk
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
    }
}
