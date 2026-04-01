package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.ui.theme.ThemeManager
import com.barath.gceshostel.ui.theme.ThemeOverride
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val themeManager: ThemeManager,
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager,
    private val getUserUseCase: com.barath.gceshostel.domain.usecase.GetUserUseCase
) : ViewModel() {

    val userState: kotlinx.coroutines.flow.StateFlow<com.barath.common.data.User?> = getUserUseCase()
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000), null)

    val themeOverride: StateFlow<ThemeOverride> = themeManager.themeOverride

    fun setThemeOverride(override: ThemeOverride) {
        themeManager.setOverride(override)
    }

    fun generateRandomTheme(baseColor: androidx.compose.ui.graphics.Color, isDark: Boolean) {
        themeManager.generateThemeFromColor(baseColor, isDark)
    }
}
