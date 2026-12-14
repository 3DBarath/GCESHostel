package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.Screen
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.AuthRepository
import com.barath.gceshostel.domain.usecase.GetUserUseCase
import com.barath.gceshostel.ui.theme.ThemeManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val sessionManager: SessionManager,
    private val getUserUseCase: GetUserUseCase,
    private val authRepository: AuthRepository,
    private val themeManager: ThemeManager,
    private val roomRepository: com.barath.gceshostel.data.repository.RoomRepository,
    private val contactRepository: com.barath.gceshostel.data.repository.StudentContactRepository,
    private val apiService: com.barath.gceshostel.data.cloud.ApiService,
    private val serverRegistry: com.barath.gceshostel.data.cloud.ServerRegistry
) : ViewModel() {
    /**
     * The signed-in address of a staff website for a staff notification: "open_mess_reduction"
     * or "open_outpass". Uses a one-time single sign-on ticket, so the person lands signed in
     * as themselves. Null when no ticket could be made (offline, or signed out).
     */
    suspend fun staffPortalUrl(screen: String): String? {
        val path = when (screen) {
            STAFF_OPEN_MESS_REDUCTION -> "messreduction-sso"
            STAFF_OPEN_OUTPASS -> "outpass-sso"
            else -> return null
        }
        val ticket = com.barath.gceshostel.data.cloud.safeApiCall {
            val r = apiService.createSsoTicket()
            if (r.success && !r.data.isNullOrBlank()) r.data!! else throw Exception(r.message ?: "No sign-in ticket")
        }.getOrNull() ?: return null
        return serverRegistry.getActiveUrl().trimEnd('/') + "/api/auth/$path?ticket=" + android.net.Uri.encode(ticket)
    }

    companion object {
        const val STAFF_OPEN_MESS_REDUCTION = "open_mess_reduction"
        const val STAFF_OPEN_OUTPASS = "open_outpass"
    }

    /** True while the server requires this student's mobile number; checked before the room. */
    val phoneRequired = sessionManager.isPhoneRequired()
        .stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), false)

    /** True while the server requires this student's room number; persisted, so it holds across restarts. */
    val roomUpdateRequired = sessionManager.isRoomUpdateRequired()
        .stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), false)

    val systemStatus = sessionManager.isAppLocked().map { isLocked ->
        if (isLocked) {
            val msg = sessionManager.getAppLockMessage().firstOrNull()
            com.barath.common.dto.SystemStatusResponse(isAppLocked = true, lockMessage = msg)
        } else {
            null
        }
    }.stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), null)

    private val _isMaintenanceTime = MutableStateFlow(false)
    val isMaintenanceTime =
        _isMaintenanceTime.stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), false)

    val themeOverride = themeManager.themeOverride

    val isSessionExpired = sessionManager.isSessionExpired()
        .stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), false)

    val startDestination = kotlinx.coroutines.flow.combine(
        sessionManager.isLogged(),
        sessionManager.isSessionExpired()
    ) { isLoggedIn, isExpired ->
        when {
            isExpired -> Screen.SessionExpired.route
            isLoggedIn -> Screen.Home.route
            else -> Screen.Login.route
        }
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

    /**
     * Called once from MainApp's LaunchedEffect to avoid blocking initial composition.
     */
    fun initialize() {
        syncFcmToken()
        refreshUserStatus()
    }


    fun refreshUserStatus() {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastRefreshTime < 10000) {
            return
        }
        lastRefreshTime = currentTime
        checkDisableStatus()
    }

    private fun checkDisableStatus() {
        viewModelScope.launch {
            _isRefreshing.value = true

            val isMaintenance = com.barath.gceshostel.ui.util.TimeUtil.isMaintenanceTime()
            _isMaintenanceTime.value = isMaintenance

            if (isMaintenance) {
                _isRefreshing.value = false
                return@launch
            }

            authRepository.getSystemStatus()
                .onSuccess { status ->
                    sessionManager.updateAppLockStatus(status.isAppLocked, status.lockMessage ?: "")
                }
                .onFailure {
                    // Ignore failure, we'll just use the default home screen
                }

            authRepository.getProfile()
                .onFailure {
                    // Ignore failure
                }
            // Ask the server whether a room number is needed (after a promotion, a new
            // admission or a correction request). Staff get a refusal, which changes nothing.
            if (sessionManager.getUserId() != null) {
                contactRepository.status()
                roomRepository.status()
            }
            _isRefreshing.value = false
        }
    }

    private fun syncFcmToken() {
        runCatching {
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
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            sessionManager.logout()  // sets IS_LOGGED=false → startDestination flips to Login
        }
    }
}