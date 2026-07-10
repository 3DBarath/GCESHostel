package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.domain.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TransferAdminUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val targetIdError: String? = null,
    val transferSuccess: Boolean = false
)

@HiltViewModel
class TransferAdminViewModel @Inject constructor(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TransferAdminUiState())
    val uiState: StateFlow<TransferAdminUiState> = _uiState

    fun transferAdminAccess(targetUserId: String, confirmation: String) {
        if (_uiState.value.isLoading) return
        val validation = com.barath.gceshostel.ui.util.InputValidator.validateRegNo(targetUserId)
        if (validation is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) {
            _uiState.value = _uiState.value.copy(targetIdError = validation.reason)
            return
        }

        _uiState.value = _uiState.value.copy(isLoading = true, error = null, targetIdError = null)
        viewModelScope.launch {
            adminRepository.transferAdminAccess(targetUserId, confirmation)
                .onSuccess { message ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        transferSuccess = true,
                        error = null
                    )
                }
                .onFailure { exception ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = exception.message ?: "Transfer failed"
                    )
                }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
