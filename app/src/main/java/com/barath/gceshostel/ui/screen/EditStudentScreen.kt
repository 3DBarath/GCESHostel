package com.barath.gceshostel.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AdminLevel
import com.barath.common.data.canChangeStudentRole
import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.DisableOption
import com.barath.gceshostel.ui.components.HostelSubScreenScaffold
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.PolygonLoader
import com.barath.gceshostel.ui.screen.daily_count.WeeklyPlanDialog
import com.barath.gceshostel.ui.screen.token.FoodTile
import com.barath.gceshostel.ui.theme.Haptics
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.theme.rememberReducedMotion
import com.barath.gceshostel.ui.util.formatDisplayId
import com.barath.gceshostel.ui.viewmodel.StudentDetailViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditStudentScreen(
    studentId: String,
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: StudentDetailViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val view = LocalView.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val studentDetails = uiState.selectedStudent
    // Changing a student (attendance, meals, tokens, role, account status) is for the hostel
    // office; student representatives see this screen read-only. The server enforces the same.
    val canManage = uiState.userRole == "DEV_ADMIN" || uiState.userRole == "STAFF_ADMIN"

    var showWeeklyDialog by rememberSaveable { mutableStateOf(false) }
    var showDisableDialog by rememberSaveable { mutableStateOf(false) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var localAttendance by rememberSaveable { mutableStateOf(false) }
    var nextDayBf by rememberSaveable { mutableStateOf(false) }
    var nextDayLn by rememberSaveable { mutableStateOf(false) }
    var nextDayDn by rememberSaveable { mutableStateOf(false) }
    var isInitialized by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(studentId) {
        viewModel.loadStudentDetails(studentId)
    }

    LaunchedEffect(studentDetails) {
        if (studentDetails != null && !isInitialized) {
            localAttendance = studentDetails.attendance
            nextDayBf = studentDetails.next_day_bf
            nextDayLn = studentDetails.next_day_ln
            nextDayDn = studentDetails.next_day_dn
            isInitialized = true
        } else if (studentDetails == null && !uiState.isLoading && isInitialized) {
            onShowToast("Student not found.")
            onNavigateBack()
        }
    }

    val isDirty = studentDetails != null && isInitialized && (
        localAttendance != studentDetails.attendance ||
            nextDayBf != studentDetails.next_day_bf ||
            nextDayLn != studentDetails.next_day_ln ||
            nextDayDn != studentDetails.next_day_dn
        )

    val handleBack: () -> Unit = {
        if (isDirty) {
            showDiscardDialog = true
        } else {
            onNavigateBack()
        }
    }

    BackHandler(enabled = isDirty) {
        showDiscardDialog = true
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

    val displayId = formatDisplayId(studentDetails?.registerNumber, studentDetails?.id)
    HostelSubScreenScaffold(
        title = studentDetails?.name ?: "Loading student…",
        subtitle = displayId.ifBlank { null },
        onNavBack = handleBack,
        backButtonTestTag = "edit_student_back_button"
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                if (uiState.isLoading || !isInitialized) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        PolygonLoader(color = tokens.brandPrimary)
                    }
                } else if (studentDetails != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .imeNestedScroll()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (!canManage) {
                            Surface(
                                shape = ShapeInnerSlot,
                                color = tokens.tonalWellFill,
                                border = BorderStroke(1.dp, tokens.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("edit_student_view_only_notice")
                            ) {
                                Text(
                                    text = "The hostel office manages student details and tokens in GCES Office.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.subtitleInk,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }

                        Surface(
                            color = tokens.cardSurface,
                            shape = ShapeBentoTile,
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                SectionHeader("Academic Identity", Icons.Default.Badge, tokens)

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    BentoMetadataChip("Department", studentDetails.dept.ifBlank { "N/A" }, tokens)
                                    BentoMetadataChip("Academic Year", "${studentDetails.year} Year", tokens)
                                    BentoMetadataChip("Gender", studentDetails.gender, tokens)
                                    BentoMetadataChip("Last Login", studentDetails.lastLoginTime?.take(10) ?: "Never", tokens)
                                }
                            }
                        }

                        val hasAttendanceChanged = localAttendance != studentDetails.attendance
                        val hasMealsChanged = nextDayBf != studentDetails.next_day_bf ||
                            nextDayLn != studentDetails.next_day_ln ||
                            nextDayDn != studentDetails.next_day_dn

                        Surface(
                            color = tokens.cardSurface,
                            shape = ShapeBentoTile,
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                SectionHeader("Hostel Presence & Meals", Icons.Default.Today, tokens)

                                Surface(
                                    shape = ShapeInnerSlot,
                                    color = tokens.tonalWellFill,
                                    border = BorderStroke(1.dp, tokens.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Hostel Presence",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = tokens.headingInk
                                            )
                                            Text(
                                                text = if (localAttendance) "Registered in campus" else "Outside campus / On leave",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.subtitleInk
                                            )
                                        }

                                        Switch(
                                            checked = localAttendance,
                                            enabled = canManage,
                                            onCheckedChange = {
                                                Haptics.toggle(view, it)
                                                localAttendance = it
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = tokens.onBrandPrimary,
                                                checkedTrackColor = tokens.brandPrimary,
                                                uncheckedThumbColor = tokens.subtitleInk,
                                                uncheckedTrackColor = tokens.cardSurface
                                            ),
                                            modifier = Modifier.testTag("edit_student_presence_switch")
                                        )
                                    }
                                }

                                if (hasAttendanceChanged) {
                                    LoadingButton(
                                        onClick = { viewModel.updateStudentAttendance(studentId, localAttendance) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("edit_student_confirm_attendance"),
                                        shape = ShapePill,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = tokens.brandPrimary,
                                            contentColor = tokens.onBrandPrimary
                                        ),
                                        loading = uiState.isLoading
                                    ) {
                                        Text("Confirm Attendance State", fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (localAttendance) {
                                    Text(
                                        text = studentDetails.planLabel ?: "Tomorrow's Meal Permissions",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.brandPrimary
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TactileSpringMealChip(
                                            label = "Breakfast",
                                            isSelected = nextDayBf,
                                            tokens = tokens,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("edit_student_meal_bf"),
                                            onClick = { if (canManage) nextDayBf = !nextDayBf }
                                        )
                                        TactileSpringMealChip(
                                            label = "Lunch",
                                            isSelected = nextDayLn,
                                            tokens = tokens,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("edit_student_meal_ln"),
                                            onClick = { if (canManage) nextDayLn = !nextDayLn }
                                        )
                                        TactileSpringMealChip(
                                            label = "Dinner",
                                            isSelected = nextDayDn,
                                            tokens = tokens,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("edit_student_meal_dn"),
                                            onClick = { if (canManage) nextDayDn = !nextDayDn }
                                        )
                                    }

                                    if (hasMealsChanged) {
                                        LoadingButton(
                                            onClick = {
                                                viewModel.updateStudentNextDayMeals(
                                                    studentId = studentDetails.id,
                                                    nextDayMeals = DailyStatusRequest(
                                                        userId = studentDetails.id,
                                                        next_day_bf = nextDayBf,
                                                        next_day_ln = nextDayLn,
                                                        next_day_dn = nextDayDn
                                                    )
                                                )
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("edit_student_update_meals"),
                                            shape = ShapePill,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = tokens.brandPrimary,
                                                contentColor = tokens.onBrandPrimary
                                            ),
                                            loading = uiState.isLoading
                                        ) {
                                            Icon(Icons.Default.Save, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Update ${studentDetails.planLabel ?: "Meal Plan"}", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    Surface(
                                        shape = ShapeInnerSlot,
                                        color = tokens.tonalWellFill,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Marked as absent. Daily meal plan modification disabled.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.subtitleInk,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                }

                                if (studentDetails.hasConfirmedToday) {
                                    Surface(
                                        shape = ShapePill,
                                        color = tokens.successBg
                                    ) {
                                        Text(
                                            text = "Confirmed by Student for Today",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = tokens.successInk,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            color = tokens.cardSurface,
                            shape = ShapeBentoTile,
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                SectionHeader("Weekly Schedule", Icons.Default.CalendarMonth, tokens)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Total Weekly Subscribed Meals",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.subtitleInk
                                    )
                                    Text(
                                        text = "${studentDetails.weeklyFoodCount} meals",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.headingInk
                                    )
                                }

                                if (canManage) Surface(
                                    onClick = { showWeeklyDialog = true },
                                    shape = ShapePill,
                                    color = tokens.brandContainerActive,
                                    border = BorderStroke(1.dp, tokens.brandPrimary.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("edit_student_weekly_plan_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.EditCalendar,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = tokens.onBrandContainerActive
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "Adjust Full Weekly Plan",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.onBrandContainerActive
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            color = tokens.cardSurface,
                            shape = ShapeBentoTile,
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                SectionHeader("Token Subscriptions", Icons.Default.Fastfood, tokens)

                                if (uiState.availableTokens.isEmpty()) {
                                    Text(
                                        text = "No tokens configured in system.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.subtitleInk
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

                                                Box(modifier = Modifier.weight(1f)) {
                                                    FoodTile(
                                                        label = token.label,
                                                        day = token.day,
                                                        isTaken = isTaken,
                                                        isAlways = isAlways,
                                                        isLoading = isMainLoading,
                                                        isBadgeLoading = isBadgeLoading,
                                                        isHalted = token.isHalted,
                                                        isLocked = token.isLocked || !canManage,
                                                        primaryColor = tokens.brandPrimary,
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
                                            if (rowTokens.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (uiState.userRole == "HEAD" || uiState.userRole == "DEV_ADMIN" || uiState.userRole == "HEAD_DEPT") {
                            Surface(
                                color = tokens.cardSurface,
                                shape = ShapeBentoTile,
                                border = BorderStroke(1.dp, tokens.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    SectionHeader("Administrative Control", Icons.Default.AdminPanelSettings, tokens)

                                    var isAdminExpanded by rememberSaveable { mutableStateOf(false) }
                                    val targetAdminLevel = AdminLevel.fromString(studentDetails.adminLevel ?: "NONE")
                                    val currentAdminLevel = AdminLevel.fromString(uiState.userRole)
                                    val canEditRole = AdminLevel.entries.any { role ->
                                        role != targetAdminLevel && canChangeStudentRole(
                                            currentAdminLevel,
                                            uiState.currentUserDept,
                                            uiState.currentUserYear,
                                            uiState.currentUserGender,
                                            targetAdminLevel,
                                            studentDetails.dept,
                                            studentDetails.year,
                                            studentDetails.gender,
                                            role
                                        )
                                    }

                                    Surface(
                                        shape = ShapeInnerSlot,
                                        color = tokens.tonalWellFill,
                                        border = BorderStroke(1.dp, tokens.cardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    "Current Administrative Role",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = tokens.brandPrimary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = targetAdminLevel.displayName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = tokens.headingInk
                                                )
                                            }
                                            if (canEditRole) {
                                                IconButton(
                                                    onClick = { isAdminExpanded = !isAdminExpanded },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("edit_student_expand_role_button")
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(38.dp)
                                                            .clip(CircleShape)
                                                            .background(tokens.cardSurface),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            if (isAdminExpanded) Icons.Default.ExpandLess else Icons.Default.Edit,
                                                            contentDescription = "Edit Role",
                                                            tint = tokens.brandPrimary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    AnimatedVisibility(visible = isAdminExpanded && canEditRole) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            var selectedRole by rememberSaveable(studentDetails.id) { mutableStateOf(studentDetails.adminLevel) }

                                            val availableRoles = AdminLevel.entries.filter { role ->
                                                canChangeStudentRole(
                                                    currentAdminLevel,
                                                    uiState.currentUserDept,
                                                    uiState.currentUserYear,
                                                    uiState.currentUserGender,
                                                    targetAdminLevel,
                                                    studentDetails.dept,
                                                    studentDetails.year,
                                                    studentDetails.gender,
                                                    role
                                                )
                                            }

                                            availableRoles.forEach { role ->
                                                val isChosen = selectedRole == role.name
                                                Surface(
                                                    onClick = { selectedRole = role.name },
                                                    shape = ShapePill,
                                                    color = if (isChosen) tokens.brandContainerActive else tokens.tonalWellFill,
                                                    border = BorderStroke(
                                                        width = 1.dp,
                                                        color = if (isChosen) tokens.brandPrimary.copy(alpha = 0.45f) else tokens.cardBorder
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .defaultMinSize(minHeight = 48.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        RadioButton(
                                                            selected = isChosen,
                                                            onClick = { selectedRole = role.name },
                                                            colors = RadioButtonDefaults.colors(selectedColor = tokens.brandPrimary)
                                                        )
                                                        Text(
                                                            text = role.displayName,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isChosen) tokens.onBrandContainerActive else tokens.headingInk
                                                        )
                                                    }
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
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .defaultMinSize(minHeight = 48.dp),
                                                    shape = ShapePill,
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = tokens.brandPrimary,
                                                        contentColor = tokens.onBrandPrimary
                                                    ),
                                                    loading = uiState.isLoading
                                                ) {
                                                    Text("Save Role Assignment", fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Account Access Status",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.headingInk
                                        )
                                        val statusBg = if (studentDetails.isEnabled) tokens.successBg else tokens.errorSoftBg
                                        val statusInk = if (studentDetails.isEnabled) tokens.successInk else tokens.errorSoftInk

                                        Surface(
                                            shape = ShapePill,
                                            color = statusBg
                                        ) {
                                            Text(
                                                text = if (studentDetails.isEnabled) "Active" else "Disabled",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = statusInk,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    if (!studentDetails.isEnabled) {
                                        studentDetails.disableReason?.let {
                                            Surface(
                                                shape = ShapeInnerSlot,
                                                color = tokens.tonalWellFill,
                                                border = BorderStroke(1.dp, tokens.cardBorder),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    "Reason: $it",
                                                    modifier = Modifier.padding(12.dp),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = tokens.subtitleInk
                                                )
                                            }
                                        }
                                    }

                                    if (canManage) LoadingButton(
                                        onClick = { showDisableDialog = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("edit_student_toggle_access_button"),
                                        shape = ShapePill,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (studentDetails.isEnabled) tokens.errorSoftInk else tokens.brandPrimary,
                                            contentColor = tokens.onBrandPrimary
                                        ),
                                        loading = uiState.isLoading
                                    ) {
                                        Icon(
                                            if (studentDetails.isEnabled) Icons.Default.Block else Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            if (studentDetails.isEnabled) "Disable Account" else "Enable Account",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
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
    if (showDiscardDialog) {
        AlertDialog(
            containerColor = tokens.cardSurface,
            shape = ShapeBentoTile,
            onDismissRequest = { showDiscardDialog = false },
            title = {
                Text(
                    "Discard unsaved changes?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
            },
            text = {
                Text(
                    "You have unsaved attendance or meal changes for this student.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.bodyInk
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onNavigateBack()
                    }
                ) {
                    Text("Discard", fontWeight = FontWeight.Bold, color = tokens.errorSoftInk)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep editing", color = tokens.brandPrimary)
                }
            }
        )
    }
}

@Composable
fun SectionHeader(title: String, icon: ImageVector, tokens: HostelPaletteTokens = LocalHostelTokens.current) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.semantics { heading() }
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = tokens.brandPrimary)
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.9.sp,
            color = tokens.brandPrimary
        )
    }
}

@Composable
private fun BentoMetadataChip(label: String, value: String, tokens: HostelPaletteTokens) {
    Surface(
        shape = ShapeInnerSlot,
        color = tokens.tonalWellFill,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = tokens.subtitleInk
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = tokens.headingInk
            )
        }
    }
}

@Composable
fun TactileSpringMealChip(
    label: String,
    isSelected: Boolean,
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scaleState = animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.94f else 1f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "mealChipScale"
    )

    val bgColor = if (isSelected) tokens.brandPrimary else tokens.tonalWellFill
    val contentColor = if (isSelected) tokens.onBrandPrimary else tokens.headingInk
    val borderColor = if (isSelected) tokens.brandPrimary else tokens.cardBorder

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(ShapePill)
            .toggleable(
                value = isSelected,
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Checkbox,
                onValueChange = {
                    Haptics.clockTick(view)
                    onClick()
                }
            ),
        shape = ShapePill,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MealChip(label: String, isSelected: Boolean, onClick: () -> Unit) {
    val tokens = LocalHostelTokens.current
    TactileSpringMealChip(label = label, isSelected = isSelected, tokens = tokens, onClick = onClick)
}

@Composable
fun DetailItem(label: String, value: String) {
    val tokens = LocalHostelTokens.current
    BentoMetadataChip(label = label, value = value, tokens = tokens)
}

@Composable
fun InfoRow(label: String, value: String) {
    val tokens = LocalHostelTokens.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.subtitleInk
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = tokens.headingInk
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisableUserDialog(
    isEnabled: Boolean,
    isLoading: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (Boolean, DisableOption?, String?, String?) -> Unit
) {
    val tokens = LocalHostelTokens.current
    var reason by rememberSaveable { mutableStateOf("") }
    var selectedOption by rememberSaveable { mutableStateOf(DisableOption.UNTIL_CHANGED) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var selectedDateIso by rememberSaveable { mutableStateOf<String?>(null) }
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
                }) { Text("Apply date") }
            }
        ) { DatePicker(state = datePickerState) }
    }

    AlertDialog(
        containerColor = tokens.cardSurface,
        shape = ShapeBentoTile,
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isEnabled) "Disable User Access" else "Enable User Access",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = tokens.headingInk
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isEnabled) {
                    Text(
                        "Duration:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.brandPrimary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(ShapeInnerSlot)
                            .selectable(
                                selected = selectedOption == DisableOption.UNTIL_CHANGED,
                                role = Role.RadioButton,
                                onClick = { selectedOption = DisableOption.UNTIL_CHANGED }
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedOption == DisableOption.UNTIL_CHANGED,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = tokens.brandPrimary)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Until manual re-enable", color = tokens.headingInk)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(ShapeInnerSlot)
                            .selectable(
                                selected = selectedOption == DisableOption.CUSTOM,
                                role = Role.RadioButton,
                                onClick = {
                                    selectedOption = DisableOption.CUSTOM
                                    showDatePicker = true
                                }
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedOption == DisableOption.CUSTOM,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = tokens.brandPrimary)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Custom date ${selectedDateIso?.take(10) ?: ""}", color = tokens.headingInk)
                    }
                } else {
                    Text(
                        "Re-enable this student's hostel mess & system access?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.subtitleInk
                    )
                }

                TonalBorderlessTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = "Reason (Optional)",
                    tokens = tokens
                )
            }
        },
        confirmButton = {
            LoadingButton(
                onClick = {
                    onConfirm(
                        !isEnabled,
                        if (isEnabled) selectedOption else null,
                        if (isEnabled) selectedDateIso else null,
                        reason.ifBlank { null }
                    )
                },
                loading = isLoading,
                enabled = !isLoading,
                shape = ShapePill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isEnabled) tokens.errorSoftInk else tokens.brandPrimary,
                    contentColor = tokens.onBrandPrimary
                )
            ) {
                Text(
                    if (isEnabled) "Disable Account" else "Enable Account",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.subtitleInk)
            }
        }
    )
}
