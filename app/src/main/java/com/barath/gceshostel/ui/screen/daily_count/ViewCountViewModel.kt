package com.barath.gceshostel.ui.screen.daily_count

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.DailyMessStatsDto
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ViewCountUiState(
    val stats: DailyMessStatsDto? = null,
    val loading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ViewCountViewModel @Inject constructor(
    private val repository: SmartFoodRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ViewCountUiState())
    val uiState = _uiState.asStateFlow()

    init {
        loadStats()
    }

    fun loadStats() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            repository.getTomorrowStats()
                .onSuccess { stats ->
                    _uiState.update { it.copy(stats = stats, loading = false) }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(error = e.message, loading = false) }
                }
        }
    }
}
