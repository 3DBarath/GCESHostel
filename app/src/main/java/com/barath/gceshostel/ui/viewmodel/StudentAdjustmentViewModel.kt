package com.barath.gceshostel.ui.viewmodel

import com.barath.gceshostel.domain.model.AdmissionInput
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.domain.usecase.admin.ManageStudentUseCase
import com.barath.gceshostel.ui.util.InputValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudentAdjustmentUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,
    
    val regNoError: String? = null,
    val deptError: String? = null,
    val yearError: String? = null,
    val startRegError: String? = null,
    val endRegError: String? = null,
    val userRole: String = "NONE",
    val userGender: String = "MALE",
    val classInfo: String = ""
)

@HiltViewModel
class StudentAdjustmentViewModel @Inject constructor(
    private val manageStudentUseCase: ManageStudentUseCase,
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager
) : ViewModel() {

    init {
        viewModelScope.launch {
            sessionManager.getUser().collect { user ->
                if (user is com.barath.common.data.Student) {
                    _uiState.update { 
                        it.copy(
                            userRole = user.admin_level.name,
                            userGender = user.gender.name,
                            classInfo = "${user.dept} - ${user.year} Year"
                        ) 
                    }
                }
            }
        }
    }

    private val _uiState = MutableStateFlow(StudentAdjustmentUiState())
    val uiState: StateFlow<StudentAdjustmentUiState> = _uiState.asStateFlow()

    fun addSkeletonUser(regno: String, admission: AdmissionInput = AdmissionInput()) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(regNoError = null, error = null) }
        val validation = InputValidator.validateRegNo(regno)
        if (validation is InputValidator.ValidationResult.Invalid) {
            _uiState.update { it.copy(regNoError = validation.reason) }
            return
        }

        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            manageStudentUseCase.addSkeletonUser(regno, admission).fold(
                onSuccess = { message ->
                    _uiState.update { it.copy(isLoading = false, successMessage = message) }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message) }
                }
            )
        }
    }

    fun addBundleStudent(startReg: String, endReg: String, dept: String, year: Int, gender: String, admission: AdmissionInput = AdmissionInput()) {
        if (_uiState.value.isLoading) return
        _uiState.update {
            it.copy(
                startRegError = null,
                endRegError = null,
                deptError = null,
                yearError = null,
                error = null
            )
        }

        val startVal = InputValidator.validateRegNo(startReg)
        if (startVal is InputValidator.ValidationResult.Invalid) {
            _uiState.update { it.copy(startRegError = startVal.reason) }
            return
        }
        val endVal = InputValidator.validateRegNo(endReg)
        if (endVal is InputValidator.ValidationResult.Invalid) {
            _uiState.update { it.copy(endRegError = endVal.reason) }
            return
        }
        val deptVal = InputValidator.validateDept(dept)
        if (deptVal is InputValidator.ValidationResult.Invalid) {
            _uiState.update { it.copy(deptError = deptVal.reason) }
            return
        }
        val yearVal = InputValidator.validateYear(year)
        if (yearVal is InputValidator.ValidationResult.Invalid) {
            _uiState.update { it.copy(yearError = yearVal.reason) }
            return
        }

        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            manageStudentUseCase.addBundleUser(startReg, endReg, dept, year, gender, admission).fold(
                onSuccess = { message ->
                    _uiState.update { it.copy(isLoading = false, successMessage = message) }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message) }
                }
            )
        }
    }

    fun addSingleStudentWithDetails(regno: String, dept: String, year: Int, gender: String, admission: AdmissionInput = AdmissionInput()) {
        if (_uiState.value.isLoading) return
        _uiState.update {
            it.copy(
                regNoError = null,
                deptError = null,
                yearError = null,
                error = null
            )
        }

        val regValidation = InputValidator.validateRegNo(regno)
        if (regValidation is InputValidator.ValidationResult.Invalid) {
            _uiState.update { it.copy(regNoError = regValidation.reason) }
            return
        }

        val deptValidation = InputValidator.validateDept(dept)
        if (deptValidation is InputValidator.ValidationResult.Invalid) {
            _uiState.update { it.copy(deptError = deptValidation.reason) }
            return
        }

        val yearValidation = InputValidator.validateYear(year)
        if (yearValidation is InputValidator.ValidationResult.Invalid) {
            _uiState.update { it.copy(yearError = yearValidation.reason) }
            return
        }

        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            manageStudentUseCase.addSingleStudent(regno, dept, year, gender, admission).fold(
                onSuccess = { message ->
                    _uiState.update { it.copy(isLoading = false, successMessage = message) }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message) }
                }
            )
        }
    }
    
    fun removeStudent(regno: String) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            manageStudentUseCase.removeStudent(regno).fold(
                onSuccess = { message ->
                    _uiState.update { it.copy(isLoading = false, successMessage = message) }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message) }
                }
            )
        }
    }
    
    fun clearMessages() {
        _uiState.update { it.copy(error = null, successMessage = null) }
    }
}
