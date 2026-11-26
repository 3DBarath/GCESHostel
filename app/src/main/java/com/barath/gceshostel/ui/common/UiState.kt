package com.barath.gceshostel.ui.common


data class UiError(
    val message: String,
    val retryable: Boolean = true,
    val throwable: Throwable? = null
)


sealed interface UiState<out T> {

    data object Idle : UiState<Nothing>


    data object Loading : UiState<Nothing>


    data class Success<T>(val data: T) : UiState<T>


    data class Error(
        val message: String,
        val throwable: Throwable? = null,
        val retryable: Boolean = true
    ) : UiState<Nothing> {
        constructor(error: UiError) : this(
            message = error.message,
            throwable = error.throwable,
            retryable = error.retryable
        )

        fun toUiError(): UiError = UiError(
            message = message,
            retryable = retryable,
            throwable = throwable
        )
    }
}


fun <T> UiState<T>.isLoading(): Boolean = this is UiState.Loading


fun <T> UiState<T>.isSuccess(): Boolean = this is UiState.Success


fun <T> UiState<T>.dataOrNull(): T? = (this as? UiState.Success)?.data


fun <T> UiState<T>.errorOrNull(): String? = (this as? UiState.Error)?.message


fun <T> UiState<T>.uiErrorOrNull(): UiError? = (this as? UiState.Error)?.toUiError()
