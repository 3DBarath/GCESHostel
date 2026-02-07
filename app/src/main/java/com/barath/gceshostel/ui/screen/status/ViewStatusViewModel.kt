package com.barath.gceshostel.ui.screen.status

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.DailyMessStatsDto
import com.barath.common.dto.SQLAttendance
import com.barath.gceshostel.data.usecase.GetAttendanceUseCase
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// Unified UI State for admin view
data class ViewStatusUiState(
    // Attendance Tab
    val attendanceData: List<SQLAttendance> = emptyList(),
    val attendanceLoading: Boolean = false,
    val attendanceError: String? = null,
    
    // Count Tab
    val countStats: DailyMessStatsDto? = null,
    val countLoading: Boolean = false,
    val countError: String? = null,
    
    // General
    val selectedTab: Int = 0
)

@HiltViewModel
class ViewStatusViewModel @Inject constructor(
    private val getAttendanceUseCase: GetAttendanceUseCase,
    private val smartFoodRepository: SmartFoodRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ViewStatusUiState())
    val uiState = _uiState.asStateFlow()

    init {
        // Load both tabs' data on initialization
        loadAttendanceData()
        loadCountStats()
    }

    // ===== ATTENDANCE TAB FUNCTIONS (from ViewAttendanceViewModel) =====

    fun loadAttendanceData(onToast: (String) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(attendanceLoading = true) }
            
            val result = getAttendanceUseCase()
            result.onSuccess { response ->
                _uiState.update {
                    it.copy(
                        attendanceData = response.attendanceData ?: emptyList(),
                        attendanceLoading = false,
                        attendanceError = null
                    )
                }
            }.onFailure { e ->
                onToast(e.message ?: "Failed to load attendance data")
                _uiState.update {
                    it.copy(
                        attendanceLoading = false,
                        attendanceError = e.message
                    )
                }
            }
        }
    }

    // ===== COUNT TAB FUNCTIONS (from ViewCountViewModel) =====

    fun loadCountStats() {
        viewModelScope.launch {
            _uiState.update { it.copy(countLoading = true) }
            
            val result = smartFoodRepository.getTomorrowStats()
            result.onSuccess { stats ->
                _uiState.update {
                    it.copy(
                        countStats = stats,
                        countLoading = false,
                        countError = null
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        countLoading = false,
                        countError = e.message
                    )
                }
            }
        }
    }

    // ===== TAB MANAGEMENT =====

    fun onTabChanged(tabIndex: Int) {
        _uiState.update { it.copy(selectedTab = tabIndex) }
    }

    fun refreshCurrentTab(onToast: (String) -> Unit = {}) {
        when (_uiState.value.selectedTab) {
            0 -> loadAttendanceData(onToast)
            1 -> loadCountStats()
        }
    }
}
