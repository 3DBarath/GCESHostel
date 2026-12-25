package com.barath.gceshostel.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.Staff
import com.barath.common.data.User
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.cloud.ServerRegistry
import com.barath.gceshostel.data.cloud.safeApiCall
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.AdminRepository
import com.barath.gceshostel.domain.repository.MenuRepository
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import com.barath.gceshostel.domain.usecase.GetUserUseCase
import com.barath.gceshostel.ui.theme.ThemeManager
import com.barath.gceshostel.ui.theme.ThemeOverride
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileData(
    val user: User? = null,
    val loading: Boolean = true
)

@HiltViewModel
class ProfileViewmodel @Inject constructor(
    private val sessionManager: SessionManager,
    private val apiService: ApiService,
    private val serverRegistry: ServerRegistry,
    private val getUserUseCase: GetUserUseCase,
    private val smartFoodRepository: SmartFoodRepository,
    private val menuRepository: MenuRepository,
    private val adminRepository: AdminRepository,
    private val authRepository: com.barath.gceshostel.domain.repository.AuthRepository,
    private val themeManager: ThemeManager
) : ViewModel() {
    val userUiState: StateFlow<ProfileData> =
        getUserUseCase().map { ProfileData(it, loading = false) }
            .stateIn(
                viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = ProfileData()
            )

    val themeOverride: StateFlow<ThemeOverride> = themeManager.themeOverride

    private val _auditLogs = MutableStateFlow<List<com.barath.common.dto.AdminLogEntryDTO>>(emptyList())
    val auditLogs: StateFlow<List<com.barath.common.dto.AdminLogEntryDTO>> = _auditLogs.asStateFlow()

    private val _logsLoading = MutableStateFlow(false)
    val logsLoading: StateFlow<Boolean> = _logsLoading.asStateFlow()

    fun fetchAuditLogs() {
        viewModelScope.launch {
            _logsLoading.value = true
            authRepository.getMyAuditLogs()
                .onSuccess { logs ->
                    _auditLogs.value = logs
                }
                .onFailure {
                    _auditLogs.value = emptyList()
                }
            _logsLoading.value = false
        }
    }

    fun clearAuditLog(logId: Long) {
        viewModelScope.launch {
            authRepository.clearMyAuditLog(logId)
                .onSuccess {
                    _auditLogs.value = _auditLogs.value.filter { it.id != logId }
                }
        }
    }

    fun setThemeOverride(override: ThemeOverride) {
        themeManager.setOverride(override)
    }

    fun generateRandomTheme(baseColor: androidx.compose.ui.graphics.Color, isDark: Boolean) {
        themeManager.generateThemeFromColor(baseColor, isDark)
    }

    /** Outpass, signed in as this student. Null when no ticket could be made (offline, or signed out). */
    suspend fun outpassPortalUrl(): String? = signedInPortalUrl("outpass-sso")

    private suspend fun signedInPortalUrl(path: String): String? {
        val ticket = safeApiCall {
            val response = apiService.createSsoTicket()
            if (response.success && !response.data.isNullOrBlank()) {
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to create SSO ticket")
            }
        }.getOrNull() ?: return null
        val baseUrl = serverRegistry.getActiveUrl().trimEnd('/')
        return "$baseUrl/api/auth/$path?ticket=${Uri.encode(ticket)}"
    }

    suspend fun resolveMessReductionPortalUrl(user: User?): String {
        if (user != null) {
            signedInPortalUrl("messreduction-sso")?.let { return it }
            return if (user is Staff) {
                "https://messreduction.gces.net.in/staff-login"
            } else {
                "https://messreduction.gces.net.in/student-login"
            }
        }
        return "https://messreduction.gces.net.in/student-login"
    }

    fun onLogout() {
        viewModelScope.launch {
            authRepository.logout()
            com.barath.gceshostel.utils.NotificationHelper.unsubscribeFromTopic("announcements_all")


            smartFoodRepository.clearCache()
            menuRepository.clearCache()
            adminRepository.clearCache()

            sessionManager.logout()
        }
    }
}