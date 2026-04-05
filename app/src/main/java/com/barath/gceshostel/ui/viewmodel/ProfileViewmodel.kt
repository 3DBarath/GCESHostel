package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.User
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
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileData(
    val user: User? = null,
    val loading: Boolean = true
)

@HiltViewModel
class ProfileViewmodel @Inject constructor(
    private val sessionManager: SessionManager,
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

    fun setThemeOverride(override: ThemeOverride) {
        themeManager.setOverride(override)
    }

    fun generateRandomTheme(baseColor: androidx.compose.ui.graphics.Color, isDark: Boolean) {
        themeManager.generateThemeFromColor(baseColor, isDark)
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