package com.barath.gceshostel.ui.common

/**
 * Unified state representation for UI layers.
 * Replaces ad-hoc boolean flags (isLoading, isError) with a type-safe state machine.
 *
 * @param T The type of data held in the Success state
 */
sealed interface UiState<out T> {
    /**
     * Initial state before any operation is triggered.
     */
    data object Idle : UiState<Nothing>

    /**
     * Loading state while an asynchronous operation is in progress.
     */
    data object Loading : UiState<Nothing>

    /**
     * Success state containing the result data.
     */
    data class Success<T>(val data: T) : UiState<T>

    /**
     * Error state containing an error message.
     */
    data class Error(val message: String, val throwable: Throwable? = null) : UiState<Nothing>
}

/**
 * Helper extension to check if the state is Loading.
 */
fun <T> UiState<T>.isLoading(): Boolean = this is UiState.Loading

/**
 * Helper extension to check if the state is Success.
 */
fun <T> UiState<T>.isSuccess(): Boolean = this is UiState.Success

/**
 * Helper extension to get data or null.
 */
fun <T> UiState<T>.dataOrNull(): T? = (this as? UiState.Success)?.data

/**
 * Helper extension to get error message or null.
 */
fun <T> UiState<T>.errorOrNull(): String? = (this as? UiState.Error)?.message
