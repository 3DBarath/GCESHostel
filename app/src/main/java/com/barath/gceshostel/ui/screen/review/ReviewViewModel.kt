package com.barath.gceshostel.ui.screen.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.ReviewRequest
import com.barath.common.dto.ReviewSummary
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.ReviewRepository
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.*
import javax.inject.Inject

private val IST = TimeZone.getTimeZone("Asia/Kolkata")

data class ReviewUiState(
    val userId: String = "",
    val isLoading: Boolean = false,
    val stats: ReviewSummary? = null,
    val submitSuccess: Boolean = false,
    val error: String? = null,
    val comment: String = "",
    val tags: Set<String> = emptySet(),
    val rating: Int = 0,
    val hasReviewed: Boolean = false,
    val isTimeValid: Boolean = true,
    val timeError: String? = null,
    val isEligible: Boolean = true,
    val eligibilityError: String? = null,
    val isCheckingEligibility: Boolean = true
)

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val reviewRepository: ReviewRepository,
    private val smartFoodRepository: SmartFoodRepository,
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

    private fun checkTimeValidity(mealTime: String): Boolean {
        val calendar = Calendar.getInstance(IST)
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        val currentMinutes = hour * 60 + minute

        val (minHour, minMinute) = when (mealTime.uppercase()) {
            "BREAKFAST" -> 7 to 30
            "LUNCH" -> 12 to 30
            "DINNER" -> 19 to 30
            else -> 0 to 0
        }

        val allowedMinutes = minHour * 60 + minMinute
        val isValid = currentMinutes >= allowedMinutes

        if (!isValid) {
            val timeString = String.format("%02d:%02d", minHour, minMinute)
            val period = if (minHour < 12) "AM" else "PM"
            _uiState.update {
                it.copy(
                    isTimeValid = false,
                    timeError = "${mealTime.lowercase().capitalize()} review opens at $timeString $period"
                )
            }
        } else {
            _uiState.update { it.copy(isTimeValid = true, timeError = null) }
        }
        return isValid
    }

    fun fetchStats(mealTime: String) {
        viewModelScope.launch {
            if (!checkTimeValidity(mealTime)) {
                _uiState.update { it.copy(isCheckingEligibility = false) }
                return@launch
            }

            val date = sessionManager.getTodayDateIST()
            val dayOfWeek = sessionManager.getTodayDayIST()

            // Refresh the user's weekly meal plan from the server before checking
            // eligibility so an opted-in meal is never reported as “Review Restricted”
            // just because the local copy is missing or stale.
            val userId = sessionManager.getUser().firstOrNull()?.id.orEmpty()
            if (userId.isNotBlank()) {
                smartFoodRepository.forceRefreshWeeklyPlan(userId)
            }

            val isEligible = sessionManager.isEligibleToReview(mealTime, date, dayOfWeek)
            if (!isEligible) {
                _uiState.update { 
                    it.copy(
                        isEligible = false, 
                        eligibilityError = "You are not registered or haven't opted-in for this meal.",
                        isCheckingEligibility = false
                    )
                }
                return@launch
            }

            val alreadyReviewed = sessionManager.hasReviewed(mealTime, date)

            // Atomically transition out of eligibility-checking into data-loading
            _uiState.update {
                it.copy(
                    isEligible = true,
                    eligibilityError = null,
                    isCheckingEligibility = false,
                    isLoading = true,
                    error = null,
                    hasReviewed = alreadyReviewed
                )
            }

            reviewRepository.getReviewStats(date, mealTime)
                .onSuccess { stats ->
                    _uiState.update { it.copy(isLoading = false, stats = stats) }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoading = false, stats = null) }
                }
        }
    }

    fun toggleTag(tag: String) {
        _uiState.update {
            val tags = if (tag in it.tags) it.tags - tag else it.tags + tag
            if (it.hasReviewed || it.isLoading || it.copy(tags = tags).feedback().length > 150) it
            else it.copy(tags = tags)
        }
    }

    fun updateRating(rating: Int) {
        if (!_uiState.value.hasReviewed) {
            _uiState.update { it.copy(rating = rating, tags = if (rating == it.rating) it.tags else emptySet()) }
        }
    }

    fun updateComment(comment: String) {
        if (!_uiState.value.hasReviewed) {
            _uiState.update { it.copy(comment = comment).takeIf { next -> next.feedback().length <= 150 } ?: it }
        }
    }

    fun submitReview(mealTime: String, onResult: (String) -> Unit) {
        if (_uiState.value.isLoading) return
        if (!checkTimeValidity(mealTime)) {
            onResult(_uiState.value.timeError ?: "Review not yet open")
            return
        }
        if (_uiState.value.hasReviewed) {
            onResult("You have already reviewed this meal today.")
            return
        }

        _uiState.update { it.copy(isLoading = true, error = null, submitSuccess = false) }
        viewModelScope.launch {
            val date = sessionManager.getTodayDateIST()
            val request = ReviewRequest(
                studentId = _uiState.value.userId,
                mealTime = mealTime,
                reviewDate = date,
                rating = _uiState.value.rating,
                comment = _uiState.value.feedback().takeIf { it.isNotBlank() }
            )

            reviewRepository.submitReview(request)
                .onSuccess { msg ->

                    sessionManager.setReviewed(mealTime, date)

                    _uiState.update { it.copy(isLoading = false, submitSuccess = true, hasReviewed = true) }
                    fetchStats(mealTime)
                    onResult(msg)
                }
                .onFailure { e ->

                    if ((e.message ?: "").contains("already reviewed", ignoreCase = true)) {
                        sessionManager.setReviewed(mealTime, date)
                        _uiState.update { it.copy(isLoading = false, hasReviewed = true) }
                    }
                    val errorMsg = e.message ?: "Submission Failed"
                    _uiState.update { it.copy(isLoading = false, error = errorMsg) }
                    onResult(errorMsg)
                }
        }
    }
}


internal fun ReviewUiState.feedback() =
    (tags.toList() + listOf(comment.trim()).filter { it.isNotBlank() }).joinToString(", ")
