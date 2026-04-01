package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.ui.theme.ThemeManager
import com.barath.gceshostel.ui.theme.ThemeOverride
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val themeManager: ThemeManager,
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager
) : ViewModel() {

    val themeOverride: StateFlow<ThemeOverride> = themeManager.themeOverride

    private val _notificationsEnabled = MutableStateFlow(true)
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _mealRemindersEnabled = MutableStateFlow(true)
    val mealRemindersEnabled: StateFlow<Boolean> = _mealRemindersEnabled.asStateFlow()

    fun setThemeOverride(override: ThemeOverride) {
        themeManager.setOverride(override)
    }

    fun generateRandomTheme(baseColor: androidx.compose.ui.graphics.Color, isDark: Boolean) {
        themeManager.generateThemeFromColor(baseColor, isDark)
    }

    fun toggleNotifications(enabled: Boolean) {
        _notificationsEnabled.value = enabled
        // In the future, this would call FCM/WorkManager to toggle actual subscriptions
    }

    fun toggleMealReminders(enabled: Boolean) {
        _mealRemindersEnabled.value = enabled
    }
}
