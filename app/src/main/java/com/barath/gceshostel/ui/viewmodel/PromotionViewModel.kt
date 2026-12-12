package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.YearCountDTO
import com.barath.gceshostel.domain.usecase.admin.PromoteStudentsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PromotionUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,
    
    val studentCounts: List<YearCountDTO> = emptyList(),
    val totalStudentCount: Int = 0,
    val countScope: String = "",
    
    val showPromoteDialog: Boolean = false,
    val showCascadePromoteDialog: Boolean = false,
    val showDeleteFinalYearDialog: Boolean = false
)

@HiltViewModel
class PromotionViewModel @Inject constructor(
    private val promoteStudentsUseCase: PromoteStudentsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(PromotionUiState())
    val uiState: StateFlow<PromotionUiState> = _uiState.asStateFlow()

    fun loadStudentCounts(dept: String? = null) {
        viewModelScope.launch {
            promoteStudentsUseCase.getStudentCounts(dept).fold(
                onSuccess = { response ->
                    _uiState.update { 
                        it.copy(
                            studentCounts = response.counts,
                            totalStudentCount = response.totalCount,
                            countScope = response.scope
                        ) 
                    }
                },
                onFailure = { e ->
                    // Typically specific errors on loading counts might not need a full screen error, 
                    // but we can log or show toast if needed.
                    _uiState.update { it.copy(error = e.message) }
                }
            )
        }
    }

    fun promoteYear(fromYear: Int, toYear: Int, dept: String? = null) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            promoteStudentsUseCase.promoteStudents(fromYear, toYear, dept).fold(
                onSuccess = { message ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            successMessage = message,
                            showPromoteDialog = false
                        ) 
                    }
                    loadStudentCounts(dept)
                },
                onFailure = { e ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            error = e.message,
                            showPromoteDialog = false
                        )
                    }
                }
            )
        }
    }

    fun promoteCascade(dept: String? = null, confirmation: String, academicYear: String? = null, lastDay: String? = null) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            promoteStudentsUseCase.promoteCascade(dept, confirmation, academicYear, lastDay).fold(
                onSuccess = { message ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            successMessage = message,
                            showCascadePromoteDialog = false
                        )
                    }
                    loadStudentCounts(dept)
                },
                onFailure = { e ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            error = e.message ?: "Failed to cascade promote",
                            showCascadePromoteDialog = false
                        ) 
                    }
                }
            )
        }
    }

    fun deleteFinalYear(dept: String? = null, confirmation: String, lastDay: String? = null) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            promoteStudentsUseCase.deleteFinalYearStudents(dept, confirmation, lastDay).fold(
                onSuccess = { message ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            successMessage = message,
                            showDeleteFinalYearDialog = false
                        )
                    }
                    loadStudentCounts(dept)
                },
                onFailure = { e ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            error = e.message ?: "Failed to delete final year students",
                            showDeleteFinalYearDialog = false
                        ) 
                    }
                }
            )
        }
    }

    fun showPromoteDialog(show: Boolean) {
        _uiState.update { it.copy(showPromoteDialog = show) }
    }

    fun toggleCascadePromoteDialog(show: Boolean) {
        _uiState.update { it.copy(showCascadePromoteDialog = show) }
    }

    fun toggleDeleteFinalYearDialog(show: Boolean) {
        _uiState.update { it.copy(showDeleteFinalYearDialog = show) }
    }
    
    fun clearMessages() {
        _uiState.update { it.copy(error = null, successMessage = null) }
    }
}
