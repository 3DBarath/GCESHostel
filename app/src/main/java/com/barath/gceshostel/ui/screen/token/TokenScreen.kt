package com.barath.gceshostel.ui.screen.token

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.Student
import com.barath.gceshostel.ui.components.HostelSegmentedTabBar
import com.barath.gceshostel.ui.components.HostelSegmentedTabItem
import com.barath.gceshostel.ui.components.HostelSubScreenScaffold
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.SkeletonCard
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TokenRoute(onShowToast: (String) -> Unit) {
    val viewModel: TokenViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onNavBack = LocalOnBack.current
    val tokens = LocalHostelTokens.current

    val user = uiState.user
    when {
        user == null -> {
            HostelSubScreenScaffold(
                title = "Tokens",
                onNavBack = onNavBack
            ) { paddingValues ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SkeletonCard(lines = 2, hasTitle = true)
                    SkeletonCard(lines = 3, hasTitle = true)
                    SkeletonCard(lines = 2, hasTitle = true)
                }
            }
        }
        !user.permission.tokenCap.canPost -> {
            HostelSubScreenScaffold(
                title = "Tokens",
                onNavBack = onNavBack
            ) { paddingValues ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = tokens.cardSurface,
                        shape = ShapeBentoTile,
                        border = BorderStroke(1.dp, tokens.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = tokens.subtitleInk,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "Tokens unavailable",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.headingInk
                            )
                            Text(
                                text = "Token booking is not enabled for your account.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.subtitleInk
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            LoadingButton(onClick = onNavBack) {
                                Text("Go back", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
        else -> {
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
                },
                onRefresh = { viewModel.refreshAvailableTokens() }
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
    onClosingTimeChange: (String, String?, String?) -> Unit,
    onRefresh: () -> Unit = {}
) {
    val tokens = LocalHostelTokens.current
    val user = uiState.user ?: return
    val canBook = user.permission.tokenCap.canPost
    val canEdit = user.permission.menuPermission.canEdit

    val tabs = remember(canBook, canEdit) {
        val list = mutableListOf<String>()
        if (canBook) list.add("Book Tokens")
        if (canEdit) {
            list.add("Halt Control")
            list.add("Closing Time")
        }
        list
    }

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val activeTabTitle = tabs.getOrNull(selectedTabIndex) ?: "Book Tokens"

    val showHaltControl = activeTabTitle == "Halt Control"
    val showClosingTime = activeTabTitle == "Closing Time"

    val tabItems = remember(tabs) {
        tabs.map { title ->
            HostelSegmentedTabItem(
                label = title,
                testTag = "token_tab_${title.lowercase().replace(" ", "_")}"
            )
        }
    }

    HostelSubScreenScaffold(
        title = "Tokens",
        onNavBack = LocalOnBack.current,
        headerExtension = if (tabItems.size > 1) {
            {
                HostelSegmentedTabBar(
                    tabs = tabItems,
                    selectedIndex = selectedTabIndex,
                    onTabSelected = { selectedTabIndex = it },
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .padding(top = 2.dp, bottom = 10.dp)
                )
            }
        } else null
    ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                ) {
                    if (uiState.isLoadingAvailableTokens) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = tokens.brandPrimary)
                        }
                    } else if (showHaltControl) {
                        if (uiState.availableTokens.isEmpty()) {
                            EmptyTokensState(onRefresh = onRefresh)
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = uiState.availableTokens,
                                    key = { it.key },
                                    contentType = { "halt_control_row" }
                                ) { token ->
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
                            EmptyTokensState(onRefresh = onRefresh)
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = uiState.availableTokens,
                                    key = { it.key },
                                    contentType = { "closing_time_row" }
                                ) { token ->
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
                            EmptyTokensState(onRefresh = onRefresh)
                        } else {
                            val student = user as Student
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = uiState.availableTokens,
                                    key = { it.key },
                                    contentType = { "food_tile" }
                                ) { token ->
                                    val isTaken = student.active_tokens.contains(token.key)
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
                                        primaryColor = tokens.brandPrimary,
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
}

@Composable
private fun EmptyTokensState(onRefresh: () -> Unit) {
    val tokens = LocalHostelTokens.current
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = tokens.cardSurface,
            shape = ShapeBentoTile,
            border = BorderStroke(1.dp, tokens.cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Fastfood,
                    contentDescription = null,
                    tint = tokens.subtitleInk,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = "No tokens available",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
                Text(
                    text = "Check back later or refresh to see newly opened tokens.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onRefresh,
                    shape = ShapeInnerSlot,
                    border = BorderStroke(1.dp, tokens.cardBorder)
                ) {
                    Text("Refresh", style = MaterialTheme.typography.labelLarge, color = tokens.headingInk)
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
    val tokens = LocalHostelTokens.current
    val isActive = !token.isHalted

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeBentoTile,
        color = if (token.isHalted) tokens.scoreCoralBg else tokens.cardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (token.isHalted) tokens.scoreCoralInk.copy(alpha = 0.35f) else tokens.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = token.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (token.isHalted) tokens.scoreCoralInk else tokens.headingInk
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = token.day,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = ShapePill,
                    color = if (token.isHalted) tokens.cardSurface else tokens.successBg
                ) {
                    Text(
                        text = if (token.isHalted) "HALTED" else "ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (token.isHalted) tokens.scoreCoralInk else tokens.successInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                if (isLoading) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = if (token.isHalted) tokens.scoreCoralInk else tokens.brandPrimary
                        )
                    }
                } else {
                    Switch(
                        checked = isActive,
                        onCheckedChange = { isChecked -> onHaltToggle(!isChecked) },
                        modifier = Modifier.testTag("halt_switch_${token.key}"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = tokens.onBrandPrimary,
                            checkedTrackColor = tokens.brandPrimary,
                            uncheckedThumbColor = tokens.scoreCoralInk,
                            uncheckedTrackColor = tokens.cardSurface,
                            uncheckedBorderColor = tokens.scoreCoralInk.copy(alpha = 0.5f)
                        )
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
    val tokens = LocalHostelTokens.current
    var showPicker by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(ShapeInnerSlot)
                        .background(tokens.tonalWellFill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = tokens.brandPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = token.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk
                    )
                    Text(
                        text = token.day,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (token.closingDay != null && token.closingTime != null)
                            "Closes ${token.closingDay} ${token.closingTime}"
                        else
                            "No closing time set",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (token.closingDay != null) tokens.brandPrimary else tokens.subtitleInk
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isLoading) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = tokens.brandPrimary
                        )
                    }
                } else {
                    TextButton(
                        onClick = { showPicker = true },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("closing_set_${token.key}")
                    ) {
                        Text(
                            "Set",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = tokens.brandPrimary
                        )
                    }
                    if (token.closingDay != null || token.closingTime != null) {
                        TextButton(
                            onClick = { onClosingTimeChange(null, null) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("closing_clear_${token.key}")
                        ) {
                            Text(
                                "Clear",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.scoreCoralInk
                            )
                        }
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

private val DAYS_UPPER = listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TokenClosingDialog(
    initialDay: String?,
    initialTime: String?,
    onDismiss: () -> Unit,
    onConfirm: (String?, String?) -> Unit
) {
    val tokens = LocalHostelTokens.current
    val days = DAYS_UPPER
    var selectedDay by remember { mutableStateOf(initialDay ?: days[(LocalDate.now().dayOfWeek.value - 1)]) }
    var selectedTime by remember { mutableStateOf(initialTime ?: "18:00") }

    val (initHour, initMinute) = remember(selectedTime) {
        val parts = selectedTime.split(":")
        val h = parts.firstOrNull()?.toIntOrNull() ?: 18
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        h to m
    }

    val timeState = rememberTimePickerState(
        initialHour = initHour,
        initialMinute = initMinute,
        is24Hour = true
    )

    AlertDialog(
        containerColor = tokens.cardSurface,
        shape = ShapeHeroCard,
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Set Closing Time",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = tokens.headingInk
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Closing day",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.subtitleInk
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        days.forEach { day ->
                            FilterChip(
                                selected = selectedDay == day,
                                onClick = { selectedDay = day },
                                label = {
                                    Text(
                                        day.take(3),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.brandContainerActive,
                                    selectedLabelColor = tokens.onBrandContainerActive
                                )
                            )
                        }
                    }
                }
                Text(
                    "Closing time",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.subtitleInk
                )
                TimePicker(state = timeState)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    selectedTime = String.format("%02d:%02d", timeState.hour, timeState.minute)
                    onConfirm(selectedDay, selectedTime)
                },
                shape = ShapeInnerSlot,
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.brandPrimary,
                    contentColor = tokens.onBrandPrimary
                )
            ) {
                Text("Save", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge, color = tokens.subtitleInk)
            }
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
    val tokens = LocalHostelTokens.current
    val isActiveTaken = isTaken && !isHalted
    val containerColor by animateColorAsState(
        if (isActiveTaken) tokens.brandContainerActive else tokens.cardSurface,
        label = "TileBg"
    )
    val contentColor by animateColorAsState(
        if (isActiveTaken) tokens.onBrandContainerActive else tokens.headingInk,
        label = "TileContent"
    )
    val borderColor by animateColorAsState(
        when {
            isHalted -> tokens.scoreCoralInk.copy(alpha = 0.50f)
            isActiveTaken -> tokens.brandPrimary
            else -> tokens.cardBorder
        },
        label = "TileBorder"
    )

    val isDisabled = isHalted || isLocked
    val tileShape = RoundedCornerShape(24.dp)

    Surface(
        modifier = Modifier
            .aspectRatio(0.86f)
            .border(
                width = if (isActiveTaken) 1.5.dp else 1.dp,
                color = borderColor,
                shape = tileShape
            )
            .clip(tileShape)
            .testTag("token_tile_${label.lowercase().replace(" ", "_")}")
            .clickable(enabled = !isLoading && !isDisabled) { onToggleTaken(!isTaken) },
        shape = tileShape,
        color = containerColor,
        tonalElevation = if (isActiveTaken) 2.dp else 1.dp,
        shadowElevation = if (tokens.isDark) 0.dp else if (isActiveTaken) 3.dp else 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            if (!isDisabled || isAlways) {
                SubscriptionBadge(
                    isAlways = isAlways,
                    activeColor = primaryColor,
                    modifier = Modifier.align(Alignment.TopEnd),
                    onToggleAlways = onToggleAlways,
                    isLoading = isBadgeLoading,
                    enabled = !isDisabled
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isHalted -> tokens.scoreCoralBg
                                isTaken -> tokens.cardSurface.copy(alpha = 0.65f)
                                else -> tokens.tonalWellFill
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 2.5.dp,
                            color = contentColor
                        )
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                            tint = when {
                                isHalted -> tokens.scoreCoralInk
                                isTaken -> tokens.brandPrimary
                                isLocked -> tokens.subtitleInk.copy(alpha = 0.5f)
                                else -> contentColor
                            }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = when {
                        isHalted -> tokens.scoreCoralInk
                        isTaken -> tokens.onBrandContainerActive
                        isLocked -> tokens.subtitleInk
                        else -> contentColor
                    }
                )

                Text(
                    text = day,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        isHalted -> tokens.scoreCoralInk.copy(alpha = 0.7f)
                        isTaken -> tokens.onBrandContainerActive.copy(alpha = 0.8f)
                        else -> tokens.subtitleInk
                    }
                )
                Spacer(Modifier.height(8.dp))

                Surface(
                    shape = ShapePill,
                    color = when {
                        isHalted -> tokens.scoreCoralBg
                        isTaken -> tokens.brandPrimary
                        else -> tokens.tonalWellFill
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isLocked && !isHalted) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Locked",
                                modifier = Modifier.size(11.dp),
                                tint = if (isTaken) tokens.onBrandPrimary else tokens.subtitleInk
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = when {
                                isHalted -> "HALTED"
                                isTaken -> "TAKEN"
                                else -> "NO TOKEN"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isHalted -> tokens.scoreCoralInk
                                isTaken -> tokens.onBrandPrimary
                                else -> tokens.subtitleInk
                            }
                        )
                    }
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
    val tokens = LocalHostelTokens.current
    val bgColor by animateColorAsState(
        if (isAlways) activeColor else tokens.tonalWellFill,
        label = "SubBadgeBg"
    )
    val iconColor by animateColorAsState(
        if (isAlways) tokens.onBrandPrimary else tokens.subtitleInk,
        label = "SubBadgeIcon"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled && !isLoading) { onToggleAlways(!isAlways) },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.size(34.dp),
            color = bgColor,
            shape = CircleShape,
            border = if (!isAlways) BorderStroke(1.dp, tokens.cardBorder) else null
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = iconColor
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.AllInclusive,
                        contentDescription = if (isAlways) "Auto-book active" else "Enable auto-book",
                        modifier = Modifier.size(18.dp),
                        tint = iconColor
                    )
                }
            }
        }
    }
}
