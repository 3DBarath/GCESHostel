package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.ManagedStudentDTO
import com.barath.gceshostel.data.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ManageUsersUiState(
    val students: List<ManagedStudentDTO> = emptyList(),
    val classInfo: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,
    val filterDept: String? = null,
    val filterYear: Int? = null
)

@HiltViewModel
class ManageUsersViewModel @Inject constructor(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ManageUsersUiState())
    val uiState: StateFlow<ManageUsersUiState> = _uiState.asStateFlow()

    fun loadStudents(headUserId: String, filterDept: String? = null, filterYear: Int? = null) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true, 
                error = null,
                filterDept = filterDept,
                filterYear = filterYear
            )
            
            adminRepository.getMyStudents(headUserId, filterDept, filterYear).fold(
                onSuccess = { response ->
                    _uiState.value = _uiState.value.copy(
                        students = response.students,
                        classInfo = response.classInfo,
                        isLoading = false
                    )
                },
                onFailure = { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = exception.message ?: "Failed to load students",
                        isLoading = false
                    )
                }
            )
        }
    }
    
    private fun reloadWithCurrentFilters(headUserId: String) {
        val currentFilters = _uiState.value
        loadStudents(headUserId, currentFilters.filterDept, currentFilters.filterYear)
    }

    fun addStudent(headUserId: String, regno: String) {
        if (regno.isBlank()) {
            _uiState.value = _uiState.value.copy(error = "RegNo cannot be empty")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            
            adminRepository.addSkeletonUser(headUserId, regno).fold(
                onSuccess = { message ->
                    _uiState.value = _uiState.value.copy(
                        successMessage = message,
                        isLoading = false
                    )
                    // Reload with current filters
                    reloadWithCurrentFilters(headUserId)
                },
                onFailure = { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = exception.message ?: "Failed to add student",
                        isLoading = false
                    )
                }
            )
        }
    }
    
    fun addBundleStudent(headUserId: String, startRegNo: String, endRegNo: String, dept: String, year: Int, gender: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            
            adminRepository.addBundleUser(headUserId, startRegNo, endRegNo, dept, year, gender).fold(
                onSuccess = { message ->
                    _uiState.value = _uiState.value.copy(
                        successMessage = message,
                        isLoading = false
                    )
                    // Reload with current filters
                    reloadWithCurrentFilters(headUserId)
                },
                onFailure = { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = exception.message ?: "Failed to bulk add students",
                        isLoading = false
                    )
                }
            )
        }
    }

    fun removeStudent(headUserId: String, regno: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            
            adminRepository.removeStudent(headUserId, regno).fold(
                onSuccess = { message ->
                    _uiState.value = _uiState.value.copy(
                        successMessage = message,
                        isLoading = false
                    )
                    // Reload with current filters
                    reloadWithCurrentFilters(headUserId)
                },
                onFailure = { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = exception.message ?: "Failed to remove student",
                        isLoading = false
                    )
                }
            )
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(error = null, successMessage = null)
    }
}
