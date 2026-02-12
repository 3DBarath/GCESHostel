package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.Screen
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.data.usecase.GetUserUseCase
import com.barath.gceshostel.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val sessionManager: SessionManager,
    private val getUserUseCase: GetUserUseCase,
    private val authRepository: AuthRepository
) : ViewModel() {
    val startDestination = sessionManager.isLogged().map {
        if (it) Screen.Home.route else Screen.Login.route
    }.stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), null)

    val user = getUserUseCase().stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), null)

    val isUserEnabled = sessionManager.isUserEnabled()
        .stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), true)

    val disabledUntil = sessionManager.getDisabledUntil()
        .stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), null)

    val disableReason = sessionManager.getDisableReason()
        .stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), null)

    init {
        syncFcmToken()
        checkDisableStatus()
    }

    private fun checkDisableStatus() {
        viewModelScope.launch {
            val isEnabled = sessionManager.isUserEnabled().firstOrNull() ?: true
            if (!isEnabled) {
                val untilString = sessionManager.getDisabledUntil().firstOrNull()
                if (untilString != null) {
                    try {
                        val until = java.time.LocalDateTime.parse(untilString)
                        if (java.time.LocalDateTime.now().isAfter(until)) {
                            // Time passed, refresh profile to get latest status (which should be enabled if backend job ran)
                            authRepository.getProfile()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            } else {
                // Also good to sync periodically? For now, just on start if disabled.
                // Or maybe we should always sync on start to catch "Remote Disable"
                authRepository.getProfile()
            }
        }
    }

    private fun syncFcmToken() {
        com.google.firebase.messaging.FirebaseMessaging.getInstance().token.addOnSuccessListener { token: String ->
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                val userId = sessionManager.getUserId()
                if (userId != null) {
                    authRepository.syncFcmToken(userId, token)
                        .onSuccess {
                            android.util.Log.d("MainViewModel", "Token synced on startup")
                        }
                        .onFailure { e ->
                            android.util.Log.e("MainViewModel", "Failed to sync token on startup", e)
                        }
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            sessionManager.clearTokens()
        }
    }
}