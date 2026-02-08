package com.barath.gceshostel.ui.screen.status

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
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
import com.barath.gceshostel.ui.screen.daily_count.DayRow
import com.barath.gceshostel.ui.screen.daily_count.WeeklyPlanDialog

@Composable
fun MyStatusRoute(
    onShowToast: (String) -> Unit,
    viewModel: MyStatusViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onBack = LocalOnBack.current

    // Handle UI events (toasts)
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
        onUpdateWeekly = { plan -> viewModel.updateWeeklyPlan(plan, onShowToast) }
    )
}

@Composable
fun MyStatusScreen(
    uiState: MyStatusUiState,
    onToggleAttendance: (Boolean) -> Unit,
    onUpdateDaily: (Boolean, Boolean, Boolean) -> Unit,
    onUpdateWeekly: (WeeklyDietPlanRequest) -> Unit
) {
    var showWeeklyDialog by remember { mutableStateOf(false) }

    // Edit mode state - reset when daily status changes (e.g. after successful update)
    var isEditing by remember(uiState.dailyStatus) { mutableStateOf(false) }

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

            // Attendance Status Card
            item {
                AttendanceStatusCard(
                    isPresent = uiState.attendanceState,
                    isLoading = uiState.attendanceLoading,
                    onToggleAttendance = onToggleAttendance
                )
            }

            // Meal Planning - Only visible if Present (At Hostel)
            if (uiState.attendanceState) {
                // Tomorrow's Meal Plan Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                "Tomorrow's Plan",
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

                                // Local state for pending changes - initialized from DB status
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

                                // Enable toggles only if not confirmed OR (confirmed AND editing)
                                val areTogglesEnabled = !uiState.hasConfirmedToday || isEditing

                                MealToggle("Breakfast", bfItem, bf, areTogglesEnabled) { bf = it }
                                MealToggle("Lunch", lnItem, ln, areTogglesEnabled) { ln = it }
                                MealToggle("Dinner", dnItem, dn, areTogglesEnabled) { dn = it }

                                Spacer(Modifier.height(16.dp))

                                // Confirm / Edit Buttons
                                val hasConfirmed = uiState.hasConfirmedToday
                                val canEdit = uiState.canEdit

                                if (!hasConfirmed || isEditing) {
                                    // Show Confirm Button (Initial or Editing state)
                                    Button(
                                        onClick = {
                                            onUpdateDaily(bf, ln, dn)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (isEditing) "Update Plan" else "Confirm Plan")
                                    }
                                } else {
                                    // Confirmed State
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                                Text("Confirmed")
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

                                        // Confirmation count display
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
                // Optional: Message when absent
                item {
                    Text(
                        text = "Enable attendance to plan your meals for tomorrow.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // Edit Weekly Routine Button (Always Available)
            item {
                OutlinedButton(
                    onClick = { showWeeklyDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Spacer(Modifier.width(8.dp))
                    Text("Edit Weekly Routine")
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    // Weekly Plan Dialog
    if (showWeeklyDialog) {
        WeeklyPlanDialog(
            initialPlan = uiState.weeklyPlan,
            onDismiss = { showWeeklyDialog = false },
            onSubmit = {
                onUpdateWeekly(it)
                showWeeklyDialog = false
            }
        )
    }
}

// ===== REUSABLE COMPONENTS (copied from DailyCountRoute) =====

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
                text = foodName,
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

@Composable
fun WeeklyPlanDialog(
    initialPlan: WeeklyDietPlanRequest?,
    onDismiss: () -> Unit,
    onSubmit: (WeeklyDietPlanRequest) -> Unit
) {
    // State for all 7 days * 3 meals
    var monBf by remember(initialPlan) { mutableStateOf(initialPlan?.mon_bf ?: false) }
    var monLn by remember(initialPlan) { mutableStateOf(initialPlan?.mon_ln ?: false) }
    var monDn by remember(initialPlan) { mutableStateOf(initialPlan?.mon_dn ?: false) }

    var tueBf by remember(initialPlan) { mutableStateOf(initialPlan?.tue_bf ?: false) }
    var tueLn by remember(initialPlan) { mutableStateOf(initialPlan?.tue_ln ?: false) }
    var tueDn by remember(initialPlan) { mutableStateOf(initialPlan?.tue_dn ?: false) }

    var wedBf by remember(initialPlan) { mutableStateOf(initialPlan?.wed_bf ?: false) }
    var wedLn by remember(initialPlan) { mutableStateOf(initialPlan?.wed_ln ?: false) }
    var wedDn by remember(initialPlan) { mutableStateOf(initialPlan?.wed_dn ?: false) }

    var thuBf by remember(initialPlan) { mutableStateOf(initialPlan?.thu_bf ?: false) }
    var thuLn by remember(initialPlan) { mutableStateOf(initialPlan?.thu_ln ?: false) }
    var thuDn by remember(initialPlan) { mutableStateOf(initialPlan?.thu_dn ?: false) }

    var friBf by remember(initialPlan) { mutableStateOf(initialPlan?.fri_bf ?: false) }
    var friLn by remember(initialPlan) { mutableStateOf(initialPlan?.fri_ln ?: false) }
    var friDn by remember(initialPlan) { mutableStateOf(initialPlan?.fri_dn ?: false) }

    var satBf by remember(initialPlan) { mutableStateOf(initialPlan?.sat_bf ?: false) }
    var satLn by remember(initialPlan) { mutableStateOf(initialPlan?.sat_ln ?: false) }
    var satDn by remember(initialPlan) { mutableStateOf(initialPlan?.sat_dn ?: false) }

    var sunBf by remember(initialPlan) { mutableStateOf(initialPlan?.sun_bf ?: false) }
    var sunLn by remember(initialPlan) { mutableStateOf(initialPlan?.sun_ln ?: false) }
    var sunDn by remember(initialPlan) { mutableStateOf(initialPlan?.sun_dn ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Weekly Routine") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Day", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Text("BF", Modifier.width(40.dp), fontWeight = FontWeight.Bold)
                        Text("LN", Modifier.width(40.dp), fontWeight = FontWeight.Bold)
                        Text("DN", Modifier.width(40.dp), fontWeight = FontWeight.Bold)
                    }
                }
                item { DayRow("Mon", monBf, monLn, monDn) { b, l, d -> monBf = b; monLn = l; monDn = d } }
                item { DayRow("Tue", tueBf, tueLn, tueDn) { b, l, d -> tueBf = b; tueLn = l; tueDn = d } }
                item { DayRow("Wed", wedBf, wedLn, wedDn) { b, l, d -> wedBf = b; wedLn = l; wedDn = d } }
                item { DayRow("Thu", thuBf, thuLn, thuDn) { b, l, d -> thuBf = b; thuLn = l; thuDn = d } }
                item { DayRow("Fri", friBf, friLn, friDn) { b, l, d -> friBf = b; friLn = l; friDn = d } }
                item { DayRow("Sat", satBf, satLn, satDn) { b, l, d -> satBf = b; satLn = l; satDn = d } }
                item { DayRow("Sun", sunBf, sunLn, sunDn) { b, l, d -> sunBf = b; sunLn = l; sunDn = d } }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSubmit(
                    WeeklyDietPlanRequest(
                        userId = "", // Handled by ViewModel
                        mon_bf = monBf, mon_ln = monLn, mon_dn = monDn,
                        tue_bf = tueBf, tue_ln = tueLn, tue_dn = tueDn,
                        wed_bf = wedBf, wed_ln = wedLn, wed_dn = wedDn,
                        thu_bf = thuBf, thu_ln = thuLn, thu_dn = thuDn,
                        fri_bf = friBf, fri_ln = friLn, fri_dn = friDn,
                        sat_bf = satBf, sat_ln = satLn, sat_dn = satDn,
                        sun_bf = sunBf, sun_ln = sunLn, sun_dn = sunDn
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DayRow(
    day: String,
    bf: Boolean,
    ln: Boolean,
    dn: Boolean,
    onChange: (Boolean, Boolean, Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(day, Modifier.weight(1f))
        Checkbox(checked = bf, onCheckedChange = { onChange(it, ln, dn) }, modifier = Modifier.width(40.dp))
        Checkbox(checked = ln, onCheckedChange = { onChange(bf, it, dn) }, modifier = Modifier.width(40.dp))
        Checkbox(checked = dn, onCheckedChange = { onChange(bf, ln, it) }, modifier = Modifier.width(40.dp))
    }
}
