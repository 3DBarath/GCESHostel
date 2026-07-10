package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.AdminLevel
import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.StudentDetailsDTO
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostel.domain.usecase.admin.GetStudentDetailsUseCase
import com.barath.gceshostel.domain.usecase.admin.UpdateStudentUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudentDetailUiState(
    val selectedStudent: StudentDetailsDTO? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,
    val userRole: String = "NONE"
)

@HiltViewModel
class StudentDetailViewModel @Inject constructor(
    private val getStudentDetailsUseCase: GetStudentDetailsUseCase,
    private val updateStudentUseCase: UpdateStudentUseCase,
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager
) : ViewModel() {

    init {
        viewModelScope.launch {
            sessionManager.getUser().collect { user ->
                if (user is com.barath.common.data.Student) {
                    _uiState.update { it.copy(userRole = user.admin_level.name) }
                }
            }
        }
    }

    private val _uiState = MutableStateFlow(StudentDetailUiState())
    val uiState: StateFlow<StudentDetailUiState> = _uiState.asStateFlow()

    fun loadStudentDetails(studentId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            getStudentDetailsUseCase(studentId).fold(
                onSuccess = { details ->
                    _uiState.update { 
                        it.copy(
                            selectedStudent = details,
                            isLoading = false
                        ) 
                    }
                },
                onFailure = { e ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            error = e.message ?: "Failed to load student details"
                        ) 
                    }
                }
            )
        }
    }

    fun updateStudent(targetId: String, newYear: Int, newDept: String, newGender: String) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            updateStudentUseCase.updateStudent(targetId, newYear, newDept, newGender).fold(
                onSuccess = { message ->
                    _uiState.update { it.copy(isLoading = false, successMessage = message) }
                    loadStudentDetails(targetId)
                },
                onFailure = { e ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false, 
                            error = e.message ?: "Failed to update student"
                        ) 
                    }
                }
            )
        }
    }

    fun updateUserRole(userId: String, newRole: AdminLevel) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            updateStudentUseCase.updateUserRole(userId, newRole).fold(
                onSuccess = {
                     _uiState.update { it.copy(isLoading = false, successMessage = "User role updated successfully.") }
                     loadStudentDetails(userId)
                },
                onFailure = { e ->
                    _uiState.update { 
                        it.copy(isLoading = false, error = e.message ?: "Failed to update role") 
                    }
                }
            )
        }
    }

    fun updateStudentAttendance(studentId: String, attendance: Boolean) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            updateStudentUseCase.updateStudentAttendance(studentId, attendance).fold(
                onSuccess = { message ->
                    _uiState.update { it.copy(isLoading = false, successMessage = message) }
                    loadStudentDetails(studentId)
                },
                onFailure = { e ->
                    _uiState.update { 
                        it.copy(isLoading = false, error = e.message ?: "Failed to update attendance") 
                    }
                }
            )
        }
    }

    fun updateStudentWeeklyPlan(studentId: String, weeklyPlan: WeeklyDietPlanRequest) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            updateStudentUseCase.updateStudentWeeklyPlan(studentId, weeklyPlan).fold(
                onSuccess = { message ->
                    _uiState.update { it.copy(isLoading = false, successMessage = message) }
                    loadStudentDetails(studentId)
                },
                onFailure = { e ->
                    _uiState.update { 
                        it.copy(isLoading = false, error = e.message ?: "Failed to update weekly plan") 
                    }
                }
            )
        }
    }

    fun updateStudentNextDayMeals(studentId: String, nextDayMeals: DailyStatusRequest) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            updateStudentUseCase.updateStudentNextDayMeals(studentId, nextDayMeals).fold(
                onSuccess = { message ->
                    _uiState.update { it.copy(isLoading = false, successMessage = message) }
                    loadStudentDetails(studentId)
                },
                onFailure = { e ->
                    _uiState.update { 
                        it.copy(isLoading = false, error = e.message ?: "Failed to update tomorrow's plan") 
                    }
                }
            )
        }
    }

    fun toggleUserStatus(
        userId: String,
        enabled: Boolean,
        disableOption: com.barath.common.dto.DisableOption?,
        customDate: String?,
        reason: String?
    ) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            updateStudentUseCase.toggleUserStatus(userId, enabled, disableOption, customDate, reason).fold(
                onSuccess = { response: com.barath.common.dto.ToggleUserStatusResponse ->
                    _uiState.update { it.copy(isLoading = false, successMessage = response.message) }
                    loadStudentDetails(userId)
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message ?: "Failed to update user status") }
                }
            )
        }
    }
    
    fun clearMessages() {
        _uiState.update { it.copy(error = null, successMessage = null) }
    }
}
