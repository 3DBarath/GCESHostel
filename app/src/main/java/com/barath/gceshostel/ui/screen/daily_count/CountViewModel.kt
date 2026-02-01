package com.barath.gceshostel.ui.screen.daily_count

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.DailyStatusResponse
import com.barath.common.dto.MenuResponse
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostel.data.usecase.GetMenuForDayUseCase
import com.barath.gceshostel.data.usecase.GetWeeklyMenuUseCase
import com.barath.gceshostel.domain.repository.MenuRepository
import com.barath.gceshostel.domain.repository.SmartFoodRepository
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
    val error: String? = null
)

@HiltViewModel
class CountViewModel @Inject constructor(
    private val repository: SmartFoodRepository,
    private val menuRepository: MenuRepository,
    private val getWeeklyMenuUseCase: GetWeeklyMenuUseCase,
    private val getMenuForDayUseCase: GetMenuForDayUseCase,
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(CountUiState())
    val uiState = _uiState.asStateFlow()

    private var currentUserId: String? = null

    init {
        observeUser()
    }

    private fun observeUser() {
        viewModelScope.launch {
            sessionManager.getUser().collect { user ->
                if (user != null) {
                    currentUserId = user.id
                    refreshData()

                    // Observe Menu Reactively
                    val tomorrowDay = java.time.LocalDate.now().plusDays(1).dayOfWeek.name
                    launch {
                        getMenuForDayUseCase(tomorrowDay).collect { menuList ->
                            _uiState.update { it.copy(tomorrowMenu = menuList) }
                        }
                    }
                }
            }
        }
    }

    fun refreshData() {
        val userId = currentUserId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true) }

            // Launch parallel if desired, or sequential for simplicity
            val statusResult = repository.getNextDayStatus(userId)
            val planResult = repository.getWeeklyPlan(userId)

            // Prime the Cache (Cache-First strategy handles the network call if needed)
            // We ignore the result here because the UI updates via the reactive Flow above.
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
        val userId = currentUserId ?: return
        viewModelScope.launch {
            // Optimistic update logic could go here if UI requires instant feedback
            val result = repository.updateNextDayStatus(
                DailyStatusRequest(userId = userId, next_day_bf = bf, next_day_ln = ln, next_day_dn = dn)
            )
            result.onSuccess { status ->
                onShowToast("Update Successfully")
                _uiState.update { it.copy(dailyStatus = status) }
            }.onFailure { e ->
                onShowToast("Ran into an error try later")
                onShowToast(e.message.toString())
                _uiState.update { it.copy(error = e.message) }
            }
        }
    }

    fun updateWeeklyPlan(plan: WeeklyDietPlanRequest, onShowToast: (String) -> Unit) {
        val userId = currentUserId ?: return
        // Ensure the request has the correct userId attached, if the UI didn't set it (though data class is immutable, so we might need to copy)
        // actually the UI likely constructs the request.
        // But WeeklyDietPlanRequest now HAS userId. The UI should set it or we should set it here.
        // Let's assume the UI creates the object, but we should override the ID to be safe or rely on the UI passing a dummy ID that we replace?
        // Data classes are immutable.
        // I'll update the `updateWeeklyPlan` signature to take the plan *without* ID, or just COPY it here.
        // But `WeeklyDietPlanRequest` constructor requires ID.
        // So I'll modify the method to accept the boolean flags or a Partial DTO?
        // Or simpler: The UI passes a request with ANY id, and I overwrite it.

        val securePlan = plan.copy(userId = userId)

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true) }
            val result = repository.updateWeeklyPlan(securePlan)

            result.onSuccess {
                _uiState.update { it.copy(loading = false, weeklyPlan = securePlan) }
                onShowToast("Updated")
            }.onFailure { e ->
                onShowToast("Error while updating")
                _uiState.update { it.copy(loading = false, error = e.message) }
            }
        }
    }
}
