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
    val selectedStudents: Set<String> = emptySet(), // RegNos of selected students
    val classInfo: String = "",
    
    // Filters
    val filterDept: String? = null,
    val filterYear: Int? = null,
    val searchQuery: String = "",
    
    // UI Mode
    val userRole: String = "NONE", // User's admin level (HEAD, HEAD_DEPT, NONE, etc.)
    val userGender: String = "MALE", // User's gender from profile
    val isAdminMode: Boolean = false,
    val selectedTab: Int = 1, // 0: Add/Import, 1: Students
    val isSelectionMode: Boolean = false,
    
    // Loading/Error
    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,
    
    // Dialogs
    val showPromoteDialog: Boolean = false,
    val showBulkDeleteDialog: Boolean = false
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
                    // Determine user role from classInfo or infer from ability to manage
                    val userRole = determineUserRole(response.classInfo)
                    val isAdmin = userRole in listOf("HEAD", "HEAD_DEPT", "HEAD_HOSTEL", "MR")
                    val userGender = extractGenderFromClassInfo(response.classInfo)
                    
                    _uiState.value = _uiState.value.copy(
                        students = response.students,
                        classInfo = response.classInfo,
                        userRole = userRole,
                        userGender = userGender,
                        isAdminMode = isAdmin,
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
        if (_uiState.value.isLoading) return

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
        if (_uiState.value.isLoading) return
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
        if (_uiState.value.isLoading) return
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

    // Selection Management
    fun toggleStudentSelection(regno: String) {
        val currentSelection = _uiState.value.selectedStudents
        _uiState.value = _uiState.value.copy(
            selectedStudents = if (currentSelection.contains(regno)) {
                currentSelection - regno
            } else {
                currentSelection + regno
            },
            isSelectionMode = true
        )
    }

    fun selectAll() {
        _uiState.value = _uiState.value.copy(
            selectedStudents = _uiState.value.students.map { it.id }.toSet(),
            isSelectionMode = true
        )
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(
            selectedStudents = emptySet(),
            isSelectionMode = false
        )
    }

    // Bulk Operations
    fun promoteYear(headUserId: String, fromYear: Int, toYear: Int, dept: String? = null) {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            
            adminRepository.promoteStudents(headUserId, fromYear, toYear, dept).fold(
                onSuccess = { message ->
                    _uiState.value = _uiState.value.copy(
                        successMessage = message,
                        isLoading = false,
                        showPromoteDialog = false
                    )
                    // Reload with current filters
                    reloadWithCurrentFilters(headUserId)
                },
                onFailure = { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = exception.message ?: "Failed to promote students",
                        isLoading = false,
                        showPromoteDialog = false
                    )
                }
            )
        }
    }

    fun bulkDeleteByFilter(headUserId: String, year: Int? = null, dept: String? = null) {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            
            adminRepository.bulkDeleteStudents(headUserId, year, dept, null).fold(
                onSuccess = { message ->
                    _uiState.value = _uiState.value.copy(
                        successMessage = message,
                        isLoading = false,
                        showBulkDeleteDialog = false
                    )
                    // Reload with current filters
                    reloadWithCurrentFilters(headUserId)
                },
                onFailure = { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = exception.message ?: "Failed to delete students",
                        isLoading = false,
                        showBulkDeleteDialog = false
                    )
                }
            )
        }
    }

    fun deleteSelected(headUserId: String) {
        val selectedRegnos = _uiState.value.selectedStudents.toList()
        if (selectedRegnos.isEmpty()) return
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            
            adminRepository.bulkDeleteStudents(headUserId, null, null, selectedRegnos).fold(
                onSuccess = { message ->
                    _uiState.value = _uiState.value.copy(
                        successMessage = message,
                        isLoading = false,
                        selectedStudents = emptySet(),
                        isSelectionMode = false
                    )
                    // Reload with current filters
                    reloadWithCurrentFilters(headUserId)
                },
                onFailure = { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = exception.message ?: "Failed to delete selected students",
                        isLoading = false
                    )
                }
            )
        }
    }

    // Search and Filters
    fun setSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun setFilters(dept: String?, year: Int?) {
        _uiState.value = _uiState.value.copy(filterDept = dept, filterYear = year)
    }

    // Dialog Management
    fun showPromoteDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showPromoteDialog = show)
    }

    fun showBulkDeleteDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showBulkDeleteDialog = show)
    }

    fun setTab(tabIndex: Int) {
        _uiState.value = _uiState.value.copy(selectedTab = tabIndex)
    }

    // Helper function to determine user role
    private fun determineUserRole(classInfo: String): String {
        // If user can load students, they're at least HEAD_DEPT
        // For now, default to HEAD_DEPT as safe assumption
        // In production, this should come from a user profile API
        return "HEAD_DEPT"
    }

    // Helper function to extract gender from classInfo
    private fun extractGenderFromClassInfo(classInfo: String): String {
        // classInfo format: "CSE - 3rd Year - Male" or "viewing: CSE - Year 2"
        return if (classInfo.contains("Male", ignoreCase = true)) {
            "MALE"
        } else if (classInfo.contains("Female", ignoreCase = true)) {
            "FEMALE"
        } else {
            "MALE" // Default
        }
    }
}
