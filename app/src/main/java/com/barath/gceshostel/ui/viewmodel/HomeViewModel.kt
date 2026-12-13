package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.barath.common.dto.DailyReviewStats
import com.barath.common.dto.MenuResponse
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.MenuRepository
import com.barath.gceshostel.domain.repository.ReviewRepository
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import com.barath.gceshostel.domain.usecase.GetMenuForDayUseCase
import com.barath.gceshostel.domain.usecase.GetUserUseCase
import com.barath.gceshostel.ui.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    getUserUseCase: GetUserUseCase,
    private val reviewRepository: ReviewRepository,
    private val smartFoodRepository: SmartFoodRepository,
    private val menuRepository: MenuRepository,
    private val getMenuForDayUseCase: GetMenuForDayUseCase,
    private val sessionManager: SessionManager
) : BaseViewModel<DailyReviewStats>() {

    val user = getUserUseCase()
        .stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), null)

    private val _mealEligibility = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val mealEligibility: StateFlow<Map<String, Boolean>> = _mealEligibility.asStateFlow()

    private val _todayDishes = MutableStateFlow<Map<String, String>>(emptyMap())
    val todayDishes: StateFlow<Map<String, String>> = _todayDishes.asStateFlow()

    init {
        fetchDailyStats()
        loadMealEligibility()
        observeTodayMenu()
        refreshTodayMenu()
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

    private fun observeTodayMenu() {
        viewModelScope.launch {
            getMenuForDayUseCase(sessionManager.getTodayDayIST())
                .catch { /* keep existing menu state on cache error */ }
                .collect { responses ->
                    val mapped = mapResponsesToDishes(responses)
                    if (mapped.isNotEmpty()) {
                        _todayDishes.value = mapped
                    }
                }
        }
    }

    private fun refreshTodayMenu() {
        viewModelScope.launch {
            val weeklyResult = menuRepository.getWeeklyMenu()
            if (weeklyResult.isFailure && _todayDishes.value.isEmpty()) {
                menuRepository.getTodayMenu()
                    .onSuccess { responses ->
                        val mapped = mapResponsesToDishes(responses)
                        if (mapped.isNotEmpty()) {
                            _todayDishes.value = mapped
                        }
                    }
            }
        }
    }

    private fun mapResponsesToDishes(responses: List<MenuResponse>): Map<String, String> {
        return responses.mapNotNull { menu ->
            val combined = (menu.items + menu.specialItems)
                .flatMap { raw -> raw.split("\n") }
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.equals("Not Set", ignoreCase = true) }
                .distinct()
                .joinToString(", ")

            if (combined.isBlank()) null else menu.mealTime.name to combined
        }.toMap()
    }

    suspend fun reviewedToday(): Set<String> {
        val date = sessionManager.getTodayDateIST()
        return setOf("BREAKFAST", "LUNCH", "DINNER").filterTo(mutableSetOf()) {
            sessionManager.hasReviewed(it, date)
        }
    }

    fun refresh() {
        fetchDailyStats()
        loadMealEligibility()
        refreshTodayMenu()
    }
}
