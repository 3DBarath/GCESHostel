package com.barath.gceshostel.ui.viewmodel

import com.barath.gceshostel.domain.repository.AdminRepository
import com.barath.gceshostel.ui.common.BaseViewModel
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.util.InputValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@HiltViewModel
class TransferAdminViewModel @Inject constructor(
    private val adminRepository: AdminRepository
) : BaseViewModel<String>() {

    private val _targetIdError = MutableStateFlow<String?>(null)
    val targetIdError: StateFlow<String?> = _targetIdError.asStateFlow()

    fun transferAdminAccess(targetUserId: String, confirmation: String) {
        if (currentState() is UiState.Loading) return

        val validation = InputValidator.validateRegNo(targetUserId)
        if (validation is InputValidator.ValidationResult.Invalid) {
            _targetIdError.value = validation.reason
            return
        }
        _targetIdError.value = null

        launchWithState {
            adminRepository.transferAdminAccess(targetUserId, confirmation).getOrThrow()
        }
    }

    fun clearTargetIdError() {
        _targetIdError.value = null
    }
}
