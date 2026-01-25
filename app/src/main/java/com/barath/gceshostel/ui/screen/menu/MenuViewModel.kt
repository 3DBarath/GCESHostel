package com.barath.gceshostel.ui.screen.menu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.Menu
import com.barath.gceshostel.data.usecase.GetMenuUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MenuUiState(
    val isLoading: Boolean = false,
    val weeklyMenu: List<Menu> = emptyList(),
    val error: String? = null
)

@HiltViewModel
class MenuViewModel @Inject constructor(
    private val getMenuUseCase: GetMenuUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(MenuUiState())
    val uiState = _uiState.asStateFlow()

    init {
        fetchMenu()
    }

    fun fetchMenu() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            getMenuUseCase().onSuccess { menuResponse ->
                if (menuResponse.success) {
                    _uiState.value =
                        _uiState.value.copy(weeklyMenu = menuResponse.menuData ?: emptyList(), isLoading = false)
                } else {
                    _uiState.value = _uiState.value.copy(error = menuResponse.message, isLoading = false)
                }
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(error = e.message, isLoading = false)
            }
        }
    }
}