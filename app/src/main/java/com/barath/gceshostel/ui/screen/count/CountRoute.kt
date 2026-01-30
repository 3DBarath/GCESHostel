package com.barath.gceshostel.ui.screen.count

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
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

@Composable
fun CountRoute(onShowToast: (String) -> Unit) {
    val viewModel: CountViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    CountScreen(
        uiState = uiState,
        onUpdateDaily = { bf, ln, dn -> viewModel.updateNextDayStatus(bf, ln, dn) { onShowToast(it) } },
        onUpdateWeekly = { plan -> viewModel.updateWeeklyPlan(plan) { onShowToast(it) } } // Callback can be added later
    )
}

@Composable
fun CountScreen(
    uiState: CountUiState,
    onUpdateDaily: (Boolean, Boolean, Boolean) -> Unit,
    onUpdateWeekly: (WeeklyDietPlanRequest) -> Unit
) {
    var showWeeklyDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = NavBackTopBar("Smart Food Planning", LocalOnBack.current)
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Tomorrow's Status Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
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

                    if (uiState.loading && uiState.dailyStatus == null) {
                        CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                    } else {
                        val status = uiState.dailyStatus
                        val bf = status?.next_day_bf ?: false
                        val ln = status?.next_day_ln ?: false
                        val dn = status?.next_day_dn ?: false

                        MealToggle("Breakfast", bf) { onUpdateDaily(it, ln, dn) }
                        MealToggle("Lunch", ln) { onUpdateDaily(bf, it, dn) }
                        MealToggle("Dinner", dn) { onUpdateDaily(bf, ln, it) }
                    }
                }
            }

            // Weekly Routine Button
            OutlinedButton(
                onClick = { showWeeklyDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Edit, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Edit Weekly Routine")
            }
        }
    }

    if (showWeeklyDialog) {
        WeeklyPlanDialog(
            onDismiss = { showWeeklyDialog = false },
            onSubmit = {
                onUpdateWeekly(it)
                showWeeklyDialog = false
            }
        )
    }
}

@Composable
fun MealToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun WeeklyPlanDialog(
    onDismiss: () -> Unit,
    onSubmit: (WeeklyDietPlanRequest) -> Unit
) {
    // State for all 7 days * 3 meals
    var monBf by remember { mutableStateOf(false) }
    var monLn by remember { mutableStateOf(false) }
    var monDn by remember { mutableStateOf(false) }

    var tueBf by remember { mutableStateOf(false) }
    var tueLn by remember { mutableStateOf(false) }
    var tueDn by remember { mutableStateOf(false) }

    var wedBf by remember { mutableStateOf(false) }
    var wedLn by remember { mutableStateOf(false) }
    var wedDn by remember { mutableStateOf(false) }

    var thuBf by remember { mutableStateOf(false) }
    var thuLn by remember { mutableStateOf(false) }
    var thuDn by remember { mutableStateOf(false) }

    var friBf by remember { mutableStateOf(false) }
    var friLn by remember { mutableStateOf(false) }
    var friDn by remember { mutableStateOf(false) }

    var satBf by remember { mutableStateOf(false) }
    var satLn by remember { mutableStateOf(false) }
    var satDn by remember { mutableStateOf(false) }

    var sunBf by remember { mutableStateOf(false) }
    var sunLn by remember { mutableStateOf(false) }
    var sunDn by remember { mutableStateOf(false) }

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