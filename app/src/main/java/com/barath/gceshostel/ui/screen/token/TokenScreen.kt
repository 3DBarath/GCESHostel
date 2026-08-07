package com.barath.gceshostel.ui.screen.token

import android.util.Log
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import java.time.LocalDate

@Composable
fun TokenRoute(onShowToast: (String) -> Unit) {
    val viewModel: TokenViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val user = uiState.user
    if (user != null) {
        val canBook = user.permission.tokenCap.canPost
        if (canBook) {
            TokenScreen(
                uiState = uiState,
                onDailyToggle = { key, isTaken ->
                    viewModel.onToggleDailyToken(key, isTaken) { onShowToast(it) }
                },
                onSubscriptionToggle = { key, isAlways ->
                    viewModel.onToggleSubscription(key, isAlways) { onShowToast(it) }
                },
                onHaltToggle = { key, halted ->
                    viewModel.onToggleHalt(key, halted) { onShowToast(it) }
                },
                onClosingTimeChange = { key, day, time ->
                    viewModel.onSetClosingTime(key, day, time) { onShowToast(it) }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TokenScreen(
    uiState: TokenUiState,
    onDailyToggle: (String, Boolean) -> Unit,
    onSubscriptionToggle: (String, Boolean) -> Unit,
    onHaltToggle: (String, Boolean) -> Unit,
    onClosingTimeChange: (String, String?, String?) -> Unit
) {
    val user = uiState.user ?: return
    val canBook = user.permission.tokenCap.canPost
    val canEdit = user.permission.menuPermission.canEdit

    // Tab state: 0 = Booking, 1 = Halt control, 2 = Closing time
    var selectedTab by remember { mutableIntStateOf(if (canBook) 0 else 1) }

    Scaffold(
        topBar = {
            Column {
                NavBackTopBar("Tokens", onNavBack = LocalOnBack.current)()
                if (canBook && canEdit) {
                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Book Tokens") }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Halt Control") }
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            text = { Text("Closing Time") }
                        )
                    }
                } else if (canEdit) {
                    TabRow(selectedTabIndex = selectedTab - 1) {
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Halt Control") }
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            text = { Text("Closing Time") }
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        val showHaltControl = canEdit && selectedTab == 1
        val showClosingTime = canEdit && selectedTab == 2

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = LocalInnerPadding.current.calculateTopPadding() + paddingValues.calculateTopPadding())
                .padding(horizontal = 16.dp)
        ) {
            if (uiState.isLoadingAvailableTokens) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (showHaltControl) {
                if (uiState.availableTokens.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No tokens available",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize().padding(vertical = 16.dp)
                    ) {
                        items(uiState.availableTokens) { token ->
                            val isLoading = uiState.loadingHaltTokens.contains(token.key)
                            HaltControlRow(
                                token = token,
                                isLoading = isLoading,
                                onHaltToggle = { onHaltToggle(token.key, it) }
                            )
                        }
                    }
                }
            } else if (showClosingTime) {
                if (uiState.availableTokens.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No tokens available",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize().padding(vertical = 16.dp)
                    ) {
                        items(uiState.availableTokens) { token ->
                            val isLoading = uiState.loadingClosingTokens.contains(token.key)
                            ClosingTimeRow(
                                token = token,
                                isLoading = isLoading,
                                onClosingTimeChange = { day, time ->
                                    onClosingTimeChange(token.key, day, time)
                                }
                            )
                        }
                    }
                }
            } else if (canBook) {
                if (uiState.availableTokens.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No tokens available",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val student = user as Student
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize().padding(vertical = 16.dp)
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
                                isHalted = token.isHalted,
                                isLocked = token.isLocked,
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
    }
}

@Composable
fun HaltControlRow(
    token: TokenItem,
    isLoading: Boolean,
    onHaltToggle: (Boolean) -> Unit
) {
    val isActive = !token.isHalted
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (token.isHalted)
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
            else
                MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = token.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (token.isHalted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = token.day,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (token.isHalted) "HALTED" else "ACTIVE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (token.isHalted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = if (token.isHalted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                } else {
                    Switch(
                        checked = isActive,
                        onCheckedChange = { isChecked -> onHaltToggle(!isChecked) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClosingTimeRow(
    token: TokenItem,
    isLoading: Boolean,
    onClosingTimeChange: (String?, String?) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = token.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = token.day,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (token.closingDay != null && token.closingTime != null)
                        "Closes ${token.closingDay} ${token.closingTime}"
                    else
                        "No closing time set",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (token.closingDay != null)
                        MaterialTheme.colorScheme.primary
                    else
                        MaterialTheme.colorScheme.outline
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    TextButton(onClick = { showPicker = true }) { Text("Set") }
                    if (token.closingDay != null || token.closingTime != null) {
                        TextButton(
                            onClick = { onClosingTimeChange(null, null) }
                        ) { Text("Clear") }
                    }
                }
            }
        }
    }

    if (showPicker) {
        TokenClosingDialog(
            initialDay = token.closingDay,
            initialTime = token.closingTime?.substring(0, minOf(5, token.closingTime.length)),
            onDismiss = { showPicker = false },
            onConfirm = { day, time -> onClosingTimeChange(day, time); showPicker = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TokenClosingDialog(
    initialDay: String?,
    initialTime: String?,
    onDismiss: () -> Unit,
    onConfirm: (String?, String?) -> Unit
) {
    val days = listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")
    var selectedDay by remember { mutableStateOf(initialDay ?: days[(LocalDate.now().dayOfWeek.value - 1)]) }
    var selectedTime by remember { mutableStateOf(initialTime ?: "18:00") }

    val timeState = rememberTimePickerState(
        initialHour = selectedTime.split(":").firstOrNull()?.toIntOrNull() ?: 18,
        initialMinute = selectedTime.split(":").getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0,
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set Closing Time") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Closing day", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        days.forEach { day ->
                            FilterChip(
                                selected = selectedDay == day,
                                onClick = { selectedDay = day },
                                label = { Text(day.take(3)) }
                            )
                        }
                    }
                }
                Text("Closing time", style = MaterialTheme.typography.labelLarge)
                TimePicker(state = timeState)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    selectedTime = String.format("%02d:%02d", timeState.hour, timeState.minute)
                    onConfirm(selectedDay, selectedTime)
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun FoodTile(
    label: String,
    day: String,
    isTaken: Boolean,
    isAlways: Boolean,
    isLoading: Boolean,
    isBadgeLoading: Boolean,
    isHalted: Boolean,
    isLocked: Boolean = false,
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

    val isDisabled = isHalted || isLocked
    val cardAlpha = when {
        isHalted -> 0.5f
        isLocked -> if (isTaken) 0.85f else 0.6f
        else -> 1f
    }

    Card(
        modifier = Modifier
            .aspectRatio(0.85f)
            .clip(RoundedCornerShape(24.dp))
            .border(
                2.dp,
                color = when {
                    isHalted -> MaterialTheme.colorScheme.error.copy(0.4f)
                    isTaken -> primaryColor.copy(0.5f)
                    isLocked -> MaterialTheme.colorScheme.onSurfaceVariant.copy(0.2f)
                    else -> borderColor
                },
                shape = RoundedCornerShape(24.dp)
            )
            .clickable(enabled = !isLoading && !isDisabled) { onToggleTaken(!isTaken) }
            .alpha(cardAlpha),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Box(Modifier.fillMaxSize()) {
            if (!isDisabled || isAlways) {
                SubscriptionBadge(
                    isAlways = isAlways,
                    activeColor = primaryColor,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                    onToggleAlways = onToggleAlways,
                    isLoading = isBadgeLoading,
                    enabled = !isDisabled
                )
            }
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = contentColor)
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = when {
                            isHalted -> MaterialTheme.colorScheme.error
                            isTaken -> primaryColor
                            isLocked -> MaterialTheme.colorScheme.onSurfaceVariant.copy(0.4f)
                            else -> contentColor
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        isHalted -> MaterialTheme.colorScheme.error
                        isTaken -> primaryColor
                        isLocked -> MaterialTheme.colorScheme.onSurfaceVariant.copy(0.5f)
                        else -> contentColor
                    }
                )

                Text(
                    text = day,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        isHalted -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                        isTaken -> primaryColor.copy(alpha = 0.8f)
                        isLocked -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        else -> contentColor.copy(alpha = 0.8f)
                    }
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (isLocked && !isHalted) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Locked",
                            modifier = Modifier.size(12.dp),
                            tint = when {
                                isTaken -> primaryColor
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(0.5f)
                            }
                        )
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(
                        text = when {
                            isHalted -> "HALTED"
                            isTaken -> "TAKEN"
                            else -> "NO TOKEN"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isHalted -> MaterialTheme.colorScheme.error
                            isTaken -> primaryColor
                            isLocked -> MaterialTheme.colorScheme.onSurfaceVariant.copy(0.5f)
                            else -> contentColor.copy(0.6f)
                        },
                        letterSpacing = 1.sp
                    )
                }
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
    isLoading: Boolean,
    enabled: Boolean = true
) {
    val bgColor by animateColorAsState(
        if (isAlways) MaterialTheme.colorScheme.onSurfaceVariant.copy(0.1f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(
            0.4f
        )
    )

    val iconColor by animateColorAsState(if (isAlways) activeColor else MaterialTheme.colorScheme.surface.copy(0.5f))

    Surface(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled && !isLoading) { onToggleAlways(!isAlways) },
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

