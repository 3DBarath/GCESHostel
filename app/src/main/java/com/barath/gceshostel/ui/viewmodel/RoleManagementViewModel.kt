package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.AdminLevel
import com.barath.common.data.Student
import com.barath.gceshostel.domain.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class RoleUiState {
    object Loading : RoleUiState()
    data class Success(val message: String) : RoleUiState()
    data class Error(val message: String) : RoleUiState()
    object Idle : RoleUiState()
}

sealed class RoleDialogState {
    object None : RoleDialogState()
    data class ConfirmRoleChange(val targetUser: Student, val newRole: AdminLevel) : RoleDialogState()
}

@HiltViewModel
class RoleManagementViewModel @Inject constructor(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<RoleUiState>(RoleUiState.Idle)
    val uiState: StateFlow<RoleUiState> = _uiState.asStateFlow()

    private val _dialogState = MutableStateFlow<RoleDialogState>(RoleDialogState.None)
    val dialogState: StateFlow<RoleDialogState> = _dialogState.asStateFlow()

    fun onRoleSelected(user: Student, newRole: AdminLevel) {

        if (user.admin_level == AdminLevel.fromString(newRole.name)) return
        
        _dialogState.value = RoleDialogState.ConfirmRoleChange(user, newRole)
    }

    fun dismissDialog() {
        _dialogState.value = RoleDialogState.None
    }

    fun confirmChange() {
        val currentState = _dialogState.value
        if (currentState is RoleDialogState.ConfirmRoleChange) {
            if (_uiState.value is RoleUiState.Loading) return
            val user = currentState.targetUser
            val newRole = currentState.newRole

            _uiState.value = RoleUiState.Loading
            viewModelScope.launch {
                adminRepository.updateUserRole(user.id, newRole).fold(
                    onSuccess = {
                        _uiState.value = RoleUiState.Success("Role updated for ${user.name}")
                        _dialogState.value = RoleDialogState.None
                    },
                    onFailure = { e ->
                        _uiState.value = RoleUiState.Error(e.message ?: "Failed to update role")
                        _dialogState.value = RoleDialogState.None
                    }
                )
            }
        }
    }

    fun resetUiState() {
        _uiState.value = RoleUiState.Idle
    }
}
