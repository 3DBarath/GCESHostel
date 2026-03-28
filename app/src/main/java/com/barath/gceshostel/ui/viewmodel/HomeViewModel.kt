package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.barath.common.dto.DailyReviewStats
import com.barath.gceshostel.domain.repository.ReviewRepository
import com.barath.gceshostel.domain.usecase.GetUserUseCase
import com.barath.gceshostel.ui.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    getUserUseCase: GetUserUseCase,
    private val reviewRepository: ReviewRepository
) : BaseViewModel<DailyReviewStats>() {

    val user = getUserUseCase()
        .stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), null)

    init {
        fetchDailyStats()
    }

    private fun fetchDailyStats() {
        launchWithState {
            val result = reviewRepository.getTodayReviewStats()
            result.getOrThrow()
        }
    }

    fun refresh() {
        fetchDailyStats()
    }
}