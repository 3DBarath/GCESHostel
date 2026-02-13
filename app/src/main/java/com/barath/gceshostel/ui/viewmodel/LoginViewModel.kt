package com.barath.gceshostel.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.data.usecase.LoginUseCase
import com.barath.gceshostel.domain.repository.AdminRepository
import com.barath.gceshostel.domain.repository.MenuRepository
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import com.barath.gceshostel.ui.common.BaseViewModel
import com.barath.gceshostel.ui.util.InputValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class LoginFormState(
    val rollNo: String = "",
    val password: String = ""
)

sealed class LoginEvent {
    data class OnRollnoChange(val rollNo: String) : LoginEvent()
    data class OnPasswordChange(val password: String) : LoginEvent()
    data object OnLogin : LoginEvent()
}

sealed class LoginResult {
    data object Success : LoginResult()
    data class OnboardingRequired(val token: String) : LoginResult()
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager,
    private val smartFoodRepository: SmartFoodRepository,
    private val menuRepository: MenuRepository,
    private val adminRepository: AdminRepository
) : BaseViewModel<LoginResult>() {

    // Form state separate from UiState (form inputs don't need loading/error states)
    private val _formState = MutableStateFlow(LoginFormState())
    val formState = _formState.asStateFlow()

    fun onEvent(event: LoginEvent) {
        when (event) {
            LoginEvent.OnLogin -> onLoginClick()
            is LoginEvent.OnPasswordChange -> _formState.value = _formState.value.copy(password = event.password)
            is LoginEvent.OnRollnoChange -> _formState.value = _formState.value.copy(rollNo = event.rollNo)
        }
    }

    private fun onLoginClick() {
        if (currentState() is com.barath.gceshostel.ui.common.UiState.Loading) return
        val currentForm = _formState.value

        // Validation
        if (InputValidator.validateRegNo(currentForm.rollNo) is InputValidator.ValidationResult.Invalid) {
            val result = InputValidator.validateRegNo(currentForm.rollNo) as InputValidator.ValidationResult.Invalid
            showToast(result.reason)
            return
        }
        if (InputValidator.validatePassword(currentForm.password) is InputValidator.ValidationResult.Invalid) {
            val result =
                InputValidator.validatePassword(currentForm.password) as InputValidator.ValidationResult.Invalid
            showToast(result.reason)
            return
        }

        // Fetch FCM Token and perform login
        viewModelScope.launch {
            setState(com.barath.gceshostel.ui.common.UiState.Loading)

            var fcmToken: String? = null
            try {
                com.google.firebase.messaging.FirebaseMessaging.getInstance().token
                    .addOnSuccessListener { token ->
                        fcmToken = token
                        performLogin(fcmToken)
                    }
                    .addOnFailureListener {
                        performLogin(null)
                    }
            } catch (e: Exception) {
                performLogin(null)
            }
        }
    }

    private fun performLogin(fcmToken: String?) {
        viewModelScope.launch {
            try {
                val form = _formState.value
                val result = loginUseCase(form.rollNo, form.password, fcmToken)

                when (result) {
                    is com.barath.gceshostel.data.usecase.LoginUseCaseResult.Success -> {
                        // Ensure all caches are clear before entering app
                        smartFoodRepository.clearCache()
                        menuRepository.clearCache()
                        adminRepository.clearCache()

                        showToast("Login Successful")
                        com.barath.gceshostel.utils.NotificationHelper.subscribeToTopic("announcements_all")
                        setState(com.barath.gceshostel.ui.common.UiState.Success(LoginResult.Success))
                    }

                    is com.barath.gceshostel.data.usecase.LoginUseCaseResult.OnboardingRequired -> {
                        showToast("Please complete your profile")
                        sessionManager.saveOnboardingToken(result.token)

                        setState(com.barath.gceshostel.ui.common.UiState.Success(LoginResult.OnboardingRequired(result.token))) // Token still passed but navigation uses stored one or empty
                    }

                    is com.barath.gceshostel.data.usecase.LoginUseCaseResult.Error -> {
                        setState(
                            com.barath.gceshostel.ui.common.UiState.Error(
                                message = result.message,
                                throwable = Exception(result.message)
                            )
                        )
                        showToast(result.message)
                    }
                }
            } catch (e: Exception) {
                setState(
                    com.barath.gceshostel.ui.common.UiState.Error(
                        message = e.message ?: "An error occurred",
                        throwable = e
                    )
                )
                showToast(e.message ?: "An error occurred")
            }
        }
    }

    fun resetState() {
        setState(com.barath.gceshostel.ui.common.UiState.Idle)
    }
}