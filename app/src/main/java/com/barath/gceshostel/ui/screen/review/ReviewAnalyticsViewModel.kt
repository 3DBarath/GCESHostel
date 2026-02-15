package com.barath.gceshostel.ui.screen.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.FoodAnalyticsDTO
import com.barath.gceshostel.domain.repository.ReviewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AnalyticsUiState(
    val isLoading: Boolean = false,
    val analytics: List<FoodAnalyticsDTO> = emptyList(),
    val groupedAnalytics: Map<String, List<FoodAnalyticsDTO>> = emptyMap(), // Optimized access
    val error: String? = null,
    
    // Performance Analytics State
    val performanceAnalytics: com.barath.common.dto.AdminAnalyticsDTO? = null,
    val selectedStartDate: java.time.LocalDate = java.time.LocalDate.now().minusDays(7),
    val selectedEndDate: java.time.LocalDate = java.time.LocalDate.now(),
    val showDatePicker: DatePickerType? = null,
    
    // Pull-to-Refresh
    val isRefreshing: Boolean = false
)

enum class DatePickerType { START, END }

@HiltViewModel
class ReviewAnalyticsViewModel @Inject constructor(
    private val repository: ReviewRepository,
    private val analyticsRepository: com.barath.gceshostel.domain.repository.ReviewAnalyticsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnalyticsUiState())
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()
    
    private val apiDateFormatter = java.time.format.DateTimeFormatter.ISO_LOCAL_DATE

    init {
        fetchAnalytics()
        loadPerformanceAnalytics()
    }

    fun fetchAnalytics() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            repository.getAnalytics()
                .onSuccess { data ->
                    val grouped = data.groupBy { it.day }
                    _uiState.update { 
                        it.copy(
                            isLoading = false, 
                            analytics = data,
                            groupedAnalytics = grouped
                        ) 
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message) }
                }
        }
    }
    
    /**
     * Pull-to-refresh: Reloads both food analytics and performance analytics
     */
    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            // Reload both analytics
            fetchAnalytics()
            loadPerformanceAnalytics()
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }
    
    fun loadPerformanceAnalytics() {
        val startDate = _uiState.value.selectedStartDate.format(apiDateFormatter)
        val endDate = _uiState.value.selectedEndDate.format(apiDateFormatter)

        viewModelScope.launch {
            // Don't set global isLoading to true here to avoid flickering the main tab if user is just switching dates
            // Or maybe separate loading state? For now, re-use creates a simple experience.
            _uiState.update { it.copy(isLoading = true, error = null) }
            
            analyticsRepository.getAdminAnalytics(startDate, endDate)
                .onSuccess { data ->
                    _uiState.update { 
                        it.copy(
                            performanceAnalytics = data,
                            isLoading = false
                        ) 
                    }
                }
                .onFailure { e ->
                    _uiState.update { 
                        it.copy(
                            error = e.message ?: "Failed to load performance analytics",
                            isLoading = false
                        ) 
                    }
                }
        }
    }

    fun onStartDateSelected(date: java.time.LocalDate) {
        val today = java.time.LocalDate.now()
        val validDate = if (date.isAfter(today)) today else date

        val currentDate = _uiState.value.selectedEndDate
        if (validDate.isAfter(currentDate)) {
            _uiState.update { it.copy(selectedStartDate = validDate, selectedEndDate = validDate) }
        } else {
            _uiState.update { it.copy(selectedStartDate = validDate) }
        }
        loadPerformanceAnalytics()
    }

    fun onEndDateSelected(date: java.time.LocalDate) {
        val today = java.time.LocalDate.now()
        val validDate = if (date.isAfter(today)) today else date

        val startDate = _uiState.value.selectedStartDate
        if (validDate.isBefore(startDate)) {
            _uiState.update { it.copy(selectedStartDate = validDate, selectedEndDate = validDate) }
        } else {
            _uiState.update { it.copy(selectedEndDate = validDate) }
        }
        loadPerformanceAnalytics()
    }
    
    fun showDatePicker(type: DatePickerType) {
        _uiState.update { it.copy(showDatePicker = type) }
    }
    
    fun hideDatePicker() {
        _uiState.update { it.copy(showDatePicker = null) }
    }
    
    fun setRangeLast7Days() {
        val end = java.time.LocalDate.now()
        val start = end.minusDays(6)
        _uiState.update { it.copy(selectedStartDate = start, selectedEndDate = end) }
        loadPerformanceAnalytics()
    }
    
    fun setRangeLast30Days() {
        val end = java.time.LocalDate.now()
        val start = end.minusDays(29)
        _uiState.update { it.copy(selectedStartDate = start, selectedEndDate = end) }
        loadPerformanceAnalytics()
    }
    
    fun setRangeThisMonth() {
        val end = java.time.LocalDate.now()
        val start = end.withDayOfMonth(1)
        _uiState.update { it.copy(selectedStartDate = start, selectedEndDate = end) }
        loadPerformanceAnalytics()
    }
    
    fun setRangePreviousWeek() {
        val today = java.time.LocalDate.now()
        // Previous week definition: The 7-day period ending 7 days ago?
        // Or Monday-Sunday of last week?
        // Let's do Last Week (Mon-Sun).
        val lastSunday = today.minusDays(today.dayOfWeek.value.toLong())
        val lastMonday = lastSunday.minusDays(6)
        _uiState.update { it.copy(selectedStartDate = lastMonday, selectedEndDate = lastSunday) }
        loadPerformanceAnalytics()
    }

    fun setRangePreviousMonth() {
        val today = java.time.LocalDate.now()
        val end = today.withDayOfMonth(1).minusDays(1)
        val start = end.withDayOfMonth(1)
        _uiState.update { it.copy(selectedStartDate = start, selectedEndDate = end) }
        loadPerformanceAnalytics()
    }
}

