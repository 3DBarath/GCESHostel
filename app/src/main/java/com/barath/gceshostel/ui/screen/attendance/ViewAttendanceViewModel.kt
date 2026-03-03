package com.barath.gceshostel.ui.screen.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.SQLAttendance
import com.barath.gceshostel.domain.usecase.GetAttendanceUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class ViewAttendanceViewModel @Inject constructor(private val getAttendanceUseCase: GetAttendanceUseCase) :
    ViewModel() {
    val attendanceData = MutableStateFlow(emptyList<SQLAttendance>())
    val isLoading = MutableStateFlow(true)

    fun getAttendanceData(onToast: (String) -> Unit) {
        viewModelScope.launch {
            isLoading.value = true
            val response = getAttendanceUseCase()
            response.onSuccess { data ->
                attendanceData.value = data.attendanceData ?: listOf()
                onToast(data.message)
            }
            response.onFailure { exception ->
                onToast(exception.message ?: "Error")
            }
            isLoading.value = false
        }
    }
}