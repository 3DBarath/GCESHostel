package com.barath.gceshostel.ui.screen.attendance

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.User
import com.barath.gceshostel.domain.usecase.GetUserUseCase
import com.barath.gceshostel.domain.usecase.UpdateAttendanceUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

sealed interface UiEvent {
    data class ShowToast(val message: String) : UiEvent
}

@Immutable
data class AttendanceUiState(
    val isLoading: Boolean = false,
    val user: User? = null,
    val todayDate: String = SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(Date())
)

@HiltViewModel
class AttendanceViewModel @Inject constructor(
    private val getUserUseCase: GetUserUseCase,
    private val updateAttendanceUseCase: UpdateAttendanceUseCase
) : ViewModel() {
    private val _uiEvent = Channel<UiEvent>()
    private val _isLoading = MutableStateFlow(false)
    val uiEvent = _uiEvent.receiveAsFlow()

    val uiState: StateFlow<AttendanceUiState> = combine(getUserUseCase(), _isLoading) { user, isLoading ->
        AttendanceUiState(user = user, isLoading = isLoading)
    }.stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), AttendanceUiState(isLoading = true))


    fun onToggleAttendance(isPresent: Boolean) {
        _isLoading.value = true
        viewModelScope.launch {
            val response = updateAttendanceUseCase(id = uiState.value.user?.id ?: "", isPresent = isPresent)
            response.onSuccess { text ->
                _uiEvent.send(UiEvent.ShowToast(text))
            }.onFailure { throwable ->
                _uiEvent.send(UiEvent.ShowToast(throwable.message ?: "Failed to Update"))
            }

            _isLoading.value = false
        }
    }
}