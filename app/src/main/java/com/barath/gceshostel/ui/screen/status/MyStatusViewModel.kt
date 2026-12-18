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
import android.content.Context
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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
    val weeklyUpdateCount: Int = 0,
    val hasConfirmedToday: Boolean = false,
    val isVerified: Boolean = false,
    val canEdit: Boolean = true,


    val error: String? = null,
    val user: User? = null,


    val isRefreshing: Boolean = false,

    /** Set while away on an approved mess reduction: attendance and meals are closed. */
    val awayLock: com.barath.common.dto.MessReductionLock? = null
)

@HiltViewModel
class MyStatusViewModel @Inject constructor(

    private val getUserUseCase: GetUserUseCase,
    private val updateAttendanceUseCase: UpdateAttendanceUseCase,

    private val smartFoodRepository: SmartFoodRepository,
    private val menuRepository: MenuRepository,
    private val getMenuForDayUseCase: GetMenuForDayUseCase,
    private val sessionManager: SessionManager,
    private val tokenRepository: com.barath.gceshostel.data.repository.TokenRepository,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val _uiEvent = Channel<MyStatusUiEvent>()
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _attendanceLoading = MutableStateFlow(false)
    private val _planLoading = MutableStateFlow(false)

    private val _dailyStatus = MutableStateFlow<DailyStatusResponse?>(null)
    private val _weeklyPlan = MutableStateFlow<WeeklyDietPlanRequest?>(null)
    private val _tomorrowMenu = MutableStateFlow<List<MenuResponse>>(emptyList())
    private val _error = MutableStateFlow<String?>(null)
    private val _awayLock = MutableStateFlow<com.barath.common.dto.MessReductionLock?>(null)

    private var currentUserId: String? = null


    val uiState: StateFlow<MyStatusUiState> = combine(
        getUserUseCase(),
        _attendanceLoading,
        _planLoading,
        _dailyStatus,
        _weeklyPlan,
        _tomorrowMenu,
        _error,
        sessionManager.getDailyConfirmCountFlow(),
        sessionManager.getWeeklyConfirmCountFlow()
    ) { flows ->
        val user = flows[0] as? User
        val attendanceLoading = flows[1] as Boolean
        val planLoading = flows[2] as Boolean
        val dailyStatus = flows[3] as? DailyStatusResponse
        val weeklyPlan = flows[4] as? WeeklyDietPlanRequest

        @Suppress("UNCHECKED_CAST")
        val tomorrowMenu = flows[5] as List<MenuResponse>
        val error = flows[6] as? String

        val localDailyCount = flows[7] as Int
        val localWeeklyCount = flows[8] as Int
        val isConfirmed = dailyStatus?.hasConfirmedToday ?: false

        MyStatusUiState(
            user = user,
            attendanceState = (user as? Student)?.attendance ?: true,
            attendanceLoading = attendanceLoading,
            planLoading = planLoading,
            dailyStatus = dailyStatus,
            weeklyPlan = weeklyPlan,
            tomorrowMenu = tomorrowMenu,
            confirmationCount = localDailyCount,
            weeklyUpdateCount = localWeeklyCount,
            hasConfirmedToday = isConfirmed,
            isVerified = dailyStatus?.isVerified ?: false,
            canEdit = localDailyCount < 5,
            error = error
        )
    }.combine(_awayLock) { state, lock ->
        state.copy(awayLock = lock)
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
            if (sessionManager.getUser().first() is Student) {
                tokenRepository.getMessReductionLock()
                    .onSuccess { _awayLock.value = it.takeIf { lock -> lock.locked } }
            }
        }
        viewModelScope.launch {
            _planLoading.value = true


            val statusResult = smartFoodRepository.getNextDayStatus(userId)
            val planResult = smartFoodRepository.getWeeklyPlan(userId)


            menuRepository.getWeeklyMenu()


            statusResult.onSuccess {
                _dailyStatus.value = it
                if (it.isVerified) {
                    try { com.barath.gceshostel.utils.NotificationHelper.cancelFoodReminderNotification(appContext) } catch (_: Exception) {}
                }
            }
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
        
        val localCount = uiState.value.confirmationCount
        if (localCount >= 5) {
            onShowToast("Daily limit reached. Try again tomorrow.")
            return
        }

        _planLoading.value = true
        viewModelScope.launch {
            val result = smartFoodRepository.updateNextDayStatus(
                DailyStatusRequest(userId = userId, next_day_bf = bf, next_day_ln = ln, next_day_dn = dn)
            )
            result.onSuccess { status ->
                onShowToast("Update Successfully")
                sessionManager.incrementDailyConfirmCount()
                _dailyStatus.value = status
                try { com.barath.gceshostel.utils.NotificationHelper.cancelFoodReminderNotification(appContext) } catch (_: Exception) {}
                status.plan_date?.let { date ->
                    viewModelScope.launch {
                        sessionManager.saveConfirmedPlan(date, bf, ln, dn)
                    }
                }
            }.onFailure { e ->
                onShowToast("Could not update meal status. Please try again.")
                _error.value = e.message
            }
            _planLoading.value = false
        }
    }

    fun updateWeeklyPlan(plan: WeeklyDietPlanRequest, onShowToast: (String) -> Unit, onSuccess: () -> Unit) {
        if (_planLoading.value) return
        val userId = currentUserId ?: return
        
        val localCount = uiState.value.weeklyUpdateCount
        if (localCount >= 5) {
            onShowToast("Weekly routine update limit reached. You can only update it 5 times a day.")
            return
        }

        val securePlan = plan.copy(userId = userId)
        _planLoading.value = true

        viewModelScope.launch {
            val result = smartFoodRepository.updateWeeklyPlan(securePlan)

            result.onSuccess {
                _weeklyPlan.value = securePlan
                sessionManager.incrementWeeklyConfirmCount()
                _planLoading.value = false
                onShowToast("Updated")
                onSuccess()
            }.onFailure { e ->
                onShowToast("Could not update weekly routine. Please try again.")
                _error.value = e.message
                _planLoading.value = false
            }
        }
    }
}
