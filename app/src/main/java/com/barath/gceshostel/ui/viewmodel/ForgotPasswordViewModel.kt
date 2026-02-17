package com.barath.gceshostel.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.domain.repository.AuthRepository
import com.barath.gceshostel.ui.common.BaseViewModel
import com.barath.gceshostel.ui.common.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class ForgotPasswordFormState(
    val email: String = "",
    val emailError: String? = null
)

sealed class ForgotPasswordEvent {
    data class OnEmailChange(val email: String) : ForgotPasswordEvent()
    data object OnSubmit : ForgotPasswordEvent()
}

@HiltViewModel
class ForgotPasswordViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : BaseViewModel<String>() {

    private val _formState = MutableStateFlow(ForgotPasswordFormState())
    val formState = _formState.asStateFlow()

    fun onEvent(event: ForgotPasswordEvent) {
        when (event) {
            is ForgotPasswordEvent.OnEmailChange -> _formState.update {
                it.copy(email = event.email, emailError = null)
            }
            ForgotPasswordEvent.OnSubmit -> onSubmit()
        }
    }

    private fun onSubmit() {
        if (currentState() is UiState.Loading) return
        
        val currentForm = _formState.value
        
        // Basic email validation
        if (currentForm.email.isBlank()) {
            _formState.update { it.copy(emailError = "Email is required") }
            return
        }
        
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(currentForm.email).matches()) {
            _formState.update { it.copy(emailError = "Invalid email format") }
            return
        }

        viewModelScope.launch {
            setState(UiState.Loading)
            authRepository.forgotPassword(currentForm.email).fold(
                onSuccess = { message ->
                    showToast(message)
                    setState(UiState.Success(message))
                },
                onFailure = { throwable ->
                    val errorMessage = throwable.message ?: "Failed to send reset email"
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
