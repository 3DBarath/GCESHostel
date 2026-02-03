package com.barath.gceshostel.ui.screen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.AnnouncementCapabilities
import com.barath.common.data.AnnouncementLevel
import com.barath.common.dto.AnnouncementRequest
import com.barath.common.dto.AnnouncementResponse
import com.barath.common.dto.TargetFilters
import com.barath.gceshostel.data.repository.AnnouncementRepository
import com.barath.gceshostel.data.usecase.GetUserUseCase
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
            // Default level selection logic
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
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val user = getUserUseCase().firstOrNull() ?: return@launch

            val request = AnnouncementRequest(
                userId = user.id, // Assuming User has ID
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
                    loadAnnouncements() // Refresh list after sending
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = it.message)
                }
        }
    }

    fun loadAnnouncements() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            repository.fetchAnnouncements()
                .onSuccess { list ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        announcements = list
                    )
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = it.message)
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
    val error: String? = null,
    val userCapabilities: AnnouncementCapabilities? = null,
    val announcements: List<AnnouncementResponse> = emptyList()
)
