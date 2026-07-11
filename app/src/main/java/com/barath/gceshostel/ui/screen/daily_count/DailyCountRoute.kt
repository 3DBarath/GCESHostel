package com.barath.gceshostel.ui.screen.daily_count

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.common.dto.WeeklyDietPlanRequest

@Composable
fun WeeklyPlanDialog(
    initialPlan: WeeklyDietPlanRequest?,
    isLoading: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: (WeeklyDietPlanRequest) -> Unit
) {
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
            val isChanged = initialPlan == null ||
                    monBf != initialPlan.mon_bf || monLn != initialPlan.mon_ln || monDn != initialPlan.mon_dn ||
                    tueBf != initialPlan.tue_bf || tueLn != initialPlan.tue_ln || tueDn != initialPlan.tue_dn ||
                    wedBf != initialPlan.wed_bf || wedLn != initialPlan.wed_ln || wedDn != initialPlan.wed_dn ||
                    thuBf != initialPlan.thu_bf || thuLn != initialPlan.thu_ln || thuDn != initialPlan.thu_dn ||
                    friBf != initialPlan.fri_bf || friLn != initialPlan.fri_ln || friDn != initialPlan.fri_dn ||
                    satBf != initialPlan.sat_bf || satLn != initialPlan.sat_ln || satDn != initialPlan.sat_dn ||
                    sunBf != initialPlan.sun_bf || sunLn != initialPlan.sun_ln || sunDn != initialPlan.sun_dn

            LoadingButton(
                onClick = {
                    onSubmit(
                        WeeklyDietPlanRequest(
                            userId = "",
                            mon_bf = monBf, mon_ln = monLn, mon_dn = monDn,
                            tue_bf = tueBf, tue_ln = tueLn, tue_dn = tueDn,
                            wed_bf = wedBf, wed_ln = wedLn, wed_dn = wedDn,
                            thu_bf = thuBf, thu_ln = thuLn, thu_dn = thuDn,
                            fri_bf = friBf, fri_ln = friLn, fri_dn = friDn,
                            sat_bf = satBf, sat_ln = satLn, sat_dn = satDn,
                            sun_bf = sunBf, sun_ln = sunLn, sun_dn = sunDn
                        )
                    )
                },
                loading = isLoading,
                enabled = isChanged
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) { Text("Cancel") }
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