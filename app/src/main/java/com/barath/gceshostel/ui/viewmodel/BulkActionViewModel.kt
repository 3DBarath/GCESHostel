package com.barath.gceshostel.ui.viewmodel

import com.barath.common.dto.DisableOption
import com.barath.gceshostel.domain.usecase.admin.BulkActionUseCase
import com.barath.gceshostel.ui.common.BaseViewModel
import com.barath.gceshostel.ui.common.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class BulkActionViewModel @Inject constructor(
    private val bulkActionUseCase: BulkActionUseCase
) : BaseViewModel<String>() {

    fun disableClass(
        dept: String,
        year: Int,
        enabled: Boolean,
        disableOption: DisableOption?,
        customDate: String?,
        reason: String?
    ) {
        if (currentState() is UiState.Loading) return
        launchWithState {
            bulkActionUseCase.disableClass(dept, year, enabled, disableOption, customDate, reason).getOrThrow().message
        }
    }

    fun disableYear(
        year: Int,
        enabled: Boolean,
        disableOption: DisableOption?,
        customDate: String?,
        reason: String?
    ) {
        if (currentState() is UiState.Loading) return
        launchWithState {
            bulkActionUseCase.disableYear(year, enabled, disableOption, customDate, reason).getOrThrow().message
        }
    }
    
    fun updateSystemLock(isAppLocked: Boolean, lockMessage: String?) {
        if (currentState() is UiState.Loading) return
        launchWithState {
            bulkActionUseCase.updateSystemLock(isAppLocked, lockMessage).getOrThrow()
            "System lock updated successfully."
        }
    }
}
