package com.barath.gceshostel.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.ReviewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    sessionManager: SessionManager,
    private val reviewRepository: ReviewRepository
) : ViewModel() {
    val user = sessionManager.getUser().stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), null)

    private val _reviewStats = kotlinx.coroutines.flow.MutableStateFlow<com.barath.common.dto.DailyReviewStats?>(null)
    val reviewStats = _reviewStats.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        fetchDailyStats()
    }

    private fun fetchDailyStats() {
        viewModelScope.launch {
            reviewRepository.getTodayReviewStats()
                .onSuccess { stats ->
                    onShowToast("Loaded stasts")
                    _reviewStats.value = stats
                }
                .onFailure { exception ->
                    onShowToast("Failed ${exception.message.toString()}")
                    _reviewStats.value = null
                }
        }
    }

    private fun onShowToast(t: Any) {
        Log.d("Tag", t as String)
    }

}