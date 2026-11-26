package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.ComplaintType
import com.barath.common.data.Staff
import com.barath.common.dto.ComplaintDTO
import com.barath.common.dto.ComplaintPagedResponse
import com.barath.common.dto.CreateComplaintRequest
import com.barath.common.dto.UpdateComplaintStatusRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.cloud.SseEventHub
import com.barath.gceshostel.domain.usecase.GetUserUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val PAGE_SIZE = 20

enum class ComplaintTab {
    MY_COMPLAINTS,
    PEER_FEED
}

@HiltViewModel
class ComplaintViewModel @Inject constructor(
    private val apiService: ApiService,
    private val getUserUseCase: GetUserUseCase,
    private val sseEventHub: SseEventHub
) : ViewModel() {

    private val _uiState = MutableStateFlow<ComplaintUiState>(ComplaintUiState.Loading)
    val uiState: StateFlow<ComplaintUiState> = _uiState.asStateFlow()

    private val _userRoleData = MutableStateFlow<UserRoleData?>(null)
    val userRoleData = _userRoleData.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting = _isSubmitting.asStateFlow()

    private val _isUpdating = MutableStateFlow(false)
    val isUpdating = _isUpdating.asStateFlow()

    private val _selectedTab = MutableStateFlow(ComplaintTab.MY_COMPLAINTS)
    val selectedTab: StateFlow<ComplaintTab> = _selectedTab.asStateFlow()

    private val _selectedTypeFilter = MutableStateFlow<ComplaintType?>(null)
    val selectedTypeFilter: StateFlow<ComplaintType?> = _selectedTypeFilter.asStateFlow()

    private val _selectedStatusFilter = MutableStateFlow("ALL")
    val selectedStatusFilter: StateFlow<String> = _selectedStatusFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _statusCounts = MutableStateFlow<Map<String, Long>>(emptyMap())
    val statusCounts: StateFlow<Map<String, Long>> = _statusCounts.asStateFlow()

    // Pagination state
    private var currentPage = 0
    private var hasNextPage = false
    private var allLoadedComplaints = mutableListOf<ComplaintDTO>()

    init {
        loadComplaints()
        viewModelScope.launch {
            sseEventHub.events("complaint").collect {
                loadComplaints()
            }
        }
    }

    private suspend fun fetchUserRoleData(): UserRoleData? {
        if (_userRoleData.value != null) return _userRoleData.value
        return try {
            val user = requireNotNull(getUserUseCase().firstOrNull()) { "User not logged in" }
            val receiveLevel = user.permission.complaintCapabilities.receiveLevel
            val isStaffManager = user is Staff && receiveLevel.isNotEmpty()
            val data = UserRoleData(
                userId = user.id,
                canPost = user.permission.complaintCapabilities.sendLevel != ComplaintType.NONE,
                canView = receiveLevel.isNotEmpty(),
                receiveLevel = receiveLevel,
                sendLevel = user.permission.complaintCapabilities.sendLevel,
                isAdminOrMaintenance = isStaffManager,
                isElectricianOnly = isStaffManager && receiveLevel == listOf(ComplaintType.ELECTRIC),
                canViewPeerFeed = user !is Staff && receiveLevel.any {
                    it == ComplaintType.MISSING_ITEM || it == ComplaintType.FLOOR
                }
            )
            _userRoleData.value = data
            data
        } catch (e: Exception) {
            null
        }
    }

    fun selectTab(tab: ComplaintTab) {
        if (_selectedTab.value == tab) return
        _selectedTab.value = tab
        if (tab == ComplaintTab.PEER_FEED) {
            val currentType = _selectedTypeFilter.value
            if (currentType != null && currentType != ComplaintType.MISSING_ITEM && currentType != ComplaintType.FLOOR) {
                _selectedTypeFilter.value = null
            }
        }
        loadComplaints()
    }

    fun selectTypeFilter(type: ComplaintType?) {
        val normalized = type?.takeIf { it != ComplaintType.ALL && it != ComplaintType.NONE }
        if (_selectedTypeFilter.value == normalized) return
        _selectedTypeFilter.value = normalized
        loadComplaints()
    }

    fun selectStatusFilter(status: String) {
        if (_selectedStatusFilter.value == status) return
        _selectedStatusFilter.value = status
        loadComplaints()
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    private suspend fun fetchPage(roleData: UserRoleData, page: Int): ComplaintPagedResponse {
        val statusParam = _selectedStatusFilter.value.takeIf { it != "ALL" }
        val typeParam = _selectedTypeFilter.value
        return when {
            roleData.isAdminOrMaintenance -> apiService.getAllComplaints(typeParam, statusParam, page, PAGE_SIZE)
            _selectedTab.value == ComplaintTab.PEER_FEED && roleData.canViewPeerFeed ->
                apiService.getPeerComplaints(typeParam, statusParam, page, PAGE_SIZE)
            else -> apiService.getMyComplaints(typeParam, statusParam, page, PAGE_SIZE)
        }
    }

    fun loadComplaints(filterType: ComplaintType? = _selectedTypeFilter.value) {
        _selectedTypeFilter.value = filterType?.takeIf { it != ComplaintType.ALL && it != ComplaintType.NONE }
        currentPage = 0
        allLoadedComplaints.clear()
        viewModelScope.launch {
            _uiState.value = ComplaintUiState.Loading
            try {
                val roleData = fetchUserRoleData()
                if (roleData == null) {
                    _uiState.value = ComplaintUiState.Error("Failed to verify user permissions")
                    return@launch
                }

                val response = fetchPage(roleData, currentPage)
                allLoadedComplaints.addAll(response.complaints)
                hasNextPage = response.hasNext
                currentPage++
                _statusCounts.value = response.statusCounts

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
                val response = fetchPage(roleData, currentPage)
                allLoadedComplaints.addAll(response.complaints)
                hasNextPage = response.hasNext
                currentPage++
                _statusCounts.value = response.statusCounts

                _uiState.value = ComplaintUiState.Success(
                    complaints = allLoadedComplaints.toList(),
                    hasMore = hasNextPage,
                    isLoadingMore = false
                )
            } catch (e: Exception) {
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
                    loadComplaints()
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
                    loadComplaints()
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

    fun resolveOwnComplaint(complaintId: Long, onComplete: (Boolean, String) -> Unit) {
        if (_isUpdating.value) return
        _isUpdating.value = true
        viewModelScope.launch {
            try {
                val response = apiService.resolveMyComplaint(complaintId)
                if (response.success) {
                    onComplete(true, response.message)
                    loadComplaints()
                } else {
                    onComplete(false, response.message)
                }
            } catch (e: Exception) {
                onComplete(false, e.message ?: "Failed to resolve complaint")
            } finally {
                _isUpdating.value = false
            }
        }
    }

    fun withdrawComplaint(complaintId: Long, onComplete: (Boolean, String) -> Unit) {
        if (_isUpdating.value) return
        _isUpdating.value = true
        viewModelScope.launch {
            try {
                val response = apiService.withdrawComplaint(complaintId)
                if (response.success) {
                    onComplete(true, response.message)
                    loadComplaints()
                } else {
                    onComplete(false, response.message)
                }
            } catch (e: Exception) {
                onComplete(false, e.message ?: "Failed to withdraw complaint")
            } finally {
                _isUpdating.value = false
            }
        }
    }
}

data class UserRoleData(
    val userId: String,
    val canPost: Boolean,
    val canView: Boolean,
    val receiveLevel: List<ComplaintType>,
    val sendLevel: ComplaintType,
    val isAdminOrMaintenance: Boolean,
    val isElectricianOnly: Boolean = false,
    val canViewPeerFeed: Boolean = false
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
