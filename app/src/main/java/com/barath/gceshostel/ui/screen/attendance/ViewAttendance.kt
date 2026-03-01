package com.barath.gceshostel.ui.screen.attendance

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.SQLAttendance
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar

@Composable
fun ViewAttendanceRoute(onShowToast: (String) -> Unit) {
    val viewModel: ViewAttendanceViewModel = hiltViewModel()
    viewModel.getAttendanceData(onToast = onShowToast)
    val attendanceData by viewModel.attendanceData.collectAsStateWithLifecycle()
    ViewAttendanceScreen(attendanceData)
}

@Composable
fun ViewAttendanceScreen(attendanceData: List<SQLAttendance>) {
    Scaffold(
        topBar = NavBackTopBar("Attendance Summary", LocalOnBack.current)
    ) { paddingValues ->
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
                val present = filteredData.sumOf { it.presentCount }
                val capacity = filteredData.sumOf { it.totalDeptWise }
                val byYearPresent = filteredData.groupBy { it.year }
                    .mapValues { it.value.sumOf { d -> d.presentCount } }
                val byYearAndDeptPresent = filteredData.groupBy { it.year }
                    .mapValues { ye -> ye.value.associate { it.dept to it.presentCount } }
            }
        }
        Column(
            modifier = Modifier.padding(top = paddingValues.calculateTopPadding())
        ) {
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

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
            ) {
                item {
                    Text("$selectedGender Total: ${stats.present} / ${stats.capacity}", style = MaterialTheme.typography.headlineMedium)
                    HorizontalDivider()
                }

                stats.byYearAndDeptPresent.forEach { (year, depts) ->
                    item {
                        Text("Year $year (Present: ${stats.byYearPresent[year]})", style = MaterialTheme.typography.titleLarge)
                    }

                    items(depts.toList()) { (dept, count) ->
                        Text("  • $dept: $count", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

}
