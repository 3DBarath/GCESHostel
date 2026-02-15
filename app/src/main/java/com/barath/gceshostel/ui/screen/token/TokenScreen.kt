package com.barath.gceshostel.ui.screen.token

import android.util.Log
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.Student
import com.barath.gceshostel.ui.screen.LocalInnerPadding
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar
import com.barath.gceshostel.ui.util.CircularProgressIndicatorX

@Composable
fun TokenRoute(onShowToast: (String) -> Unit) {
    val viewModel: TokenViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (uiState.user is Student) {
        TokenScreen(
            uiState = uiState,
            onDailyToggle = { key, isTaken ->
                viewModel.onToggleDailyToken(key, isTaken) { onShowToast(it) }
            },
            onSubscriptionToggle = { key, isAlways ->
                viewModel.onToggleSubscription(key, isAlways) { onShowToast(it) }
            }
        )
    }
}

@Composable
fun TokenScreen(
    uiState: TokenUiState,
    onDailyToggle: (String, Boolean) -> Unit,
    onSubscriptionToggle: (String, Boolean) -> Unit
) {
    val student = uiState.user as Student

    Scaffold(
        topBar = NavBackTopBar("Tokens", onNavBack = LocalOnBack.current)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = LocalInnerPadding.current.calculateTopPadding() + paddingValues.calculateTopPadding())
                .padding(16.dp)
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(uiState.availableTokens) { token ->
                    val isTaken = student.active_tokens.contains(token.key)
                    Log.d("Token key", token.key)
                    val isAlways = student.permanent_tokens.contains(token.key)
                    val isMainLoading = uiState.loadingTokens.contains(token.key)
                    val isBadgeLoading = uiState.loadingAlwaysTokens.contains(token.key)

                    FoodTile(
                        label = token.label,
                        day = token.day,
                        isTaken = isTaken,
                        isAlways = isAlways,
                        isLoading = isMainLoading,
                        isBadgeLoading = isBadgeLoading,
                        primaryColor = MaterialTheme.colorScheme.tertiary,
                        icon = Icons.Default.Fastfood,
                        onToggleTaken = { onDailyToggle(token.key, it) },
                        onToggleAlways = { onSubscriptionToggle(token.key, it) }
                    )
                }
            }
        }
    }
}

@Composable
fun FoodTile(
    label: String,
    day: String, // Kept for weekly view
    isTaken: Boolean,
    isAlways: Boolean,
    isLoading: Boolean,
    isBadgeLoading: Boolean,
    primaryColor: Color,
    icon: ImageVector,
    onToggleTaken: (Boolean) -> Unit,
    onToggleAlways: (Boolean) -> Unit
) {
    val containerColor by animateColorAsState(
        if (isTaken) Color.White.copy(0.15f) else MaterialTheme.colorScheme.surfaceContainerHigh
    )
    val contentColor by animateColorAsState(
        if (isTaken) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant
    )
    val borderColor by animateColorAsState(
        if (isTaken) primaryColor.copy(0.5f) else Color.Transparent
    )
    Card(
        modifier = Modifier
            .aspectRatio(0.85f)
            .clip(RoundedCornerShape(24.dp))
            .border(2.dp, color = borderColor, shape = RoundedCornerShape(24.dp))
            .clickable(enabled = !isLoading) { onToggleTaken(!isTaken) },
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Box(Modifier.fillMaxSize()) {
            SubscriptionBadge(
                isAlways = isAlways,
                activeColor = primaryColor,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                onToggleAlways = onToggleAlways,
                isLoading = isBadgeLoading
            )
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isLoading) {
                    CircularProgressIndicatorX()
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = contentColor
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
                // Displaying the Day
                Text(
                    text = day,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.8f)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isTaken) "TAKEN" else "NO TOKEN",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor.copy(0.6f),
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

@Composable
fun SubscriptionBadge(
    isAlways: Boolean,
    activeColor: Color,
    modifier: Modifier,
    onToggleAlways: (Boolean) -> Unit,
    isLoading: Boolean
) {
    val bgColor by animateColorAsState(
        if (isAlways) MaterialTheme.colorScheme.onSurfaceVariant.copy(0.1f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(
            0.4f
        )
    )
//    val bgColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(0.1f)
    val iconColor by animateColorAsState(if (isAlways) activeColor else MaterialTheme.colorScheme.surface.copy(0.5f))

    Surface(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(enabled = !isLoading) { onToggleAlways(!isAlways) },
        color = bgColor,
        shape = CircleShape
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = iconColor
                )
            } else {
                Icon(Icons.Default.AllInclusive, contentDescription = "Always", Modifier.size(24.dp), tint = iconColor)
            }
        }
    }
}
