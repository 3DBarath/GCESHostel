package com.barath.gceshostel.ui.screen.menu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.MealType
import com.barath.common.dto.MenuRequest
import com.barath.common.dto.MenuResponse
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.MenuRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class MenuUiState(
    val isLoading: Boolean = false,
    val menus: List<MenuResponse> = emptyList(),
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
    }

    private fun observeUser() {
        viewModelScope.launch {
            sessionManager.getUser().collectLatest { user ->
                if (user != null) {
                    val canEdit = user.permission.menuPermission.canEdit
                    _uiState.value = _uiState.value.copy(
                        userId = user.id,
                        canEdit = canEdit
                    )
                } else {
                     _uiState.value = _uiState.value.copy(
                        userId = "",
                        canEdit = false
                    )
                }
            }
        }
    }

    fun fetchTodayMenu() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val result = repository.getTodayMenu()
            result.onSuccess { menus ->
                _uiState.value = _uiState.value.copy(menus = menus, isLoading = false)
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(error = e.message, isLoading = false)
            }
        }
    }

    fun fetchMenuForDate(date: LocalDate) {
         viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val result = repository.getMenuForDate(date.toString())
            result.onSuccess { menus ->
                _uiState.value = _uiState.value.copy(menus = menus, isLoading = false)
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(error = e.message, isLoading = false)
            }
        }
    }

    fun createMenu(date: LocalDate, mealType: MealType, items: List<String>, specialItems: List<String>) {
        viewModelScope.launch {
            // Optimistic update or just loading
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            val request = MenuRequest(
                userId = _uiState.value.userId,
                date = date.toString(),
                mealType = mealType,
                items = items,
                specialItems = specialItems
            )
            
            val result = repository.createMenu(request)
            result.onSuccess {
                // Refresh menu for that date
                fetchMenuForDate(date) 
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(error = e.message, isLoading = false)
            }
        }
    }
}
