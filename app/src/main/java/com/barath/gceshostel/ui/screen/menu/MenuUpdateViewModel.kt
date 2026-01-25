package com.barath.gceshostel.ui.screen.menu


import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.Menu
import com.barath.gceshostel.data.usecase.GetMenuUseCase
import com.barath.gceshostel.data.usecase.UpdateMenuUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MenuUpdateUiState(
    val menuList: List<Menu> = emptyList(),
    val availableTokens: List<String> = listOf("egg", "chicken"),
    val isLoading: Boolean = false
)

@HiltViewModel
class MenuUpdateViewModel @Inject constructor(
    private val getMenuUseCase: GetMenuUseCase,
    private val updateMenuUseCase: UpdateMenuUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(MenuUpdateUiState())
    val uiState = _uiState.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            getMenuUseCase().onSuccess { menuResponse ->
                if (menuResponse.success) {
                    _uiState.update { it.copy(menuList = menuResponse.menuData ?: emptyList(), isLoading = false) }
                } else {

                }
            }
        }
    }

    fun onMenuCellChange(mealIndex: Int, day: String, newValue: String) {
        val currentList = _uiState.value.menuList.toMutableList()
        val mealToUpdate = currentList[mealIndex]

        val updatedMeal = when (day) {
            "MONDAY" -> mealToUpdate.copy(monday = newValue)
            "TUESDAY" -> mealToUpdate.copy(tuesday = newValue)
            "WEDNESDAY" -> mealToUpdate.copy(wednesday = newValue)
            "THURSDAY" -> mealToUpdate.copy(thursday = newValue)
            "FRIDAY" -> mealToUpdate.copy(friday = newValue)
            "SATURDAY" -> mealToUpdate.copy(saturday = newValue)
            "SUNDAY" -> mealToUpdate.copy(sunday = newValue)
            else -> mealToUpdate
        }
        currentList[mealIndex] = updatedMeal
        _uiState.update { it.copy(menuList = currentList) }
    }

    fun saveChanges() {
        viewModelScope.launch {
            _uiState.value.menuList.forEach { menu ->
                updateMenuUseCase(menu)
            }
        }
    }
}