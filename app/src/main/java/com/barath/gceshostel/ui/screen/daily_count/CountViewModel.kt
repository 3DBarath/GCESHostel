package com.barath.gceshostel.ui.screen.daily_count

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.Student
import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.DailyStatusResponse
import com.barath.common.dto.MenuResponse
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostel.domain.repository.MenuRepository
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import com.barath.gceshostel.domain.usecase.GetMenuForDayUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CountUiState(
    val dailyStatus: DailyStatusResponse? = null,
    val weeklyPlan: WeeklyDietPlanRequest? = null,
    val tomorrowMenu: List<MenuResponse> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val isPresent: Boolean = true,
    val isOverrideMode: Boolean = false
)

@HiltViewModel
class CountViewModel @Inject constructor(
    private val repository: SmartFoodRepository,
    private val menuRepository: MenuRepository,
    private val getMenuForDayUseCase: GetMenuForDayUseCase,
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(CountUiState())
    val uiState = _uiState.asStateFlow()

    private var currentUserId: String? = null
    private var menuCollectorJob: kotlinx.coroutines.Job? = null

    init {
        observeUser()
    }

    private fun observeUser() {
        viewModelScope.launch {
            sessionManager.getUser().collect { user ->
                if (user != null) {
                    currentUserId = user.id


                    val isPresent = when (user) {


                        is Student -> user.attendance
                        else -> true
                    }

                    _uiState.update { it.copy(isPresent = isPresent) }

                    refreshData()


                    val tomorrowDay = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).plusDays(1).dayOfWeek.name
                    menuCollectorJob?.cancel()
                    menuCollectorJob = launch {
                        getMenuForDayUseCase(tomorrowDay).collect { menuList ->
                            _uiState.update { it.copy(tomorrowMenu = menuList) }
                        }
                    }
                }
            }
        }
    }

    fun overrideAbsence() {
        _uiState.update { it.copy(isOverrideMode = true) }
    }

    fun refreshData() {
        val userId = currentUserId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true) }


            val statusResult = repository.getNextDayStatus(userId)
            val planResult = repository.getWeeklyPlan(userId)



            menuRepository.getWeeklyMenu()

            _uiState.update { currentState ->
                var newState = currentState.copy(loading = false)

                statusResult.onSuccess { newState = newState.copy(dailyStatus = it) }
                    .onFailure { newState = newState.copy(error = it.message) }

                planResult.onSuccess { newState = newState.copy(weeklyPlan = it) }
                    .onFailure { newState = newState.copy(error = it.message) }

                newState
            }
        }
    }

    fun updateNextDayStatus(bf: Boolean, ln: Boolean, dn: Boolean, onShowToast: (String) -> Unit) {
        if (_uiState.value.loading) return
        val userId = currentUserId ?: return
        _uiState.update { it.copy(loading = true) }
        viewModelScope.launch {
            val result = repository.updateNextDayStatus(
                DailyStatusRequest(userId = userId, next_day_bf = bf, next_day_ln = ln, next_day_dn = dn)
            )
            result.onSuccess { status ->
                onShowToast("Update Successfully")
                _uiState.update { it.copy(dailyStatus = status, loading = false) }
            }.onFailure { e ->
                val errorMsg = e.message?.takeIf { it.isNotBlank() } ?: "Ran into an error try later"
                onShowToast(errorMsg)
                _uiState.update { it.copy(error = e.message, loading = false) }
            }
        }
    }

    fun updateWeeklyPlan(plan: WeeklyDietPlanRequest, onShowToast: (String) -> Unit) {
        if (_uiState.value.loading) return
        val userId = currentUserId ?: return
        val securePlan = plan.copy(userId = userId)
        _uiState.update { it.copy(loading = true) }

        viewModelScope.launch {
            val result = repository.updateWeeklyPlan(securePlan)

            result.onSuccess {
                _uiState.update { it.copy(loading = false, weeklyPlan = securePlan) }
                onShowToast("Updated")
            }.onFailure { e ->
                val errorMsg = e.message?.takeIf { it.isNotBlank() } ?: "Error while updating"
                onShowToast(errorMsg)
                _uiState.update { it.copy(loading = false, error = e.message) }
            }
        }
    }
}
