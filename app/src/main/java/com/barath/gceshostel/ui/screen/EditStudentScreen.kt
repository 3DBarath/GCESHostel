package com.barath.gceshostel.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AdminLevel
import com.barath.gceshostel.ui.screen.daily_count.WeeklyPlanDialog
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.viewmodel.StudentDetailViewModel
import com.barath.gceshostel.ui.screen.token.FoodTile

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditStudentScreen(
    studentId: String,
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: StudentDetailViewModel = hiltViewModel()
) {

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val studentDetails = uiState.selectedStudent

    val cardColors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    val cardShape = RoundedCornerShape(24.dp)

    var showWeeklyDialog by remember { mutableStateOf(false) }
    var showDisableDialog by remember { mutableStateOf(false) }
    var localAttendance by remember { mutableStateOf(false) }
    var isInitialized by remember { mutableStateOf(false) }

    LaunchedEffect(studentId) {
        viewModel.loadStudentDetails(studentId)
    }

    LaunchedEffect(studentDetails) {
        if (studentDetails != null && !isInitialized) {
            localAttendance = studentDetails.attendance
            isInitialized = true
        } else if (studentDetails == null && !uiState.isLoading && isInitialized) {
            onShowToast("Student not found.")
            onNavigateBack()
        }
    }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            onShowToast(it)
            viewModel.clearMessages()
            showWeeklyDialog = false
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
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(studentDetails?.name ?: "Loading...", style = MaterialTheme.typography.titleMedium)
                            if (studentDetails?.adminLevel != "NONE") {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = "Admin",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        val displayId = com.barath.gceshostel.ui.util.formatDisplayId(studentDetails?.registerNumber, studentDetails?.id)
                        if (displayId.isNotBlank()) {
                            Text(
                                displayId,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },


                )
        }
    ) { padding ->
        if (uiState.isLoading || !isInitialized) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (studentDetails != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                Card(colors = cardColors, shape = cardShape) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeader("Personal Details", Icons.Default.Badge)

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DetailItem("Dept", studentDetails.dept)
                            DetailItem("Year", studentDetails.year.toString())
                            DetailItem("Gender", studentDetails.gender)
                            DetailItem("Last Login", studentDetails.lastLoginTime?.take(10) ?: "Never")
                        }
                    }
                }

                var nextDayBf by remember(studentDetails) { mutableStateOf(studentDetails.next_day_bf) }
                var nextDayLn by remember(studentDetails) { mutableStateOf(studentDetails.next_day_ln) }
                var nextDayDn by remember(studentDetails) { mutableStateOf(studentDetails.next_day_dn) }

                val hasAttendanceChanged = localAttendance != studentDetails.attendance
                val hasMealsChanged = nextDayBf != studentDetails.next_day_bf ||
                        nextDayLn != studentDetails.next_day_ln ||
                        nextDayDn != studentDetails.next_day_dn

                Card(colors = cardColors, shape = cardShape) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        SectionHeader("Daily Management", Icons.Default.Today)


                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = { Text("Hostel Presence", style = MaterialTheme.typography.bodyLarge) },
                            trailingContent = {
                                Switch(checked = localAttendance, onCheckedChange = { localAttendance = it })
                            }
                        )

                        if (hasAttendanceChanged) {
                            LoadingButton(
                                onClick = {
                                    viewModel.updateStudentAttendance(studentId, localAttendance)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                loading = uiState.isLoading
                            ) {
                                Text("Confirm Attendance")
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))


                        if (localAttendance) {
                            Text(studentDetails.planLabel ?: "Tomorrow's Plan", style = MaterialTheme.typography.labelLarge)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                MealChip("Breakfast", nextDayBf) { nextDayBf = !nextDayBf }
                                MealChip("Lunch", nextDayLn) { nextDayLn = !nextDayLn }
                                MealChip("Dinner", nextDayDn) { nextDayDn = !nextDayDn }
                            }

                             if (hasMealsChanged) {
                                LoadingButton(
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
                                    shape = RoundedCornerShape(12.dp),
                                    loading = uiState.isLoading
                                ) {
                                    Icon(Icons.Default.Save, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Update ${studentDetails.planLabel ?: "Tomorrow's Plan"}")
                                }
                            }
                        } else {
                            Text(
                                "Marked as Absent. Meal plan updates disabled.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                            )
                        }

                        if (studentDetails.hasConfirmedToday) {
                            Text(
                                "✓ Confirmed for Today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Card(colors = cardColors, shape = cardShape) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeader("Weekly Schedule", Icons.Default.CalendarMonth)
                        InfoRow("Total Weekly Meals", "${studentDetails.weeklyFoodCount} meals")

                        OutlinedButton(
                            onClick = { showWeeklyDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.EditCalendar, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Adjust Full Weekly Plan")
                        }
                    }
                }

                Card(colors = cardColors, shape = cardShape) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        SectionHeader("Token Subscriptions", Icons.Default.Fastfood)

                        if (uiState.availableTokens.isEmpty()) {
                            Text(
                                "No tokens available in the system.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            uiState.availableTokens.chunked(2).forEach { rowTokens ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowTokens.forEach { token ->
                                        val isTaken = studentDetails.active_tokens.contains(token.key)
                                        val isAlways = studentDetails.permanent_tokens.contains(token.key)
                                        val isMainLoading = uiState.loadingTokens.contains(token.key)
                                        val isBadgeLoading = uiState.loadingAlwaysTokens.contains(token.key)

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(IntrinsicSize.Min)
                                        ) {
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
                                                onToggleTaken = { take ->
                                                    viewModel.toggleStudentToken(
                                                        studentId = studentDetails.id,
                                                        tokenKey = token.key,
                                                        isTaken = take,
                                                        isAlways = isAlways,
                                                        isAlwaysToggle = false
                                                    )
                                                },
                                                onToggleAlways = { always ->
                                                    viewModel.toggleStudentToken(
                                                        studentId = studentDetails.id,
                                                        tokenKey = token.key,
                                                        isTaken = isTaken,
                                                        isAlways = always,
                                                        isAlwaysToggle = true
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (uiState.userRole == "HEAD" || uiState.userRole == "DEV_ADMIN" || uiState.userRole == "HEAD_DEPT") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                        shape = cardShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            SectionHeader("Administrative Control", Icons.Default.AdminPanelSettings)


                            if (uiState.userRole == "HEAD" || uiState.userRole == "DEV_ADMIN" || uiState.userRole == "HEAD_DEPT") {
                                var isAdminExpanded by remember { mutableStateOf(false) }
                                val targetAdminLevel = AdminLevel.fromString(studentDetails.adminLevel ?: "NONE")
                                val currentAdminLevel = AdminLevel.fromString(uiState.userRole)
                                val canEditRole = if (currentAdminLevel == AdminLevel.DEV_ADMIN) {
                                    true
                                } else {
                                    currentAdminLevel.priority > targetAdminLevel.priority &&
                                            targetAdminLevel != AdminLevel.HEAD && targetAdminLevel != AdminLevel.DEV_ADMIN
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            "Current Role",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = targetAdminLevel.displayName,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                    if (canEditRole) {
                                        IconButton(onClick = { isAdminExpanded = !isAdminExpanded }) {
                                            Icon(
                                                if (isAdminExpanded) Icons.Default.ExpandLess else Icons.Default.Edit,
                                                "Edit Role"
                                            )
                                        }
                                    }
                                }

                                AnimatedVisibility(visible = isAdminExpanded && canEditRole) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )

                                        var selectedRole by remember(studentDetails) { mutableStateOf(studentDetails.adminLevel) }

                                        val availableRoles = if (uiState.userRole == "DEV_ADMIN") {
                                            AdminLevel.entries.toList()
                                        } else if (uiState.userRole == "HEAD") {
                                            AdminLevel.entries.filter { it.name != "HEAD" && it.name != "DEV_ADMIN" }
                                        } else {
                                            listOf(AdminLevel.NONE, AdminLevel.NORMAL)
                                        }

                                        availableRoles.forEach { role ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                RadioButton(
                                                    selected = selectedRole == role.name,
                                                    onClick = { selectedRole = role.name }
                                                )
                                                Text(
                                                    text = role.displayName, style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                        }

                                        if (selectedRole != studentDetails.adminLevel) {
                                            LoadingButton(
                                                onClick = {
                                                    viewModel.updateUserRole(
                                                        studentId,
                                                        AdminLevel.valueOf(selectedRole!!)
                                                    )
                                                    isAdminExpanded = false
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp),
                                                loading = uiState.isLoading
                                            ) {
                                                Text("Save Role Change")
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }


                            val statusColor =
                                if (studentDetails.isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Account Status", style = MaterialTheme.typography.bodyLarge)
                                AssistChip(
                                    onClick = { },
                                    label = { Text(if (studentDetails.isEnabled) "ACTIVE" else "DISABLED") },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = statusColor,
                                        labelColor = Color.White
                                    ),
                                    border = null
                                )
                            }

                            if (!studentDetails.isEnabled) {
                                studentDetails.disableReason?.let { InfoRow("Reason", it) }
                                studentDetails.disabledUntil?.let { InfoRow("Until", it.take(10)) }
                            }

                            LoadingButton(
                                onClick = { showDisableDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (studentDetails.isEnabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                ),
                                loading = uiState.isLoading
                            ) {
                                Icon(
                                    if (studentDetails.isEnabled) Icons.Default.Block else Icons.Default.CheckCircle,
                                    null,
                                    Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (studentDetails.isEnabled) "Disable Account" else "Enable Account")
                            }
                        }
                    }


                }
                Spacer(Modifier.height(40.dp))
            }
        }
    }


    if (showWeeklyDialog && studentDetails != null) {
        WeeklyPlanDialog(
            initialPlan = studentDetails.weeklyPlan,
            isLoading = uiState.isLoading,
            onDismiss = { showWeeklyDialog = false },
            onSubmit = { plan ->
                viewModel.updateStudentWeeklyPlan(studentId, plan)
                // Dialog will be closed by effect if we want, or manually here
                // But it's better to keep it open while loading if we show loading inside it
            }
        )
    }

    if (showDisableDialog && studentDetails != null) {
        DisableUserDialog(
            isEnabled = studentDetails.isEnabled,
            isLoading = uiState.isLoading,
            onDismiss = { showDisableDialog = false },
            onConfirm = { enabled, option, date, reason ->
                viewModel.toggleUserStatus(studentDetails.id, enabled, option, date, reason)
                showDisableDialog = false
            }
        )
    }
}

@Composable
fun SectionHeader(title: String, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun DetailItem(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
}


@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}


@Composable
fun MealChip(label: String, isSelected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisableUserDialog(
    isEnabled: Boolean,
    isLoading: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (Boolean, com.barath.common.dto.DisableOption?, String?, String?) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    var selectedOption by remember { mutableStateOf(com.barath.common.dto.DisableOption.UNTIL_CHANGED) }

    var showDatePicker by remember { mutableStateOf(false) }
    var selectedDateIso by remember { mutableStateOf<String?>(null) }

    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis() + 86400000)

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val instant = java.time.Instant.ofEpochMilli(millis)
                        val zdt = java.time.ZonedDateTime.ofInstant(instant, java.time.ZoneId.systemDefault())
                        selectedDateIso = zdt.withHour(23).withMinute(59).toString()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            }
        ) { DatePicker(state = datePickerState) }
    }

    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        onDismissRequest = onDismiss,
        title = { Text(if (isEnabled) "Disable User" else "Enable User") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isEnabled) {
                    Text("Duration:")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedOption == com.barath.common.dto.DisableOption.UNTIL_CHANGED,
                            onClick = { selectedOption = com.barath.common.dto.DisableOption.UNTIL_CHANGED })
                        Text("Until Manual Re-enable")
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedOption == com.barath.common.dto.DisableOption.CUSTOM,
                            onClick = {
                                selectedOption = com.barath.common.dto.DisableOption.CUSTOM; showDatePicker = true
                            })
                        Text("Custom Date ${selectedDateIso?.take(10) ?: ""}")
                    }
                } else {
                    Text("Re-enable this student's account access?")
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
            LoadingButton(onClick = {
                onConfirm(
                    !isEnabled,
                    if (isEnabled) selectedOption else null,
                    if (isEnabled) selectedDateIso else null,
                    reason.ifBlank { null })
            }, loading = isLoading, enabled = !isLoading) {
                Text(if (isEnabled) "Disable" else "Enable")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
