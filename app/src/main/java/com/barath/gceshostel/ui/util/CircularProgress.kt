package com.barath.gceshostel.ui.util

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun CircularProgressIndicatorX(
    contentColor: Color = Color.White,
    stoke: Dp = 3.dp,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    CircularProgressIndicator(
        color = contentColor,
        strokeWidth = stoke,
        modifier = modifier.size(size)
    )
}