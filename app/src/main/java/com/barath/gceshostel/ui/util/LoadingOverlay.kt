package com.barath.gceshostel.ui.util

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Reusable loading overlay that displays a centered progress indicator over content.
 * 
 * This composable eliminates the need to repeat loading UI logic across screens.
 * 
 * @param isLoading Whether to show the loading overlay
 * @param modifier Optional modifier for the container
 * @param backgroundColor Background color of the overlay (default: semi-transparent black)
 * @param content The content to display beneath the loading overlay
 * 
 * Usage:
 * ```
 * LoadingOverlay(isLoading = uiState.isLoading) {
 *     // Your screen content here
 * }
 * ```
 */
@Composable
fun LoadingOverlay(
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    backgroundColor: Color = Color.Black.copy(alpha = 0.3f),
    content: @Composable () -> Unit
) {
    Box(modifier = modifier.fillMaxSize()) {
        content()
        
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(backgroundColor),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
