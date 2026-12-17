package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.barath.common.dto.OnboardingRequest
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.AuthRepository
import com.barath.gceshostel.ui.common.BaseViewModel
import com.barath.gceshostel.ui.common.UiState
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

sealed class OnboardingResult {
    data object Success : OnboardingResult()
}

data class OnboardingFormState(
    val name: String = "",
    val initial: String = "",
    val gender: String? = null,
    /** False for staff: the hostel office set their gender when it added them. */
    val askGender: Boolean = true,
    val email: String = "",
    val phone: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessionManager: SessionManager
) : BaseViewModel<OnboardingResult>() {

    private val _formState = MutableStateFlow(OnboardingFormState())
    val formState: StateFlow<OnboardingFormState> = _formState.asStateFlow()

    init {
        // Ask the server what this account fills in. If it cannot say (an older server or no
        // network), the form keeps asking everything, as before.
        viewModelScope.launch {
            val token = sessionManager.getOnboardingToken() ?: return@launch
            authRepository.onboardingForm(token).onSuccess { form ->
                _formState.update { s ->
                    s.copy(
                        askGender = form.askGender,
                        email = s.email.ifBlank { form.email.orEmpty() },
                        phone = s.phone.ifBlank { form.phoneNumber.orEmpty() }
                    )
                }
            }
        }
    }

    fun onFormEvent(update: (OnboardingFormState) -> OnboardingFormState) {
        _formState.update(update)
    }

    fun submitOnboarding() {
        val state = _formState.value
        if (state.name.isBlank()) {
            _formState.update { it.copy(errorMessage = "Please enter your name") }
            return
        }
        if (state.askGender && state.gender == null) {
            _formState.update { it.copy(errorMessage = "Please select your gender") }
            return
        }
        if (state.email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(state.email).matches()) {
            _formState.update { it.copy(errorMessage = "Please enter a valid email address") }
            return
        }
        val phone = normalizePhone(state.phone)
        if (phone == null) {
            _formState.update { it.copy(errorMessage = "Please enter a valid 10-digit mobile number") }
            return
        }
        if (state.password.length < 6) {
            _formState.update { it.copy(errorMessage = "Password must be at least 6 characters") }
            return
        }
        if (state.password != state.confirmPassword) {
            _formState.update { it.copy(errorMessage = "Passwords do not match") }
            return
        }
        _formState.update { it.copy(errorMessage = null) }

        if (_formState.value.isLoading) return
        _formState.update { it.copy(isLoading = true) }

        viewModelScope.launch {
            try {
                val token = sessionManager.getOnboardingToken()
                if (token == null) {
                    setState(UiState.Error("Session expired. Please login again.", null))
                    _formState.update { it.copy(isLoading = false) }
                    return@launch
                }

                val cleanedName = state.name.replace(".", "")
                val cleanedInitial = state.initial.replace(".", "")
                val finalName = "$cleanedName $cleanedInitial".replace(Regex("\\s+"), " ").trim().uppercase()

                val request = OnboardingRequest(
                    name = finalName,
                    gender = if (state.askGender) state.gender.orEmpty() else "",
                    email = state.email,
                    phoneNumber = phone,
                    newPassword = state.password,
                    confirmPassword = state.password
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
                }
            } catch (e: Exception) {
                setState(UiState.Error(e.message ?: "Unknown error", e))
            } finally {
                _formState.update { it.copy(isLoading = false) }
            }
        }
    }

    companion object {
        private val MOBILE = Regex("^[6-9][0-9]{9}$")

        /** Same rule as the server: 10 digits starting 6-9, an optional +91 or 0 in front. */
        fun normalizePhone(raw: String): String? {
            var digits = raw.replace(Regex("[\\s().-]"), "").removePrefix("+")
            if (digits.length == 12 && digits.startsWith("91")) digits = digits.substring(2)
            if (digits.length == 11 && digits.startsWith("0")) digits = digits.substring(1)
            return digits.takeIf { MOBILE.matches(it) }
        }
    }
}
