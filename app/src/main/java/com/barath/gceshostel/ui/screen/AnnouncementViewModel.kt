package com.barath.gceshostel.ui.screen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.AnnouncementCapabilities
import com.barath.common.data.AnnouncementLevel
import com.barath.common.dto.AnnouncementRequest
import com.barath.common.dto.AnnouncementResponse
import com.barath.common.dto.TargetFilters
import com.barath.gceshostel.data.repository.AnnouncementRepository
import com.barath.gceshostel.domain.usecase.GetUserUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AnnouncementViewModel @Inject constructor(
    private val repository: AnnouncementRepository,
    private val getUserUseCase: GetUserUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnnouncementUiState())
    val uiState = _uiState.asStateFlow()

    // Pagination state
    private var currentPage = 0
    private var hasNextPage = false
    private var allLoadedAnnouncements = mutableListOf<AnnouncementResponse>()

    init {
        fetchUserPermissions()
        loadAnnouncements()
    }

    private fun fetchUserPermissions() {
        viewModelScope.launch {
            val user = getUserUseCase().firstOrNull() ?: return@launch
            val caps = user.permission.announcementCapabilities
            _uiState.value = _uiState.value.copy(
                userCapabilities = caps
            )

            if (caps.sendAccessControl == AnnouncementLevel.ALL) {
                _uiState.value = _uiState.value.copy(level = AnnouncementLevel.ALL)
            }
        }
    }

    fun onTitleChange(value: String) {
        _uiState.value = _uiState.value.copy(title = value)
    }

    fun onMessageChange(value: String) {
        _uiState.value = _uiState.value.copy(message = value)
    }

    fun onLevelChange(level: AnnouncementLevel) {
        _uiState.value = _uiState.value.copy(level = level)
    }

    fun onDeptChange(value: String) {
        _uiState.value = _uiState.value.copy(dept = value.ifBlank { null })
    }

    fun onYearChange(value: String) {
        _uiState.value = _uiState.value.copy(year = value.ifBlank { null })
    }

    fun onGenderChange(value: String) {
        _uiState.value = _uiState.value.copy(gender = value.ifBlank { null })
    }

    fun sendAnnouncement(onSuccess: () -> Unit) {
        if (_uiState.value.isLoading) return
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            val user = getUserUseCase().firstOrNull() ?: return@launch

            val request = AnnouncementRequest(
                userId = user.id,
                title = _uiState.value.title,
                message = _uiState.value.message,
                level = _uiState.value.level,
                targetFilters = TargetFilters(
                    dept = _uiState.value.dept,
                    year = _uiState.value.year,
                    gender = _uiState.value.gender
                )
            )

            repository.sendAnnouncement(request)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                    onSuccess()
                    loadAnnouncements()
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = it.message)
                }
        }
    }

    fun loadAnnouncements() {
        currentPage = 0
        hasNextPage = false
        allLoadedAnnouncements.clear()

        if (_uiState.value.isLoading) return
        _uiState.value = _uiState.value.copy(isLoading = true)
        viewModelScope.launch {
            repository.fetchAnnouncementsPaged(currentPage)
                .onSuccess { paged ->
                    allLoadedAnnouncements.addAll(paged.announcements)
                    hasNextPage = paged.hasNext
                    currentPage++
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        announcements = allLoadedAnnouncements.toList(),
                        hasMore = hasNextPage
                    )
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = it.message)
                }
        }
    }

    fun loadMore() {
        if (!hasNextPage || _uiState.value.isLoadingMore) return
        _uiState.value = _uiState.value.copy(isLoadingMore = true)
        viewModelScope.launch {
            repository.fetchAnnouncementsPaged(currentPage)
                .onSuccess { paged ->
                    allLoadedAnnouncements.addAll(paged.announcements)
                    hasNextPage = paged.hasNext
                    currentPage++
                    _uiState.value = _uiState.value.copy(
                        isLoadingMore = false,
                        announcements = allLoadedAnnouncements.toList(),
                        hasMore = hasNextPage
                    )
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(isLoadingMore = false, error = it.message)
                }
        }
    }
}

data class AnnouncementUiState(
    val title: String = "",
    val message: String = "",
    val level: AnnouncementLevel = AnnouncementLevel.ALL,
    val dept: String? = null,
    val year: String? = null,
    val gender: String? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val error: String? = null,
    val userCapabilities: AnnouncementCapabilities? = null,
    val announcements: List<AnnouncementResponse> = emptyList()
)
