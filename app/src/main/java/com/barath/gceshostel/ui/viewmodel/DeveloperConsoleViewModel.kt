package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.domain.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class DeveloperConsoleUiState {
    object Idle : DeveloperConsoleUiState()
    object Loading : DeveloperConsoleUiState()
    data class Success(val message: String) : DeveloperConsoleUiState()
    data class Error(val message: String) : DeveloperConsoleUiState()
}

@HiltViewModel
class DeveloperConsoleViewModel @Inject constructor(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<DeveloperConsoleUiState>(DeveloperConsoleUiState.Idle)
    val uiState: StateFlow<DeveloperConsoleUiState> = _uiState

    fun updateAppMinVersion(minVersion: String) {
        viewModelScope.launch {
            _uiState.value = DeveloperConsoleUiState.Loading
            val result = adminRepository.updateAppMinVersion(minVersion)
            if (result.isSuccess) {
                _uiState.value = DeveloperConsoleUiState.Success("Successfully updated minimum version to $minVersion on server")
            } else {
                _uiState.value = DeveloperConsoleUiState.Error(result.exceptionOrNull()?.message ?: "Unknown error")
            }
        }
    }
    
    fun resetState() {
        _uiState.value = DeveloperConsoleUiState.Idle
    }
}
