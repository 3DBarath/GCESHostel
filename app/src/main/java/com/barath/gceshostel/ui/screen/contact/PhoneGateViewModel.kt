package com.barath.gceshostel.ui.screen.contact

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.data.repository.StudentContactRepository
import com.barath.gceshostel.ui.viewmodel.OnboardingViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PhoneGateUiState(
    val input: String = "",
    val inputError: String? = null,
    val saving: Boolean = false,
    val saveError: String? = null
)

@HiltViewModel
class PhoneGateViewModel @Inject constructor(
    private val repository: StudentContactRepository,
    sessionManager: SessionManager
) : ViewModel() {

    private val _state = MutableStateFlow(PhoneGateUiState())
    val state: StateFlow<PhoneGateUiState> = _state.asStateFlow()
    private var saveJob: Job? = null

    init {
        // This gate shares the activity's ViewModelStore across sign-ins.
        viewModelScope.launch {
            sessionManager.getUser().map { it?.id }.distinctUntilChanged().drop(1).collect {
                saveJob?.cancel()
                _state.value = PhoneGateUiState()
            }
        }
    }

    fun onInput(value: String) {
        val cleaned = value.filter { it.isDigit() || it == '+' || it == ' ' }.take(16)
        _state.update { it.copy(input = cleaned, inputError = null, saveError = null) }
    }

    /** Saving a number the server accepts clears the requirement flag, which closes the gate. */
    fun submit() {
        val current = _state.value
        if (current.saving) return
        val phone = OnboardingViewModel.normalizePhone(current.input)
        if (phone == null) {
            _state.update { it.copy(inputError = "Enter a valid 10-digit mobile number") }
            return
        }
        _state.update { it.copy(saving = true, saveError = null) }
        saveJob = viewModelScope.launch {
            val result = repository.save(phone)
            if (!isActive) return@launch
            result.onSuccess { _state.value = PhoneGateUiState() }
                .onFailure { e -> _state.update { it.copy(saving = false, saveError = e.message ?: "Could not save your mobile number.") } }
        }
    }
}
