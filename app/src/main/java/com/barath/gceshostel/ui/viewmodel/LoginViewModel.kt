package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.common.Resource
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.data.usecase.LoginUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val rollNo: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val message: String? = null,
    val isLogged: Boolean? = null
)

sealed class LoginEvent {
    data class onRollnoChange(val rollNo: String) : LoginEvent()
    data class onPasswordChange(val password: String) : LoginEvent()
    data class showToast(val message: String) : LoginEvent()
    data object onLogin : LoginEvent()
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val sessionManager: SessionManager
) : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state = _state.asStateFlow()

    fun onEvent(event: LoginEvent) {
        when (event) {
            LoginEvent.onLogin -> onLoginClick()
            is LoginEvent.onPasswordChange -> _state.update { it.copy(password = event.password) }
            is LoginEvent.onRollnoChange -> _state.update { it.copy(rollNo = event.rollNo) }
            is LoginEvent.showToast -> onShowToast(event.message)
        }
    }

    fun onShowToast(message: String) {
        viewModelScope.launch {
            _state.update { it.copy(message = message) }
            delay(1500)
            _state.update { it.copy(message = null) }
        }
    }

    fun onLoginClick() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null) }
            val result = loginUseCase(_state.value.rollNo, _state.value.password)

            when (result) {
                is Resource.Failure<*> -> {
                    onShowToast(message = result.message.toString())
                    _state.update { it.copy(isLoading = false) }
                }

                is Resource.Success<*> -> {
                    onShowToast(message = "Successfully Logged in")
                    _state.update { it.copy(isLoading = false, isLogged = true) }
                }

                is Resource.Loading -> {}
            }
        }
    }
}