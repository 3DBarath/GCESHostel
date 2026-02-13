package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AdminLevel
import com.barath.gceshostel.ui.screen.daily_count.WeeklyPlanDialog
import com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditStudentScreen(
    studentId: String,
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: ManageUsersViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showWeeklyDialog by remember { mutableStateOf(false) }
    var localAttendance by remember { mutableStateOf(false) }
    var isInitialized by remember { mutableStateOf(false) }

    // Fetch student details
    LaunchedEffect(Unit) {
        viewModel.loadStudentDetails(studentId)
    }

    val studentDetails = uiState.selectedStudent

    LaunchedEffect(studentDetails) {
        if (studentDetails != null && !isInitialized) {
            localAttendance = studentDetails.attendance
            isInitialized = true
        } else if (studentDetails == null && !uiState.studentDetailsLoading && isInitialized) {
            onShowToast("Student not found.")
            onNavigateBack()
        }
    }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            onShowToast(it)
            viewModel.clearMessages()
            // Reload student details after successful update
            viewModel.loadStudentDetails(studentId)
        }
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            onShowToast(it)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (studentDetails != null) "Edit ${studentDetails.id}" else "Edit Student") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        if (uiState.studentDetailsLoading || !isInitialized) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (studentDetails != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState()) // Scroll state added here
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Read-only Student Information Card
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Student Information",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        InfoRow("Name", studentDetails.name)
                        InfoRow("ID", studentDetails.id)
                        InfoRow("Year", studentDetails.year.toString())
                        InfoRow("Department", studentDetails.dept)
                        InfoRow("Gender", studentDetails.gender)
                        studentDetails.lastLoginTime?.let {
                            InfoRow("Last Login", it)
                        }
                    }
                }

                // Attendance Card
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Attendance Status",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("At Hostel", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = localAttendance,
                                onCheckedChange = { localAttendance = it }
                            )
                        }

                        Button(
                            onClick = {
                                viewModel.updateStudentAttendance(studentId, localAttendance)
                            },
                            enabled = !uiState.isLoading && localAttendance != studentDetails.attendance,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                            } else {
                                Icon(Icons.Default.Save, "Save", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                            }
                            Text("Update Attendance")
                        }
                    }
                }

                // Weekly Food Plan Card
                var nextDayBf by remember(studentDetails) { mutableStateOf(studentDetails.next_day_bf) }
                var nextDayLn by remember(studentDetails) { mutableStateOf(studentDetails.next_day_ln) }
                var nextDayDn by remember(studentDetails) { mutableStateOf(studentDetails.next_day_dn) }

                val mealsChanged = nextDayBf != studentDetails.next_day_bf ||
                        nextDayLn != studentDetails.next_day_ln ||
                        nextDayDn != studentDetails.next_day_dn

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Weekly Food Plan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        InfoRow("Weekly Meals", "${studentDetails.weeklyFoodCount} meals")

                        // Tomorrow's plan display
                        Text(
                            "Tomorrow's Plan (Tap to Edit)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.7f)
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            MealChip(
                                label = "BF",
                                isSelected = nextDayBf,
                                onClick = { nextDayBf = !nextDayBf }
                            )
                            MealChip(
                                label = "LN",
                                isSelected = nextDayLn,
                                onClick = { nextDayLn = !nextDayLn }
                            )
                            MealChip(
                                label = "DN",
                                isSelected = nextDayDn,
                                onClick = { nextDayDn = !nextDayDn }
                            )
                        }

                        // Save button for tomorrow's plan
                        if (mealsChanged) {
                            Button(
                                onClick = {
                                    viewModel.updateStudentNextDayMeals(
                                        studentId = studentDetails.id,
                                        nextDayMeals = com.barath.common.dto.DailyStatusRequest(
                                            userId = studentDetails.id,
                                            next_day_bf = nextDayBf,
                                            next_day_ln = nextDayLn,
                                            next_day_dn = nextDayDn
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !uiState.isLoading
                            ) {
                                Icon(Icons.Default.Check, "Save", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Save Tomorrow's Plan")
                            }
                        }

                        if (studentDetails.hasConfirmedToday) {
                            Text(
                                "✓ Confirmed Today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        OutlinedButton(
                            onClick = { showWeeklyDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Edit, "Edit", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Edit Weekly Plan")
                        }
                    }
                }

                // Role Management (if HEAD)
                if (uiState.userRole == "HEAD") {
                    var selectedRole by remember { mutableStateOf(studentDetails.adminLevel) }

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Role Management",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            val roles = AdminLevel.entries
                                .filter { it.name != "HEAD" }
                                .map { it.toString() }

                            roles.forEach { role ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    RadioButton(
                                        selected = selectedRole == role,
                                        onClick = { selectedRole = role }
                                    )
                                    Text(
                                        text = when (role) {
                                            "NONE" -> "Student (None)"
                                            "HEAD_DEPT" -> "Dept Rep"
                                            "NORMAL" -> "Mess Committee"
                                            else -> role
                                        },
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }

                            if (selectedRole != studentDetails.adminLevel) {
                                Button(
                                    onClick = {
                                        try {
                                            val enumRole = AdminLevel.valueOf(selectedRole)
                                            viewModel.updateUserRole(studentId, enumRole)
                                        } catch (e: Exception) {
                                            onShowToast("Invalid Role Selected: ${e.message}")
                                        }
                                    },
                                    enabled = !uiState.isLoading,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.VerifiedUser, "Update", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Update Role")
                                }
                            }
                        }
                    }
                }

                // Account Status Management
                if (uiState.userRole == "HEAD" || uiState.userRole == "HEAD_DEPT") {
                    var showDisableDialog by remember { mutableStateOf(false) }

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (studentDetails.isEnabled)
                                MaterialTheme.colorScheme.surfaceVariant
                            else
                                MaterialTheme.colorScheme.errorContainer
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Account Status",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (studentDetails.isEnabled)
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    else
                                        MaterialTheme.colorScheme.onErrorContainer
                                )

                                AssistChip(
                                    onClick = { },
                                    label = { Text(if (studentDetails.isEnabled) "ACTIVE" else "DISABLED") },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = if (studentDetails.isEnabled)
                                            MaterialTheme.colorScheme.primaryContainer
                                        else
                                            MaterialTheme.colorScheme.error
                                    ),
                                    border = null
                                )
                            }

                            if (!studentDetails.isEnabled) {
                                val reason = studentDetails.disableReason
                                if (!reason.isNullOrBlank()) {
                                    InfoRow("Reason", reason)
                                }
                                val until = studentDetails.disabledUntil
                                if (!until.isNullOrBlank()) {
                                    InfoRow(
                                        "Disabled Until",
                                        com.barath.gceshostel.ui.util.DisabledUserHelper.formatDateTime(until)
                                    )
                                } else {
                                    InfoRow("Duration", "Indefinite (Until Changed)")
                                }
                            }

                            Button(
                                onClick = { showDisableDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (studentDetails.isEnabled)
                                        MaterialTheme.colorScheme.error
                                    else
                                        MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    if (studentDetails.isEnabled) Icons.Default.Block else Icons.Default.CheckCircle,
                                    "Toggle",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (studentDetails.isEnabled) "Disable Account" else "Enable Account")
                            }
                        }
                    }

                    if (showDisableDialog) {
                        DisableUserDialog(
                            isEnabled = studentDetails.isEnabled,
                            onDismiss = { showDisableDialog = false },
                            onConfirm = { enabled, option, date, reason ->
                                viewModel.toggleUserStatus(
                                    targetUserId = studentDetails.id,
                                    enabled = enabled,
                                    disableOption = option,
                                    customDate = date,
                                    reason = reason
                                )
                                showDisableDialog = false
                            }
                        )
                    }
                }

                // Extra spacer at bottom for comfortable scrolling
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    // Weekly Plan Dialog
    if (showWeeklyDialog && studentDetails != null) {
        WeeklyPlanDialog(
            initialPlan = null, // We'll need to fetch the actual weekly plan
            onDismiss = { showWeeklyDialog = false },
            onSubmit = { plan ->
                viewModel.updateStudentWeeklyPlan(studentId, plan)
                showWeeklyDialog = false
            }
        )
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun MealChip(label: String, isSelected: Boolean, onClick: () -> Unit = {}) {
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        enabled = true,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisableUserDialog(
    isEnabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Boolean, com.barath.common.dto.DisableOption?, String?, String?) -> Unit
) {
    // If currently enabled, we are disabling.
    // If currently disabled, we are enabling.
    val isDisabling = isEnabled
    var reason by remember { mutableStateOf("") }
    var selectedOption by remember { mutableStateOf(com.barath.common.dto.DisableOption.UNTIL_CHANGED) }

    // For Custom Date Picker
    var showDatePicker by remember { mutableStateOf(false) }
    // Store generated date string here
    var selectedDateIso by remember { mutableStateOf<String?>(null) }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = System.currentTimeMillis() + 86400000 // Default tomorrow
    )

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = {
                showDatePicker = false
                // key logic: if cancelled, revert to UNTIL_CHANGED or keep existing?
                if (selectedDateIso == null) selectedOption = com.barath.common.dto.DisableOption.UNTIL_CHANGED
            },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        // Convert to LocalDateTime ISO string
                        // We'll just set time to end of day (23:59:59) roughly? 
                        // Or just use the timestamp and convert on backend?
                        // Backend expects ISO-8601 string.
                        // Simple approach: Use instant.
                        val instant = java.time.Instant.ofEpochMilli(millis)
                        // Add one day to make it inclusive/end of day? 
                        // Or just use the date.
                        // Let's assume standard ISO format.
                        val zdt = java.time.ZonedDateTime.ofInstant(instant, java.time.ZoneId.systemDefault())
                        // Add 23h 59m if it's midnight?
                        val endOfDay = zdt.withHour(23).withMinute(59).withSecond(59)
                        selectedDateIso = endOfDay.toLocalDateTime().toString() // "2023-10-27T23:59:59"
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDatePicker = false
                    if (selectedDateIso == null) selectedOption = com.barath.common.dto.DisableOption.UNTIL_CHANGED
                }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isDisabling) "Disable User" else "Enable User") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isDisabling) {
                    Text("Select Duration:")

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedOption == com.barath.common.dto.DisableOption.UNTIL_CHANGED,
                            onClick = { selectedOption = com.barath.common.dto.DisableOption.UNTIL_CHANGED }
                        )
                        Text("Indefinitely (Until Enabled)")
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedOption == com.barath.common.dto.DisableOption.CUSTOM,
                            onClick = {
                                selectedOption = com.barath.common.dto.DisableOption.CUSTOM
                                showDatePicker = true
                            }
                        )
                        Text("Custom Date")
                    }

                    if (selectedOption == com.barath.common.dto.DisableOption.CUSTOM && selectedDateIso != null) {
                        Text(
                            "Selected: ${selectedDateIso?.take(10)}", // Show date part
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                } else {
                    Text("Are you sure you want to re-enable this user?")
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isDisabling && selectedOption == com.barath.common.dto.DisableOption.CUSTOM && selectedDateIso == null) {
                        // Show error or just don't click
                        return@Button
                    }
                    onConfirm(
                        !isDisabling, // new enabled state
                        if (isDisabling) selectedOption else null,
                        if (isDisabling) selectedDateIso else null,
                        reason.ifBlank { null }
                    )
                }
            ) {
                Text(if (isDisabling) "Disable" else "Enable")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
