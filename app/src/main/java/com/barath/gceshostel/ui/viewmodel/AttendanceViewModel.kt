package com.barath.gceshostel.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.data.usecase.GetUserUseCase
import com.barath.gceshostel.data.usecase.UpdateAttendanceUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiEvent {
    data class ShowToast(val message: String) : UiEvent
}

@HiltViewModel
class AttendanceViewModel @Inject constructor(
    private val getUserUseCase: GetUserUseCase,
    private val updateAttendanceUseCase: UpdateAttendanceUseCase
) : ViewModel() {
    private val _uiEvent = Channel<UiEvent>()
    val uiEvent = _uiEvent.receiveAsFlow()

    val user = getUserUseCase().stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), null)

    fun onToggleAttendance(isPresent: Boolean) {
        viewModelScope.launch {
            val response = updateAttendanceUseCase(id = user.value?.id ?: "", isPresent = isPresent)

            Log.e("ToggleAttendance", "response: $response")
            _uiEvent.send(UiEvent.ShowToast(response))
        }
    }
}