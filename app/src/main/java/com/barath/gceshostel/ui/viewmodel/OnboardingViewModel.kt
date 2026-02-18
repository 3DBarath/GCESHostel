package com.barath.gceshostel.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.OnboardingRequest
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.AuthRepository
import com.barath.gceshostel.ui.common.BaseViewModel
import com.barath.gceshostel.ui.common.UiState
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

sealed class OnboardingResult {
    data object Success : OnboardingResult()
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessionManager: SessionManager
) : BaseViewModel<OnboardingResult>() {

    var name by mutableStateOf("")
    var gender by mutableStateOf<String?>(null)
    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var confirmPassword by mutableStateOf("")
    var isLoading by mutableStateOf(false)
    var errorMessage by mutableStateOf<String?>(null)

    fun submitOnboarding() {
        if (name.isBlank()) {
            errorMessage = "Please enter your name"
            return
        }
        if (gender == null) {
            errorMessage = "Please select your gender"
            return
        }
        if (email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            errorMessage = "Please enter a valid email address"
            return
        }
        if (password.length < 6) {
            errorMessage = "Password must be at least 6 characters"
            return
        }
        if (password != confirmPassword) {
            errorMessage = "Passwords do not match"
            return
        }
        errorMessage = null

        viewModelScope.launch {
            isLoading = true
            try {
                val token = sessionManager.getOnboardingToken()
                if (token == null) {
                    setState(UiState.Error("Session expired. Please login again.", null))
                    isLoading = false
                    return@launch
                }

                val request = OnboardingRequest(
                    name = name,
                    gender = gender!!,
                    email = email,
                    newPassword = password,
                    confirmPassword = password
                )

                val result = authRepository.completeOnboarding(token, request)

                result.onSuccess { (user, _) ->
                    try {
                        val fcmToken = FirebaseMessaging.getInstance().token.await()
                        authRepository.syncFcmToken(user.id, fcmToken)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                    setState(UiState.Success(OnboardingResult.Success))
                }.onFailure { e ->
                    setState(UiState.Error(e.message ?: "Onboarding failed", e))
                    errorMessage = e.message
                }
            } catch (e: Exception) {
                setState(UiState.Error(e.message ?: "Unknown error", e))
                errorMessage = e.message
            } finally {
                isLoading = false
            }
        }
    }
}