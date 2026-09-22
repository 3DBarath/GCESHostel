package com.barath.gceshostel.ui.screen.status

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.DailyMessStatsDto
import com.barath.common.dto.SQLAttendance
import com.barath.common.dto.TokenStatsResponse
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import com.barath.gceshostel.domain.usecase.GetAttendanceUseCase
import com.barath.gceshostel.domain.usecase.GetTokenStatsUseCase
import com.barath.gceshostel.domain.usecase.GetTokenUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.barath.common.data.Student
import com.barath.common.data.AdminLevel
import com.barath.common.dto.TokenStatsItem
import javax.inject.Inject

import com.barath.common.dto.SQLToken

data class ClassSubscribersTarget(
    val tokenName: String,
    val classKey: String,
    val year: Int,
    val dept: String,
    val count: Long
)

data class ViewStatusUiState(
    val attendanceData: List<SQLAttendance> = emptyList(),
    val attendanceDate: String = "",
    val attendanceDayOfWeek: String = "",
    val attendanceLoading: Boolean = false,
    val attendanceError: String? = null,

    val countStats: DailyMessStatsDto? = null,
    val countLoading: Boolean = false,
    val countError: String? = null,
    val countDate: String? = null,

    val wastage: com.barath.common.dto.MessWastageDto? = null,
    val wastageLoading: Boolean = false,
    val wastageSaving: Boolean = false,

    val tokenStats: TokenStatsResponse? = null,
    val tokenLoading: Boolean = false,
    val tokenError: String? = null,
    val tokenDate: String? = null,

    val subscribers: Map<String, List<SQLToken>> = emptyMap(),
    val subscribersLoading: Set<String> = emptySet(),

    val selectedTab: Int = 0,
    val selectedTokenForBreakdown: TokenStatsItem? = null,
    val selectedClassForSubscribers: ClassSubscribersTarget? = null
)

@HiltViewModel
class ViewStatusViewModel @Inject constructor(
    private val getAttendanceUseCase: GetAttendanceUseCase,
    private val smartFoodRepository: SmartFoodRepository,
    private val sessionManager: SessionManager,
    private val getTokenStatsUseCase: GetTokenStatsUseCase,
    private val getTokenUseCase: GetTokenUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ViewStatusUiState())
    val uiState = _uiState.asStateFlow()

    val user = sessionManager.getUser().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )

    init {
        loadAttendanceData()
        loadCountStats()
        loadTokenStats()
    }

    fun loadAttendanceData(onToast: (String) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(attendanceLoading = true) }

            val result = getAttendanceUseCase()
            result.onSuccess { response ->
                _uiState.update {
                    it.copy(
                        attendanceData = response.attendanceData ?: emptyList(),
                        attendanceDate = response.date ?: "",
                        attendanceDayOfWeek = response.dayOfWeek ?: "",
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

    fun loadCountStats(date: String? = _uiState.value.countDate) {
        viewModelScope.launch {
            _uiState.update { it.copy(countLoading = true, countDate = date) }

            val result = if (date == null) {
                smartFoodRepository.getTomorrowStats()
            } else {
                smartFoodRepository.getFoodStatsForDate(date)
            }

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
                        countError = e.message ?: "No food stats available for selected date"
                    )
                }
            }
        }
    }

    fun loadWastage(date: String, onToast: (String) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(wastageLoading = true) }
            smartFoodRepository.getWastage(date)
                .onSuccess { dto ->
                    _uiState.update { it.copy(wastage = dto, wastageLoading = false) }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(wastageLoading = false) }
                    onToast(e.message ?: "Failed to load wastage data")
                }
        }
    }

    fun saveWastage(request: com.barath.common.dto.MessWastageRequest, onToast: (String) -> Unit = {}, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(wastageSaving = true) }
            smartFoodRepository.saveWastage(request)
                .onSuccess { dto ->
                    _uiState.update { it.copy(wastage = dto, wastageSaving = false) }
                    // Refresh the currently-viewed date so its chips update.
                    // Never jump the tab to the wastage date: it may have no
                    // snapshot (e.g. today), which would strand the tab on an error.
                    loadCountStats()
                    onToast("Saved for ${request.date}")
                    onDone()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(wastageSaving = false) }
                    onToast(e.message ?: "Failed to save")
                }
        }
    }

    fun loadTokenStats(date: String? = _uiState.value.tokenDate) {
        viewModelScope.launch {
            _uiState.update { 
                it.copy(
                    tokenLoading = true,
                    tokenDate = date,
                    subscribers = emptyMap()
                )
            }

            val result = getTokenStatsUseCase(date = date)
            result.onSuccess { stats ->
                _uiState.update { current ->
                    val updatedSelectedToken = current.selectedTokenForBreakdown?.let { currentSel ->
                        stats.stats.firstOrNull { it.tokenName == currentSel.tokenName } ?: currentSel
                    }
                    current.copy(
                        tokenStats = stats,
                        tokenLoading = false,
                        tokenError = null,
                        tokenDate = stats.date ?: current.tokenDate,
                        selectedTokenForBreakdown = updatedSelectedToken
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        tokenLoading = false,
                        tokenError = e.message
                    )
                }
            }
        }
    }

    fun selectTokenForBreakdown(token: TokenStatsItem?) {
        _uiState.update { it.copy(selectedTokenForBreakdown = token, selectedClassForSubscribers = null) }
    }

    fun selectClassForSubscribers(target: ClassSubscribersTarget?) {
        _uiState.update { it.copy(selectedClassForSubscribers = target) }
        if (target != null) {
            loadSubscribers(target.tokenName, target.year, target.dept)
        }
    }

    fun loadSubscribers(tokenName: String, year: Int, dept: String) {
        viewModelScope.launch {
            val currentUser = user.value ?: sessionManager.getUser().firstOrNull()
            val userGender = if (currentUser is Student && currentUser.admin_level != com.barath.common.data.AdminLevel.DEV_ADMIN && currentUser.admin_level != com.barath.common.data.AdminLevel.HEAD) {
                currentUser.gender.name
            } else {
                ""
            }
            val date = _uiState.value.tokenDate
            val key = "${tokenName}_${year}_${dept}_${userGender}_${date ?: ""}"
            if (_uiState.value.subscribers.containsKey(key)) return@launch // already loaded

            _uiState.update { it.copy(subscribersLoading = it.subscribersLoading + key) }
            val result = getTokenUseCase(
                year = year,
                dept = dept,
                gender = userGender,
                tokenName = tokenName,
                date = date
            )
            result.onSuccess { response ->
                val subscriberList = response.data ?: emptyList()
                _uiState.update {
                    it.copy(
                        subscribers = it.subscribers + (key to subscriberList),
                        subscribersLoading = it.subscribersLoading - key
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        subscribersLoading = it.subscribersLoading - key
                    )
                }
            }
        }
    }

    fun onTabChanged(tabIndex: Int) {
        _uiState.update { it.copy(selectedTab = tabIndex) }
    }

    fun refreshCurrentTab(onToast: (String) -> Unit = {}) {
        when (_uiState.value.selectedTab) {
            0 -> loadAttendanceData(onToast)
            1 -> loadCountStats()
            2 -> loadTokenStats()
        }
    }
}
