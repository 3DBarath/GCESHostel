package com.barath.gceshostel.ui.screen.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.ReviewRequest
import com.barath.common.dto.ReviewSummary
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.ReviewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

data class ReviewUiState(
    val userId: String = "",
    val isLoading: Boolean = false,
    val stats: ReviewSummary? = null,
    val submitSuccess: Boolean = false,
    val error: String? = null,
    val comment: String = "",
    val rating: Int = 0 // 0 means not selected
)

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val reviewRepository: ReviewRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewUiState())
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionManager.getUser().collect { user ->
                _uiState.update { it.copy(userId = user?.id ?: "") }
            }
        }
    }

    private fun getTodayDate(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun fetchStats(mealTime: String) {
        viewModelScope.launch {
            val date = getTodayDate()
            _uiState.update { it.copy(isLoading = true, error = null) }
            reviewRepository.getReviewStats(date, mealTime)
                .onSuccess { stats ->
                    _uiState.update { it.copy(isLoading = false, stats = stats) }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoading = false, stats = null) }
                }
        }
    }

    fun updateRating(rating: Int) {
        _uiState.update { it.copy(rating = rating) }
    }

    fun updateComment(comment: String) {
        _uiState.update { it.copy(comment = comment) }
    }

    fun submitReview(mealTime: String, onResult: (String) -> Unit) {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, submitSuccess = false) }
            val request = ReviewRequest(
                studentId = _uiState.value.userId,
                mealTime = mealTime, // e.g., "LUNCH"
                reviewDate = getTodayDate(),
                rating = _uiState.value.rating,
                comment = _uiState.value.comment.takeIf { it.isNotBlank() }
            )

            reviewRepository.submitReview(request)
                .onSuccess { msg ->
                    _uiState.update { it.copy(isLoading = false, submitSuccess = true) }
                    fetchStats(mealTime) // Refresh stats
                    onResult(msg)
                }
                .onFailure { e ->
                    val errorMsg = e.message ?: "Submission Failed"
                    _uiState.update { it.copy(isLoading = false, error = errorMsg) }
                    onResult(errorMsg)
                }
        }
    }
}
