package com.barath.gceshostel.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Reusable Composable to render UI based on UiState.
 * Eliminates boilerplate when/is checks in screens.
 *
 * @param state The current UiState
 * @param onIdle Content to show when state is Idle (optional)
 * @param onLoading Content to show when state is Loading (default: centered spinner)
 * @param onError Content to show when state is Error (receives error message)
 * @param onSuccess Content to show when state is Success (receives data)
 */
@Composable
fun <T> UiStateHandler(
    state: UiState<T>,
    modifier: Modifier = Modifier,
    onIdle: @Composable () -> Unit = {},
    onLoading: @Composable () -> Unit = { DefaultLoadingIndicator() },
    onError: @Composable (String) -> Unit = { message -> DefaultErrorContent(message) },
    onSuccess: @Composable (T) -> Unit
) {
    Box(modifier = modifier) {
        when (state) {
            is UiState.Idle -> onIdle()
            is UiState.Loading -> onLoading()
            is UiState.Error -> onError(state.message)
            is UiState.Success -> onSuccess(state.data)
        }
    }
}

@Composable
fun DefaultLoadingIndicator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}

@Composable
fun DefaultErrorContent(message: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Error",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
