package com.barath.gceshostel.ui.util

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.ui.components.PolygonLoader

@Composable
fun CircularProgressIndicatorX(
    contentColor: Color = MaterialTheme.colorScheme.primary,
    stoke: Dp = 3.dp,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    PolygonLoader(
        color = contentColor,
        strokeWidth = stoke,
        modifier = modifier,
        size = size
    )
}