package com.barath.gceshostel.ui.util

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Reusable error display component with optional retry functionality.
 * 
 * This composable eliminates the need to repeat error UI logic across screens.
 * 
 * @param error The error message to display (null if no error)
 * @param modifier Optional modifier for the container
 * @param onRetry Optional retry callback. If provided, a retry button is shown
 * 
 * Usage:
 * ```
 * ErrorDisplay(
 *     error = uiState.error,
 *     onRetry = { viewModel.retry() }
 * )
 * ```
 */
@Composable
fun ErrorDisplay(
    error: String?,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    error?.let { errorMessage ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = "Error",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(64.dp)
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
            
            onRetry?.let { retry ->
                Spacer(modifier = Modifier.height(24.dp))
                
                Button(
                    onClick = retry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Retry")
                }
            }
        }
    }
}

/**
 * Inline error banner that can be shown at the top of a screen.
 * Useful for showing errors without covering the entire screen.
 * 
 * @param error The error message to display (null if no error)
 * @param modifier Optional modifier for the banner
 * @param onDismiss Optional dismiss callback to hide the error
 */
@Composable
fun ErrorBanner(
    error: String?,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null
) {
    error?.let { errorMessage ->
        Card(
            modifier = modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = "Error",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(24.dp)
                    )
                    
                    Spacer(modifier = Modifier.width(12.dp))
                    
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                
                onDismiss?.let { dismiss ->
                    IconButton(onClick = dismiss) {
                        Icon(
                            imageVector = Icons.Default.Error, // Replace with Close icon if available
                            contentDescription = "Dismiss",
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}
