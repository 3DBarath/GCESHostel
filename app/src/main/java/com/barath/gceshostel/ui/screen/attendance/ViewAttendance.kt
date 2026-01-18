package com.barath.gceshostel.ui.screen.attendance

import android.util.Log
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
    val TAG = "DATA "
    Scaffold(
        topBar = NavBackTopBar("View Attendance", LocalOnBack.current)
    ) {
        attendanceData.forEach { attendance ->
            Log.d(TAG, attendance.year.toString())
            Log.d(TAG, attendance.dept)
            Log.d(TAG, attendance.totalDeptWise.toString())
        }
    }
}
