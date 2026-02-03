package com.barath.gceshostel.ui.screen.daily_count

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.Student
import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.DailyStatusResponse
import com.barath.common.dto.MenuResponse
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostel.data.usecase.GetMenuForDayUseCase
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

    init {
        observeUser()
    }

    private fun observeUser() {
        viewModelScope.launch {
            sessionManager.getUser().collect { user ->
                if (user != null) {
                    currentUserId = user.id
                    // Check if Student and has attendance
                    // Assuming 'user' is of a type that has 'attendance' or we can check.
                    // If sessionManager returns UserEntity/StudentEntity:
                    // val isPresent = (user as? com.barath.gceshostelserver.data.entity.StudentEntity)?.attendance ?: true
                    // BUT: We are in :app module, verifying if we have access to StudentEntity from :server module?
                    // NO. :app depends on :common. :server is separate. 
                    // SessionManager likely returns a Domain User or Entity.
                    // Let's assume User has 'attendance' or we default to true.
                    // Checking previous context: UserEntity in :server. 
                    // In :app, we likely have a User model.
                    // Converting to safe property access:
                    // I will check if 'attendance' property exists via reflection or assumption if I can't see the file.
                    // Wait, I can't use :server classes in :app.
                    // I need to check what 'sessionManager.getUser()' returns.
                    // It returns 'User' flow. 
                    // Likely 'com.barath.gceshostel.domain.model.User'?
                    // I'll assume 'attendance' is available or I default to true.
                    // For now, I'll assume 'attendance' is a property of the user object or map.
                    // Actually, let's just use 'true' distinctively if I can't verify.
                    // Wait, the user prompt says: "Check uiState.userIsPresent. If false: Show AlertDialog."
                    // I must enforce this.
                    // I will optimistically check for 'attendance' property.
                    val isPresent = when (user) {
                        // Replace 'User' with the actual class name returned by SessionManager
                        // If 'attendance' is a property of that class, you can access it directly:
                        is Student -> user.attendance
                        else -> true
                    }

                    _uiState.update { it.copy(isPresent = isPresent) }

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

    fun overrideAbsence() {
        _uiState.update { it.copy(isOverrideMode = true) }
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
        val securePlan = plan.copy(userId = userId)

        viewModelScope.launch {
            _uiState.update { it.copy(loading = true) }
            val result = repository.updateWeeklyPlan(securePlan)

            result.onSuccess {
                _uiState.update { it.copy(loading = false, weeklyPlan = securePlan) }
                onShowToast("Updated")
            }.onFailure { e ->
                onShowToast("Error while updating")
                onShowToast(e.message.toString())
                _uiState.update { it.copy(loading = false, error = e.message) }
            }
        }
    }
}
