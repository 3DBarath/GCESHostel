package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.barath.common.dto.DailyReviewStats
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.ReviewRepository
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import com.barath.gceshostel.domain.usecase.GetUserUseCase
import com.barath.gceshostel.ui.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    getUserUseCase: GetUserUseCase,
    private val reviewRepository: ReviewRepository,
    private val smartFoodRepository: SmartFoodRepository,
    private val sessionManager: SessionManager
) : BaseViewModel<DailyReviewStats>() {

    val user = getUserUseCase()
        .stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), null)

    private val _mealEligibility = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val mealEligibility: StateFlow<Map<String, Boolean>> = _mealEligibility.asStateFlow()

    init {
        fetchDailyStats()
        loadMealEligibility()
    }

    private fun fetchDailyStats() {
        launchWithState {
            val result = reviewRepository.getTodayReviewStats()
            result.getOrThrow()
        }
    }

    private fun loadMealEligibility() {
        viewModelScope.launch {
            // Ensure the local weekly plan is present/fresh before computing eligibility,
            // otherwise opted-in meals would show as “Review Restricted”.
            val userId = sessionManager.getUser().firstOrNull()?.id
            if (userId != null) {
                smartFoodRepository.forceRefreshWeeklyPlan(userId)
            }
            _mealEligibility.value = sessionManager.getMealEligibility(
                sessionManager.getTodayDateIST(),
                sessionManager.getTodayDayIST()
            )
        }
    }

    fun refresh() {
        fetchDailyStats()
        loadMealEligibility()
    }
}
