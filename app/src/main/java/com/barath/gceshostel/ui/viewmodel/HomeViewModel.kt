package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.barath.common.dto.DailyReviewStats
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.ReviewRepository
import com.barath.gceshostel.ui.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Refactored HomeViewModel using BaseViewModel pattern.
 * Fixes broken toast logic and uses UiState for review stats.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    sessionManager: SessionManager,
    private val reviewRepository: ReviewRepository
) : BaseViewModel<DailyReviewStats>() {

    val user = sessionManager.getUser()
        .stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), null)

    init {
        fetchDailyStats()
    }

    private fun fetchDailyStats() {
        launchWithState {
            val result = reviewRepository.getTodayReviewStats()
            result.getOrThrow() // Throws exception on failure, caught by BaseViewModel
        }
    }

    fun refresh() {
        fetchDailyStats()
    }
}