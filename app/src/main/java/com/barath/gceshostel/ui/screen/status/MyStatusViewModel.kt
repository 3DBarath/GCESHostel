package com.barath.gceshostel.ui.screen.status

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.Student
import com.barath.common.data.User
import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.DailyStatusResponse
import com.barath.common.dto.MenuResponse
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.MenuRepository
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import com.barath.gceshostel.domain.usecase.GetMenuForDayUseCase
import com.barath.gceshostel.domain.usecase.GetUserUseCase
import com.barath.gceshostel.domain.usecase.UpdateAttendanceUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject


sealed interface MyStatusUiEvent {
    data class ShowToast(val message: String) : MyStatusUiEvent
}


data class MyStatusUiState(

    val attendanceState: Boolean = true,
    val attendanceLoading: Boolean = false,


    val dailyStatus: DailyStatusResponse? = null,
    val weeklyPlan: WeeklyDietPlanRequest? = null,
    val tomorrowMenu: List<MenuResponse> = emptyList(),
    val planLoading: Boolean = false,


    val confirmationCount: Int = 0,
    val hasConfirmedToday: Boolean = false,
    val isVerified: Boolean = false,
    val canEdit: Boolean = true,


    val error: String? = null,
    val user: User? = null,


    val isRefreshing: Boolean = false
)

@HiltViewModel
class MyStatusViewModel @Inject constructor(

    private val getUserUseCase: GetUserUseCase,
    private val updateAttendanceUseCase: UpdateAttendanceUseCase,

    private val smartFoodRepository: SmartFoodRepository,
    private val menuRepository: MenuRepository,
    private val getMenuForDayUseCase: GetMenuForDayUseCase,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiEvent = Channel<MyStatusUiEvent>()
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _attendanceLoading = MutableStateFlow(false)
    private val _planLoading = MutableStateFlow(false)

    private val _dailyStatus = MutableStateFlow<DailyStatusResponse?>(null)
    private val _weeklyPlan = MutableStateFlow<WeeklyDietPlanRequest?>(null)
    private val _tomorrowMenu = MutableStateFlow<List<MenuResponse>>(emptyList())
    private val _error = MutableStateFlow<String?>(null)

    private var currentUserId: String? = null


    val uiState: StateFlow<MyStatusUiState> = combine(
        getUserUseCase(),
        _attendanceLoading,
        _planLoading,
        _dailyStatus,
        _weeklyPlan,
        _tomorrowMenu,
        _error
    ) { flows ->
        val user = flows[0] as? User
        val attendanceLoading = flows[1] as Boolean
        val planLoading = flows[2] as Boolean
        val dailyStatus = flows[3] as? DailyStatusResponse
        val weeklyPlan = flows[4] as? WeeklyDietPlanRequest

        @Suppress("UNCHECKED_CAST")
        val tomorrowMenu = flows[5] as List<MenuResponse>
        val error = flows[6] as? String

        val confirmCount = dailyStatus?.confirmationCount ?: 0
        val isConfirmed = dailyStatus?.hasConfirmedToday ?: false

        MyStatusUiState(
            user = user,
            attendanceState = (user as? Student)?.attendance ?: true,
            attendanceLoading = attendanceLoading,
            planLoading = planLoading,
            dailyStatus = dailyStatus,
            weeklyPlan = weeklyPlan,
            tomorrowMenu = tomorrowMenu,
            confirmationCount = confirmCount,
            hasConfirmedToday = isConfirmed,
            isVerified = dailyStatus?.isVerified ?: false,
            canEdit = confirmCount < 5,
            error = error
        )
    }.stateIn(
        viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        MyStatusUiState()
    )

    init {
        observeUser()
        observeStatusForMenu()
    }

    private fun observeUser() {
        viewModelScope.launch {
            sessionManager.getUser()
                .map { it?.id }
                .distinctUntilChanged()
                .filterNotNull()
                .collect { userId ->
                    currentUserId = userId
                    refreshData()
                }
        }
    }

    private fun observeStatusForMenu() {
        viewModelScope.launch {
            _dailyStatus.filterNotNull().collectLatest { status ->
                val dayOfWeek = try {
                    if (status.plan_date != null) {
                        java.time.LocalDate.parse(status.plan_date).dayOfWeek.name
                    } else {
                        java.time.LocalDate.now().plusDays(1).dayOfWeek.name
                    }
                } catch (e: Exception) {
                    java.time.LocalDate.now().plusDays(1).dayOfWeek.name
                }

                getMenuForDayUseCase(dayOfWeek).collect { menuList ->
                    _tomorrowMenu.value = menuList
                }
            }
        }
    }


    fun onToggleAttendance(isPresent: Boolean) {
        if (_attendanceLoading.value) return
        _attendanceLoading.value = true
        viewModelScope.launch {
            val response = updateAttendanceUseCase(
                id = uiState.value.user?.id ?: "",
                isPresent = isPresent
            )
            response.onSuccess { message ->
                _uiEvent.send(MyStatusUiEvent.ShowToast(message))
            }.onFailure { throwable ->
                _uiEvent.send(MyStatusUiEvent.ShowToast(throwable.message ?: "Failed to Update"))
            }
            _attendanceLoading.value = false
        }
    }


    fun refreshData() {
        val userId = currentUserId ?: return
        viewModelScope.launch {
            _planLoading.value = true


            val statusResult = smartFoodRepository.getNextDayStatus(userId)
            val planResult = smartFoodRepository.getWeeklyPlan(userId)


            menuRepository.getWeeklyMenu()


            statusResult.onSuccess { _dailyStatus.value = it }
                .onFailure { _error.value = it.message }

            planResult.onSuccess { 
                _weeklyPlan.value = it
                viewModelScope.launch {
                    sessionManager.saveWeeklyPlan(it)
                }
            }
                .onFailure { _error.value = it.message }

            _planLoading.value = false
        }
    }


    fun refresh() {
        viewModelScope.launch {
            refreshData()
        }
    }

    fun updateNextDayStatus(bf: Boolean, ln: Boolean, dn: Boolean, onShowToast: (String) -> Unit) {
        if (_planLoading.value) return
        val userId = currentUserId ?: return
        _planLoading.value = true
        viewModelScope.launch {
            val result = smartFoodRepository.updateNextDayStatus(
                DailyStatusRequest(userId = userId, next_day_bf = bf, next_day_ln = ln, next_day_dn = dn)
            )
            result.onSuccess { status ->
                onShowToast("Update Successfully")
                _dailyStatus.value = status
                status.plan_date?.let { date ->
                    viewModelScope.launch {
                        sessionManager.saveConfirmedPlan(date, bf, ln, dn)
                    }
                }
            }.onFailure { e ->
                onShowToast("Ran into an error try later")
                onShowToast(e.message.toString())
                _error.value = e.message
            }
            _planLoading.value = false
        }
    }

    fun updateWeeklyPlan(plan: WeeklyDietPlanRequest, onShowToast: (String) -> Unit) {
        if (_planLoading.value) return
        val userId = currentUserId ?: return
        val securePlan = plan.copy(userId = userId)
        _planLoading.value = true

        viewModelScope.launch {
            val result = smartFoodRepository.updateWeeklyPlan(securePlan)

            result.onSuccess {
                _weeklyPlan.value = securePlan
                _planLoading.value = false
                onShowToast("Updated")
            }.onFailure { e ->
                onShowToast("Error while updating")
                onShowToast(e.message.toString())
                _error.value = e.message
                _planLoading.value = false
            }
        }
    }
}
