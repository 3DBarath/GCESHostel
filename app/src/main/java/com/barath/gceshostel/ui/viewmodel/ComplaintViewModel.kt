package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.ComplaintType
import com.barath.common.dto.ComplaintDTO
import com.barath.common.dto.CreateComplaintRequest
import com.barath.common.dto.UpdateComplaintStatusRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.cloud.SseConnectionManager
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.usecase.GetUserUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val PAGE_SIZE = 20

@HiltViewModel
class ComplaintViewModel @Inject constructor(
    private val apiService: ApiService,
    private val getUserUseCase: GetUserUseCase,
    private val sseConnectionManager: SseConnectionManager,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow<ComplaintUiState>(ComplaintUiState.Loading)
    val uiState: StateFlow<ComplaintUiState> = _uiState.asStateFlow()

    private val _userRoleData = MutableStateFlow<UserRoleData?>(null)
    val userRoleData = _userRoleData.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting = _isSubmitting.asStateFlow()

    private val _isUpdating = MutableStateFlow(false)
    val isUpdating = _isUpdating.asStateFlow()

    // Pagination state
    private var currentPage = 0
    private var hasNextPage = false
    private var currentFilter: ComplaintType? = null
    private var allLoadedComplaints = mutableListOf<ComplaintDTO>()

    init {
        loadComplaints()
        // Listen for real-time SSE events to auto-refresh
        viewModelScope.launch {
            val token = sessionManager.getTokenSync() ?: return@launch
            sseConnectionManager.connect(token).collect { event ->
                if (event.name == "complaint") {
                    // New complaint event — refresh the list
                    loadComplaints(currentFilter)
                }
            }
        }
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
        currentPage = 0
        currentFilter = filterType
        allLoadedComplaints.clear()
        viewModelScope.launch {
            _uiState.value = ComplaintUiState.Loading
            try {
                val roleData = fetchUserRoleData()
                if (roleData == null) {
                    _uiState.value = ComplaintUiState.Error("Failed to verify user permissions")
                    return@launch
                }

                val response = if (roleData.isAdminOrMaintenance) {
                    apiService.getAllComplaints(filterType, currentPage, PAGE_SIZE)
                } else {
                    apiService.getMyComplaints(currentPage, PAGE_SIZE)
                }
                
                allLoadedComplaints.addAll(response.complaints)
                hasNextPage = response.hasNext
                currentPage++
                
                _uiState.value = ComplaintUiState.Success(
                    complaints = allLoadedComplaints.toList(),
                    hasMore = hasNextPage,
                    isLoadingMore = false
                )
            } catch (e: Exception) {
                _uiState.value = ComplaintUiState.Error(e.message ?: "Failed to fetch complaints")
            }
        }
    }

    fun loadMore() {
        if (!hasNextPage || _uiState.value is ComplaintUiState.Loading) return
        val currentState = _uiState.value as? ComplaintUiState.Success ?: return
        if (currentState.isLoadingMore) return

        _uiState.value = currentState.copy(isLoadingMore = true)
        viewModelScope.launch {
            try {
                val roleData = fetchUserRoleData() ?: return@launch
                val response = if (roleData.isAdminOrMaintenance) {
                    apiService.getAllComplaints(currentFilter, currentPage, PAGE_SIZE)
                } else {
                    apiService.getMyComplaints(currentPage, PAGE_SIZE)
                }
                
                allLoadedComplaints.addAll(response.complaints)
                hasNextPage = response.hasNext
                currentPage++
                
                _uiState.value = ComplaintUiState.Success(
                    complaints = allLoadedComplaints.toList(),
                    hasMore = hasNextPage,
                    isLoadingMore = false
                )
            } catch (e: Exception) {
                // Restore previous state on error
                _uiState.value = currentState.copy(isLoadingMore = false)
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
    data class Success(
        val complaints: List<ComplaintDTO>,
        val hasMore: Boolean = false,
        val isLoadingMore: Boolean = false
    ) : ComplaintUiState()
    data class Error(val message: String) : ComplaintUiState()
}
