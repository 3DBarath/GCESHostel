package com.barath.gceshostel.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineExceptionHandler
import com.google.firebase.crashlytics.FirebaseCrashlytics


abstract class BaseViewModel<T> : ViewModel() {


    private val _uiState = MutableStateFlow<UiState<T>>(UiState.Idle)


    val uiState: StateFlow<UiState<T>> = _uiState.asStateFlow()


    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()


    protected fun launchWithState(block: suspend () -> T) {
        if (_uiState.value is UiState.Loading) return
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val result = block()
                _uiState.value = UiState.Success(result)
            } catch (e: Exception) {
                if (e !is java.io.IOException) {
                    runCatching {
                        FirebaseCrashlytics.getInstance().log("ViewModel: Unexpected anomaly in launchWithState pour ${this@BaseViewModel.javaClass.simpleName}: ${e.message}")
                        FirebaseCrashlytics.getInstance().recordException(e)
                    }
                }
                
                _uiState.value = UiState.Error(
                    message = e.message ?: "An unknown error occurred",
                    throwable = e
                )

                emitEvent(UiEvent.ShowToast(e.message ?: "An unknown error occurred"))
            }
        }
    }


    protected fun launch(block: suspend () -> Unit) {
        val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
            runCatching {
                FirebaseCrashlytics.getInstance().log("Concurrency: Uncaught coroutine exception in ${this@BaseViewModel.javaClass.simpleName}")
                FirebaseCrashlytics.getInstance().recordException(throwable)
            }
        }
        viewModelScope.launch(exceptionHandler) {
            block()
        }
    }


    protected fun setState(state: UiState<T>) {
        _uiState.value = state
    }


    protected fun currentState(): UiState<T> = _uiState.value


    protected fun emitEvent(event: UiEvent) {
        viewModelScope.launch {
            _events.send(event)
        }
    }


    protected fun showToast(message: String) {
        emitEvent(UiEvent.ShowToast(message))
    }


    protected fun navigate(route: String) {
        emitEvent(UiEvent.Navigate(route))
    }
}
