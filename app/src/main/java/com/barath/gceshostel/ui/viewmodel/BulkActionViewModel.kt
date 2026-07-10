package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.DisableOption
import com.barath.gceshostel.domain.usecase.admin.BulkActionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BulkActionUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class BulkActionViewModel @Inject constructor(
    private val bulkActionUseCase: BulkActionUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(BulkActionUiState())
    val uiState: StateFlow<BulkActionUiState> = _uiState.asStateFlow()

    fun disableClass(
        dept: String,
        year: Int,
        enabled: Boolean,
        disableOption: DisableOption?,
        customDate: String?,
        reason: String?
    ) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            bulkActionUseCase.disableClass(dept, year, enabled, disableOption, customDate, reason).fold(
                onSuccess = { response ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            successMessage = response.message
                        ) 
                    }
                },
                onFailure = { e ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            error = e.message ?: "Failed to disable class"
                        ) 
                    }
                }
            )
        }
    }

    fun disableYear(
        year: Int,
        enabled: Boolean,
        disableOption: DisableOption?,
        customDate: String?,
        reason: String?
    ) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            bulkActionUseCase.disableYear(year, enabled, disableOption, customDate, reason).fold(
                onSuccess = { response ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            successMessage = response.message
                        ) 
                    }
                },
                onFailure = { e ->
                     _uiState.update { 
                        it.copy(
                            isLoading = false,
                            error = e.message ?: "Failed to disable year"
                        ) 
                    }
                }
            )
        }
    }
    
    fun updateSystemLock(isAppLocked: Boolean, lockMessage: String?) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            bulkActionUseCase.updateSystemLock(isAppLocked, lockMessage).fold(
                onSuccess = { response ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = "System lock updated successfully."
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = e.message ?: "Failed to update system lock"
                        )
                    }
                }
            )
        }
    }
    
    fun clearMessages() {
        _uiState.update { it.copy(error = null, successMessage = null) }
    }
}
