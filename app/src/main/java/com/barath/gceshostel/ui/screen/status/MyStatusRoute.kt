package com.barath.gceshostel.ui.screen.status

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar
import com.barath.gceshostel.ui.screen.daily_count.WeeklyPlanDialog
import com.barath.gceshostel.ui.screen.menu.parseMenuText
import com.barath.gceshostel.ui.components.LoadingButton

@Composable
fun MyStatusRoute(
    onShowToast: (String) -> Unit,
    viewModel: MyStatusViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onBack = LocalOnBack.current


    LaunchedEffect(key1 = true) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is MyStatusUiEvent.ShowToast -> onShowToast(event.message)
            }
        }
    }

    MyStatusScreen(
        uiState = uiState,
        onToggleAttendance = viewModel::onToggleAttendance,
        onUpdateDaily = { bf, ln, dn -> viewModel.updateNextDayStatus(bf, ln, dn, onShowToast) },
        onUpdateWeekly = { plan, onSuccess -> viewModel.updateWeeklyPlan(plan, onShowToast, onSuccess) }
    )
}

@Composable
fun MyStatusScreen(
    uiState: MyStatusUiState,
    onToggleAttendance: (Boolean) -> Unit,
    onUpdateDaily: (Boolean, Boolean, Boolean) -> Unit,
    onUpdateWeekly: (WeeklyDietPlanRequest, () -> Unit) -> Unit
) {
    var showWeeklyDialog by remember { mutableStateOf(false) }
    var isEditing by remember(uiState.dailyStatus) { mutableStateOf(false) }

    val canPostAttendance = uiState.user?.permission?.attendanceCap?.canPost == true
    val canEnterMealCount = uiState.user?.permission?.countPermission?.canEnter == true

    Scaffold(
        topBar = NavBackTopBar("Attendance", LocalOnBack.current)
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(Modifier.height(8.dp)) }

            if (uiState.user != null && !canPostAttendance && !canEnterMealCount) {
                item {
                    Box(
                        modifier = Modifier
                            .fillParentMaxSize()
                            .padding(bottom = 64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Access Denied",
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "Access Denied",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "You do not have permission to view this page.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (canPostAttendance) {
                item {
                    AttendanceStatusCard(
                        isPresent = uiState.attendanceState,
                        isLoading = uiState.attendanceLoading,
                        onToggleAttendance = onToggleAttendance
                    )
                }
            }

            if (canEnterMealCount) {
                if (uiState.attendanceState || !canPostAttendance) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    text = uiState.dailyStatus?.plan_label ?: "Tomorrow's Plan",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "This is auto-filled from your weekly routine. Change it only if you want to skip/add tomorrow.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(Modifier.height(16.dp))

                                if (uiState.planLoading && uiState.dailyStatus == null) {
                                    CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                                } else {
                                    val status = uiState.dailyStatus

                                    var bf by remember(status) { mutableStateOf(status?.next_day_bf ?: false) }
                                    var ln by remember(status) { mutableStateOf(status?.next_day_ln ?: false) }
                                    var dn by remember(status) { mutableStateOf(status?.next_day_dn ?: false) }

                                    val menus = uiState.tomorrowMenu
                                    val bfItem = menus.find { it.mealTime.name == "BREAKFAST" }?.items?.firstOrNull()
                                        ?: "Not Decided Yet"
                                    val lnItem = menus.find { it.mealTime.name == "LUNCH" }?.items?.firstOrNull()
                                        ?: "Not Decided Yet"
                                    val dnItem = menus.find { it.mealTime.name == "DINNER" }?.items?.firstOrNull()
                                        ?: "Not Decided Yet"

                                    val areTogglesEnabled = !uiState.isVerified || isEditing

                                    MealToggle("Breakfast", bfItem, bf, areTogglesEnabled) { bf = it }
                                    MealToggle("Lunch", lnItem, ln, areTogglesEnabled) { ln = it }
                                    MealToggle("Dinner", dnItem, dn, areTogglesEnabled) { dn = it }

                                    Spacer(Modifier.height(16.dp))

                                    val hasConfirmed = uiState.hasConfirmedToday
                                    val canEdit = uiState.canEdit

                                    if (!hasConfirmed || isEditing) {
                                        val isChanged = bf != (status?.next_day_bf ?: false) ||
                                                ln != (status?.next_day_ln ?: false) ||
                                                dn != (status?.next_day_dn ?: false)
                                        val isEnabled = !hasConfirmed || isChanged

                                        LoadingButton(
                                            onClick = {
                                                onUpdateDaily(bf, ln, dn)
                                            },
                                            loading = uiState.planLoading,
                                            enabled = isEnabled,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(if (isEditing) "Update Plan" else "Confirm Plan")
                                        }
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Button(
                                                    onClick = {},
                                                    modifier = Modifier.weight(1f),
                                                    enabled = false,
                                                    colors = ButtonDefaults.buttonColors(
                                                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                ) {
                                                    Icon(
                                                        Icons.Default.CheckCircle,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("Verified")
                                                }

                                                if (canEdit) {
                                                    OutlinedButton(
                                                        onClick = { isEditing = true },
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Edit,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                        Spacer(Modifier.width(8.dp))
                                                        Text("Edit")
                                                    }
                                                }
                                            }

                                            Text(
                                                text = "Daily updates used: ${uiState.confirmationCount}/5",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (!canEdit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.align(Alignment.CenterHorizontally)
                                            )

                                            if (!canEdit) {
                                                Text(
                                                    text = "Daily limit reached. Try again tomorrow.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Text(
                            text = "Enable attendance to plan your meals for tomorrow.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            if (canEnterMealCount) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        OutlinedButton(
                            onClick = { showWeeklyDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = uiState.weeklyUpdateCount < 5
                        ) {
                            Spacer(Modifier.width(8.dp))
                            Text("Edit Weekly Routine")
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Weekly updates used: ${uiState.weeklyUpdateCount}/5",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.weeklyUpdateCount >= 5) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (uiState.weeklyUpdateCount >= 5) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Weekly limit reached. Try again tomorrow.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showWeeklyDialog) {
        WeeklyPlanDialog(
            initialPlan = uiState.weeklyPlan,
            isLoading = uiState.planLoading,
            onDismiss = { showWeeklyDialog = false },
            onSubmit = { plan ->
                onUpdateWeekly(plan) {
                    showWeeklyDialog = false
                }
            }
        )
    }
}


@Composable
fun MealToggle(
    label: String,
    foodName: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = parseMenuText(foodName),
                style = MaterialTheme.typography.bodyMedium,
                color = if (foodName == "Not Decided Yet")
                    MaterialTheme.colorScheme.onSurfaceVariant
                else
                    MaterialTheme.colorScheme.primary
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

