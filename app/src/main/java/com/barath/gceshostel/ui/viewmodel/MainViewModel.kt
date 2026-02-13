package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.Screen
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.data.usecase.GetUserUseCase
import com.barath.gceshostel.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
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

    private var lastRefreshTime = 0L
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing = _isRefreshing.stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), false)

    init {
        syncFcmToken()
        refreshUserStatus()
    }


    fun refreshUserStatus() {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastRefreshTime < 10000) { // 10 seconds cooldown
            return
        }
        lastRefreshTime = currentTime
        checkDisableStatus()
    }

    private fun checkDisableStatus() {
        viewModelScope.launch {
            _isRefreshing.value = true
            // Always sync profile on startup to ensure local state matches server
            // This handles manual re-enables, timezone differences, and expiration
            authRepository.getProfile()
                .onFailure {
                    // If call fails (e.g. no internet), we fall back to local data logic
                    // The local flows (isUserEnabled, disabledUntil) will still drive the UI
                }
            _isRefreshing.value = false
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