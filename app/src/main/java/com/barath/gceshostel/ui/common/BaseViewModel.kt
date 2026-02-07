package com.barath.gceshostel.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * Base ViewModel providing standardized state management and event handling.
 * Eliminates boilerplate code for loading states, error handling, and one-time events.
 *
 * @param T The type of data managed by this ViewModel
 */
abstract class BaseViewModel<T> : ViewModel() {

    // Internal mutable state
    private val _uiState = MutableStateFlow<UiState<T>>(UiState.Idle)
    
    /**
     * Public read-only state exposed to the UI.
     */
    val uiState: StateFlow<UiState<T>> = _uiState.asStateFlow()

    // Channel for one-time events (toasts, navigation)
    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /**
     * Updates the UI state to Loading, executes the block, and updates to Success or Error.
     * Automatically handles exceptions and sets appropriate states.
     *
     * @param block Suspend function returning the data to be set in Success state
     */
    protected fun launchWithState(block: suspend () -> T) {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            try {
                val result = block()
                _uiState.value = UiState.Success(result)
            } catch (e: Exception) {
                _uiState.value = UiState.Error(
                    message = e.message ?: "An unknown error occurred",
                    throwable = e
                )
                // Optionally emit a toast event
                emitEvent(UiEvent.ShowToast(e.message ?: "An unknown error occurred"))
            }
        }
    }

    /**
     * Executes a suspend block without automatically updating state.
     * Use this for operations that need custom state management.
     */
    protected fun launch(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
        }
    }

    /**
     * Manually set the UI state.
     */
    protected fun setState(state: UiState<T>) {
        _uiState.value = state
    }

    /**
     * Get the current state value.
     */
    protected fun currentState(): UiState<T> = _uiState.value

    /**
     * Emit a one-time event (e.g., show toast, navigate).
     */
    protected fun emitEvent(event: UiEvent) {
        viewModelScope.launch {
            _events.send(event)
        }
    }

    /**
     * Helper to emit a toast event.
     */
    protected fun showToast(message: String) {
        emitEvent(UiEvent.ShowToast(message))
    }

    /**
     * Helper to emit a navigation event.
     */
    protected fun navigate(route: String) {
        emitEvent(UiEvent.Navigate(route))
    }
}
