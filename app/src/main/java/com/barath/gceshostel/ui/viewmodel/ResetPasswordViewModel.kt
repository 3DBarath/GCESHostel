package com.barath.gceshostel.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.domain.repository.AuthRepository
import com.barath.gceshostel.ui.common.BaseViewModel
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.util.InputValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class ResetPasswordFormState(
    val token: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val tokenError: String? = null,
    val newPasswordError: String? = null,
    val confirmPasswordError: String? = null
)

sealed class ResetPasswordEvent {
    data class OnTokenChange(val token: String) : ResetPasswordEvent()
    data class OnNewPasswordChange(val password: String) : ResetPasswordEvent()
    data class OnConfirmPasswordChange(val password: String) : ResetPasswordEvent()
    data object OnSubmit : ResetPasswordEvent()
}

@HiltViewModel
class ResetPasswordViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : BaseViewModel<String>() {

    private val _formState = MutableStateFlow(ResetPasswordFormState())
    val formState = _formState.asStateFlow()

    fun onEvent(event: ResetPasswordEvent) {
        when (event) {
            is ResetPasswordEvent.OnTokenChange -> _formState.update {
                it.copy(token = event.token, tokenError = null)
            }
            is ResetPasswordEvent.OnNewPasswordChange -> _formState.update {
                it.copy(newPassword = event.password, newPasswordError = null)
            }
            is ResetPasswordEvent.OnConfirmPasswordChange -> _formState.update {
                it.copy(confirmPassword = event.password, confirmPasswordError = null)
            }
            ResetPasswordEvent.OnSubmit -> onSubmit()
        }
    }

    fun setToken(token: String) {
        _formState.update { it.copy(token = token) }
    }

    private fun onSubmit() {
        if (currentState() is UiState.Loading) return
        
        val currentForm = _formState.value
        var hasError = false
        var newState = currentForm.copy(
            tokenError = null,
            newPasswordError = null,
            confirmPasswordError = null
        )
        
        // Validate token (6-character OTP)
        if (currentForm.token.isBlank()) {
            newState = newState.copy(tokenError = "OTP is required")
            hasError = true
        } else if (currentForm.token.length != 6 || !currentForm.token.all { it.isLetterOrDigit() }) {
            newState = newState.copy(tokenError = "OTP must be exactly 6 characters")
            hasError = true
        }
        
        // Validate password
        val passValidation = InputValidator.validatePassword(currentForm.newPassword)
        if (passValidation is InputValidator.ValidationResult.Invalid) {
            newState = newState.copy(newPasswordError = passValidation.reason)
            hasError = true
        }
        
        // Validate confirm password
        if (currentForm.confirmPassword != currentForm.newPassword) {
            newState = newState.copy(confirmPasswordError = "Passwords do not match")
            hasError = true
        }
        
        _formState.value = newState
        if (hasError) return

        setState(UiState.Loading)
        viewModelScope.launch {
            authRepository.resetPassword(currentForm.token, currentForm.newPassword).fold(
                onSuccess = { message ->
                    showToast(message)
                    setState(UiState.Success(message))
                },
                onFailure = { throwable ->
                    val errorMessage = throwable.message ?: "Failed to reset password"
                    showToast(errorMessage)
                    setState(UiState.Error(message = errorMessage, throwable = throwable))
                }
            )
        }
    }

    fun resetState() {
        setState(UiState.Idle)
    }
}
