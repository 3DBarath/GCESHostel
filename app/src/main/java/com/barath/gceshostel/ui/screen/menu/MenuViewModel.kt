package com.barath.gceshostel.ui.screen.menu

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.MenuResponse
import com.barath.common.dto.MessageResponse
import com.barath.common.dto.WeeklyMenuDto
import com.barath.common.dto.WeeklyMenuUpdateRequest
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.MenuRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MenuUiState(
    val isLoading: Boolean = false,
    val menus: List<MenuResponse> = emptyList(), // For displaying today/tomorrow
    val weeklyMenu: List<WeeklyMenuDto> = emptyList(), // For Admin editing
    val error: String? = null,
    val canEdit: Boolean = false,
    val userId: String = ""
)

@HiltViewModel
class MenuViewModel @Inject constructor(
    private val repository: MenuRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(MenuUiState())
    val uiState = _uiState.asStateFlow()

    init {
        observeUser()
        fetchTodayMenu()
        fetchWeeklyMenu()
    }

    private fun observeUser() {
        viewModelScope.launch {
            sessionManager.getUser().collectLatest { user ->
                if (user != null) {
                    val canEdit = user.permission.menuPermission.canEdit
                    _uiState.update { it.copy(userId = user.id, canEdit = canEdit) }
                } else {
                    _uiState.update { it.copy(userId = "", canEdit = false) }
                }
            }
        }
    }

    fun fetchTodayMenu() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val result = repository.getTodayMenu()
            result.onSuccess { menus ->
                _uiState.update { it.copy(menus = menus, isLoading = false) }
            }.onFailure { e ->
                _uiState.update { it.copy(error = e.message, isLoading = false) }
            }
        }
    }

    fun fetchWeeklyMenu() {
        viewModelScope.launch {
            val result = repository.getWeeklyMenu()
            result.onSuccess { weekly ->
                Log.d("Weekly Menu", weekly.toString())
                _uiState.update { it.copy(weeklyMenu = weekly) }
            }.onFailure { exception ->
                Log.d("Weekly Menu Error", exception.message.toString())
            }
        }
    }

    fun updateWeeklyMenu(weeklyDtos: List<WeeklyMenuDto>, onResult: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            val request = WeeklyMenuUpdateRequest(
                userId = _uiState.value.userId,
                updates = weeklyDtos
            )

            val result = repository.updateWeeklyMenu(request)
            result.onSuccess { _: MessageResponse ->
                fetchWeeklyMenu()
                fetchTodayMenu()
                _uiState.update { it.copy(isLoading = false) }
                onResult("Menu Updated Successfully")
            }.onFailure { e ->
                _uiState.update { it.copy(error = e.message, isLoading = false) }
                onResult(e.message ?: "Failed to update menu")
            }
        }
    }
}
