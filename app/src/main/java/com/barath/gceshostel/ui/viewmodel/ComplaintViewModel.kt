package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.ComplaintType
import com.barath.common.dto.ComplaintDTO
import com.barath.common.dto.CreateComplaintRequest
import com.barath.common.dto.UpdateComplaintStatusRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.domain.usecase.GetUserUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ComplaintViewModel @Inject constructor(
    private val apiService: ApiService,
    private val getUserUseCase: GetUserUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow<ComplaintUiState>(ComplaintUiState.Loading)
    val uiState: StateFlow<ComplaintUiState> = _uiState.asStateFlow()

    private val _userRoleData = MutableStateFlow<UserRoleData?>(null)
    val userRoleData = _userRoleData.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting = _isSubmitting.asStateFlow()

    private val _isUpdating = MutableStateFlow(false)
    val isUpdating = _isUpdating.asStateFlow()

    init {
        loadComplaints()
    }

    private suspend fun fetchUserRoleData(): UserRoleData? {
        if (_userRoleData.value != null) return _userRoleData.value
        return try {
            val user = requireNotNull(getUserUseCase().firstOrNull()) { "User not logged in" }
            val data = UserRoleData(
                canPost = user.permission.complaintCapabilities.sendLevel != ComplaintType.NONE,
                canView = user.permission.complaintCapabilities.receiveLevel.isNotEmpty(),
                receiveLevel = user.permission.complaintCapabilities.receiveLevel,
                sendLevel = user.permission.complaintCapabilities.sendLevel,
                isAdminOrMaintenance = user.permission.complaintCapabilities.receiveLevel.contains(ComplaintType.ALL)
            )
            _userRoleData.value = data
            data
        } catch (e: Exception) {
            null
        }
    }

    fun loadComplaints(filterType: ComplaintType? = null) {
        viewModelScope.launch {
            _uiState.value = ComplaintUiState.Loading
            try {
                val roleData = fetchUserRoleData()
                if (roleData == null) {
                    _uiState.value = ComplaintUiState.Error("Failed to verify user permissions")
                    return@launch
                }

                val list = if (roleData.isAdminOrMaintenance) {
                    apiService.getAllComplaints(filterType).complaints
                } else {
                    apiService.getMyComplaints().complaints
                }
                
                _uiState.value = ComplaintUiState.Success(list)
            } catch (e: Exception) {
                _uiState.value = ComplaintUiState.Error(e.message ?: "Failed to fetch complaints")
            }
        }
    }

    fun submitComplaint(type: ComplaintType, location: String?, description: String, onComplete: (Boolean, String) -> Unit) {
        if (_isSubmitting.value) return
        _isSubmitting.value = true
        viewModelScope.launch {
            try {
                val request = CreateComplaintRequest(type, description, location)
                val response = apiService.createComplaint(request)
                if (response.success) {
                    onComplete(true, response.message)
                    loadComplaints() // Refresh
                } else {
                    onComplete(false, response.message)
                }
            } catch (e: Exception) {
                onComplete(false, e.message ?: "Failed to submit complaint")
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun updateComplaintStatus(complaintId: Long, newStatus: String, remarks: String?, onComplete: (Boolean, String) -> Unit) {
        if (_isUpdating.value) return
        _isUpdating.value = true
        viewModelScope.launch {
            try {
                val request = UpdateComplaintStatusRequest(complaintId, newStatus, remarks)
                val response = apiService.updateComplaintStatus(request)
                if (response.success) {
                    onComplete(true, response.message)
                    loadComplaints() // Refresh
                } else {
                    onComplete(false, response.message)
                }
            } catch (e: Exception) {
                onComplete(false, e.message ?: "Failed to update complaint")
            } finally {
                _isUpdating.value = false
            }
        }
    }
}

data class UserRoleData(
    val canPost: Boolean,
    val canView: Boolean,
    val receiveLevel: List<ComplaintType>,
    val sendLevel: ComplaintType,
    val isAdminOrMaintenance: Boolean
)

sealed class ComplaintUiState {
    object Loading : ComplaintUiState()
    data class Success(val complaints: List<ComplaintDTO>) : ComplaintUiState()
    data class Error(val message: String) : ComplaintUiState()
}
