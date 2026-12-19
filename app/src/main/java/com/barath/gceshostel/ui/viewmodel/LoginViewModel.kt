package com.barath.gceshostel.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.usecase.ClearCachesUseCase
import com.barath.gceshostel.domain.usecase.LoginUseCase
import com.barath.gceshostel.domain.usecase.LoginUseCaseResult
import com.barath.gceshostel.ui.common.BaseViewModel
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.util.InputValidator
import com.barath.gceshostel.utils.NotificationHelper
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@Immutable
data class LoginFormState(
    val registerNo: String = "",
    val password: String = "",
    val registerNoError: String? = null,
    val passwordError: String? = null,
    val isStaffMode: Boolean = false
)

sealed class LoginEvent {
    data class OnRegisterNoChange(val registerNo: String) : LoginEvent()
    data class OnPasswordChange(val password: String) : LoginEvent()
    data object OnLogin : LoginEvent()
    data class ToggleLoginMode(val isStaff: Boolean) : LoginEvent()
}

sealed class LoginResult {
    data object Success : LoginResult()
    data class OnboardingRequired(val token: String) : LoginResult()
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val clearCachesUseCase: ClearCachesUseCase,
    private val sessionManager: SessionManager
) : BaseViewModel<LoginResult>() {

    private val _formState = MutableStateFlow(LoginFormState())
    val formState = _formState.asStateFlow()

    fun onEvent(event: LoginEvent) {
        when (event) {
            LoginEvent.OnLogin -> onLoginClick()
            is LoginEvent.OnPasswordChange -> _formState.update {
                it.copy(
                    password = event.password,
                    passwordError = null
                )
            }

            is LoginEvent.OnRegisterNoChange -> _formState.update {
                it.copy(
                    registerNo = event.registerNo,
                    registerNoError = null
                )
            }

            is LoginEvent.ToggleLoginMode -> _formState.update {
                it.copy(
                    isStaffMode = event.isStaff,
                    registerNo = if (event.isStaff) it.registerNo else it.registerNo.filter { char -> char.isDigit() },
                    registerNoError = null,
                    passwordError = null
                )
            }
        }
    }

    private fun onLoginClick() {
        if (currentState() is UiState.Loading) return
        val currentForm = _formState.value

        var hasError = false
        var newState = currentForm.copy(registerNoError = null, passwordError = null)

        val identifierValidation = if (currentForm.isStaffMode) {
            if (currentForm.registerNo.isBlank()) InputValidator.ValidationResult.Invalid("User ID cannot be empty")
            else InputValidator.ValidationResult.Valid
        } else {
            InputValidator.validateLoginIdentifier(currentForm.registerNo)
        }

        if (identifierValidation is InputValidator.ValidationResult.Invalid) {
            newState = newState.copy(registerNoError = identifierValidation.reason)
            hasError = true
        }

        // Initial sign-in may use a short counselling number. Onboarding and
        // password resets still enforce the full new-password policy.
        val passValidation = if (!currentForm.isStaffMode && currentForm.password.isNotBlank()
            && currentForm.password == currentForm.registerNo.trim()) InputValidator.ValidationResult.Valid
            else InputValidator.validatePassword(currentForm.password)
        if (passValidation is InputValidator.ValidationResult.Invalid) {
            newState = newState.copy(passwordError = passValidation.reason)
            hasError = true
        }

        _formState.value = newState
        if (hasError) return

        setState(UiState.Loading)
        viewModelScope.launch {
            val fcmToken = try {
                FirebaseMessaging.getInstance().token.await()
            } catch (e: Exception) {
                null
            }
            performLogin(fcmToken)
        }
    }

    private fun performLogin(fcmToken: String?) {
        viewModelScope.launch {
            try {
                val form = _formState.value
                when (val result = loginUseCase(form.registerNo, form.password, fcmToken)) {
                    is LoginUseCaseResult.Success -> {
                        clearCachesUseCase()

                        showToast("Login Successful")
                        NotificationHelper.subscribeToTopic("announcements_all")
                        setState(UiState.Success(LoginResult.Success))
                    }

                    is LoginUseCaseResult.OnboardingRequired -> {
                        showToast("Please complete your profile")
                        sessionManager.saveOnboardingToken(result.token)

                        setState(UiState.Success(LoginResult.OnboardingRequired(result.token)))
                    }

                    is LoginUseCaseResult.Error -> {
                        setState(
                            UiState.Error(
                                message = result.message,
                                throwable = Exception(result.message)
                            )
                        )
                        showToast(result.message)
                    }
                }
            } catch (e: Exception) {
                setState(
                    UiState.Error(
                        message = e.message ?: "An error occurred",
                        throwable = e
                    )
                )
                showToast(e.message ?: "An error occurred")
            }
        }
    }

    fun resetState() {
        setState(UiState.Idle)
    }
}