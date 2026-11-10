package com.barath.gceshostel.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AdminLevel
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.screen.daily_count.WeeklyPlanDialog
import com.barath.gceshostel.ui.screen.token.FoodTile
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.viewmodel.StudentDetailViewModel

// Geometry Tokens
private val BentoSectionCardShape = RoundedCornerShape(22.dp)
private val MetadataCellShape = RoundedCornerShape(12.dp)
private val FloatingCapsuleShape = RoundedCornerShape(100.dp)
private val TiltedSquircleShape = RoundedCornerShape(24.dp)

private val ScallopedBackdropPolygon = RoundedPolygon.star(
    numVerticesPerRadius = 12,
    innerRadius = 0.75f,
    rounding = CornerRounding(radius = 0.45f)
)

/**
 * EditStudentScreen:
 * Grounded in CanvasBg with organic scalloped backdrop halos, borderless tonal form wells,
 * tactile spring-toggled meal chips (Breakfast, Lunch, Dinner), Apple personnel bento metadata blocks,
 * and zero harsh 1dp outline borders.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditStudentScreen(
    studentId: String,
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: StudentDetailViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val studentDetails = uiState.selectedStudent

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg)
    ) {
        // 1. Organic Scalloped Backdrop Halos
        EditStudentBackdrop(tokens = tokens)

        Column(modifier = Modifier.fillMaxSize()) {
            // 2. Floating Tactile Top Dock
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = FloatingCapsuleShape,
                        ambientColor = tokens.brandPrimary.copy(alpha = 0.05f),
                        spotColor = tokens.brandPrimary.copy(alpha = 0.10f)
                    ),
                shape = FloatingCapsuleShape,
                color = tokens.cardSurface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(tokens.tonalWellFill)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = tokens.brandPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = studentDetails?.name ?: "Loading Student...",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.headingInk
                            )
                            if (studentDetails?.adminLevel != null && studentDetails.adminLevel != "NONE") {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = "Admin",
                                    tint = tokens.brandPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        val displayId = com.barath.gceshostel.ui.util.formatDisplayId(studentDetails?.registerNumber, studentDetails?.id)
                        if (displayId.isNotBlank()) {
                            Text(
                                text = displayId,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = tokens.subtitleInk
                            )
                        }
                    }
                }
            }

            // 3. Body Content
            if (uiState.isLoading || !isInitialized) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = tokens.brandPrimary)
                }
            } else if (studentDetails != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Personal Academic Bento Card
                    Surface(
                        color = tokens.cardSurface,
                        shape = BentoSectionCardShape,
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            SectionHeader("Academic Identity", Icons.Default.Badge, tokens)

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                BentoMetadataChip("Department", studentDetails.dept.ifBlank { "N/A" }, tokens)
                                BentoMetadataChip("Academic Year", "${studentDetails.year} Year", tokens)
                                BentoMetadataChip("Gender", studentDetails.gender, tokens)
                                BentoMetadataChip("Last Login", studentDetails.lastLoginTime?.take(10) ?: "Never", tokens)
                            }
                        }
                    }

                    // Daily Management Card (Attendance & Tactile Spring Meal Selector)
                    var nextDayBf by remember(studentDetails) { mutableStateOf(studentDetails.next_day_bf) }
                    var nextDayLn by remember(studentDetails) { mutableStateOf(studentDetails.next_day_ln) }
                    var nextDayDn by remember(studentDetails) { mutableStateOf(studentDetails.next_day_dn) }

                    val hasAttendanceChanged = localAttendance != studentDetails.attendance
                    val hasMealsChanged = nextDayBf != studentDetails.next_day_bf ||
                            nextDayLn != studentDetails.next_day_ln ||
                            nextDayDn != studentDetails.next_day_dn

                    Surface(
                        color = tokens.cardSurface,
                        shape = BentoSectionCardShape,
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            SectionHeader("Hostel Presence & Meals", Icons.Default.Today, tokens)

                            // Presence Switch Row in Tonal Well
                            Surface(
                                shape = MetadataCellShape,
                                color = tokens.tonalWellFill.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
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
                                        onCheckedChange = { localAttendance = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = tokens.brandPrimary,
                                            uncheckedThumbColor = tokens.subtitleInk,
                                            uncheckedTrackColor = tokens.tonalWellFill
                                        )
                                    )
                                }
                            }

                            if (hasAttendanceChanged) {
                                LoadingButton(
                                    onClick = {
                                        viewModel.updateStudentAttendance(studentId, localAttendance)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = FloatingCapsuleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary),
                                    loading = uiState.isLoading
                                ) {
                                    Text("Confirm Attendance State", fontWeight = FontWeight.Bold)
                                }
                            }

                            // Tactile Token Multi-Selector (Breakfast, Lunch, Dinner)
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
                                        modifier = Modifier.weight(1f),
                                        onClick = { nextDayBf = !nextDayBf }
                                    )
                                    TactileSpringMealChip(
                                        label = "Lunch",
                                        isSelected = nextDayLn,
                                        tokens = tokens,
                                        modifier = Modifier.weight(1f),
                                        onClick = { nextDayLn = !nextDayLn }
                                    )
                                    TactileSpringMealChip(
                                        label = "Dinner",
                                        isSelected = nextDayDn,
                                        tokens = tokens,
                                        modifier = Modifier.weight(1f),
                                        onClick = { nextDayDn = !nextDayDn }
                                    )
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
                                        shape = FloatingCapsuleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary),
                                        loading = uiState.isLoading
                                    ) {
                                        Icon(Icons.Default.Save, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Update ${studentDetails.planLabel ?: "Meal Plan"}", fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                Surface(
                                    shape = MetadataCellShape,
                                    color = tokens.tonalWellFill.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Marked as absent. Daily meal plan modification disabled.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.subtitleInk,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            if (studentDetails.hasConfirmedToday) {
                                Surface(
                                    shape = FloatingCapsuleShape,
                                    color = Color(0xFFD1FADF)
                                ) {
                                    Text(
                                        text = "✓ Confirmed by Student for Today",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF027A48),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Weekly Diet Schedule Card
                    Surface(
                        color = tokens.cardSurface,
                        shape = BentoSectionCardShape,
                        shadowElevation = 4.dp,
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

                            Surface(
                                shape = FloatingCapsuleShape,
                                color = tokens.tonalWellFill,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showWeeklyDialog = true }
                                    .padding(vertical = 12.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.EditCalendar, null, Modifier.size(18.dp), tint = tokens.brandPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Adjust Full Weekly Plan", fontWeight = FontWeight.Bold, color = tokens.brandPrimary)
                                }
                            }
                        }
                    }

                    // Token Subscriptions Card
                    Surface(
                        color = tokens.cardSurface,
                        shape = BentoSectionCardShape,
                        shadowElevation = 4.dp,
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
                                                    isLocked = token.isLocked,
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
                                    }
                                }
                            }
                        }
                    }

                    // Administrative Control Card (for HEAD / DEV_ADMIN / HEAD_DEPT)
                    if (uiState.userRole == "HEAD" || uiState.userRole == "DEV_ADMIN" || uiState.userRole == "HEAD_DEPT") {
                        Surface(
                            color = tokens.cardSurface,
                            shape = BentoSectionCardShape,
                            shadowElevation = 6.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                SectionHeader("Administrative Control", Icons.Default.AdminPanelSettings, tokens)

                                var isAdminExpanded by remember { mutableStateOf(false) }
                                val targetAdminLevel = AdminLevel.fromString(studentDetails.adminLevel ?: "NONE")
                                val currentAdminLevel = AdminLevel.fromString(uiState.userRole)
                                val canEditRole = if (currentAdminLevel == AdminLevel.DEV_ADMIN) {
                                    true
                                } else {
                                    currentAdminLevel.priority > targetAdminLevel.priority &&
                                            targetAdminLevel != AdminLevel.HEAD && targetAdminLevel != AdminLevel.DEV_ADMIN
                                }

                                Surface(
                                    shape = MetadataCellShape,
                                    color = tokens.tonalWellFill,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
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
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(tokens.cardSurface)
                                            ) {
                                                Icon(
                                                    if (isAdminExpanded) Icons.Default.ExpandLess else Icons.Default.Edit,
                                                    contentDescription = "Edit Role",
                                                    tint = tokens.brandPrimary
                                                )
                                            }
                                        }
                                    }
                                }

                                AnimatedVisibility(visible = isAdminExpanded && canEditRole) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        var selectedRole by remember(studentDetails) { mutableStateOf(studentDetails.adminLevel) }

                                        val availableRoles = if (uiState.userRole == "DEV_ADMIN") {
                                            AdminLevel.entries.toList()
                                        } else if (uiState.userRole == "HEAD") {
                                            AdminLevel.entries.filter { it.name != "HEAD" && it.name != "DEV_ADMIN" }
                                        } else {
                                            listOf(AdminLevel.NONE, AdminLevel.NORMAL)
                                        }

                                        availableRoles.forEach { role ->
                                            Surface(
                                                shape = FloatingCapsuleShape,
                                                color = if (selectedRole == role.name) tokens.brandContainerActive else tokens.tonalWellFill,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { selectedRole = role.name }
                                                    .padding(vertical = 4.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    RadioButton(
                                                        selected = selectedRole == role.name,
                                                        onClick = { selectedRole = role.name },
                                                        colors = RadioButtonDefaults.colors(selectedColor = tokens.brandPrimary)
                                                    )
                                                    Text(
                                                        text = role.displayName,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (selectedRole == role.name) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (selectedRole == role.name) tokens.brandPrimary else tokens.headingInk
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
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = FloatingCapsuleShape,
                                                colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary),
                                                loading = uiState.isLoading
                                            ) {
                                                Text("Save Role Assignment", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                // Account Status Pill & Reason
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
                                    val statusBg = if (studentDetails.isEnabled) Color(0xFFD1FADF) else Color(0xFFFFE4E1)
                                    val statusInk = if (studentDetails.isEnabled) Color(0xFF027A48) else Color(0xFFC92A2A)

                                    Surface(
                                        shape = FloatingCapsuleShape,
                                        color = statusBg
                                    ) {
                                        Text(
                                            text = if (studentDetails.isEnabled) "ACTIVE" else "DISABLED",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = statusInk,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                if (!studentDetails.isEnabled) {
                                    studentDetails.disableReason?.let {
                                        Surface(shape = MetadataCellShape, color = tokens.tonalWellFill, modifier = Modifier.fillMaxWidth()) {
                                            Text("Reason: $it", modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk)
                                        }
                                    }
                                }

                                LoadingButton(
                                    onClick = { showDisableDialog = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = FloatingCapsuleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (studentDetails.isEnabled) Color(0xFFC92A2A) else tokens.brandPrimary
                                    ),
                                    loading = uiState.isLoading
                                ) {
                                    Icon(
                                        if (studentDetails.isEnabled) Icons.Default.Block else Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (studentDetails.isEnabled) "Disable Account" else "Enable Account", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }

    // Weekly Plan Dialog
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

    // Disable User Dialog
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
fun SectionHeader(title: String, icon: ImageVector, tokens: HostelPaletteTokens = LocalHostelTokens.current) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, Modifier.size(20.dp), tint = tokens.brandPrimary)
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp,
            color = tokens.brandPrimary
        )
    }
}

@Composable
private fun BentoMetadataChip(label: String, value: String, tokens: HostelPaletteTokens) {
    Surface(
        shape = MetadataCellShape,
        color = tokens.tonalWellFill,
        modifier = Modifier.padding(vertical = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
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

/**
 * TactileSpringMealChip:
 * Spring-toggled capsule button (Duolingo style) with zero harsh wireframe border.
 */
@Composable
fun TactileSpringMealChip(
    label: String,
    isSelected: Boolean,
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "mealChipScale"
    )

    val bgColor = if (isSelected) tokens.brandPrimary else tokens.tonalWellFill
    val contentColor = if (isSelected) Color.White else tokens.headingInk

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(FloatingCapsuleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = FloatingCapsuleShape,
        color = bgColor
    ) {
        Box(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor
            )
        }
    }
}

// Retain MealChip and DetailItem aliases for preview compatibility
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
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.headingInk)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisableUserDialog(
    isEnabled: Boolean,
    isLoading: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (Boolean, com.barath.common.dto.DisableOption?, String?, String?) -> Unit
) {
    val tokens = LocalHostelTokens.current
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
        containerColor = tokens.cardSurface,
        shape = BentoSectionCardShape,
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isEnabled) "Disable User Access" else "Enable User Access",
                fontWeight = FontWeight.Bold,
                color = tokens.headingInk
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isEnabled) {
                    Text("Duration:", fontWeight = FontWeight.Bold, color = tokens.brandPrimary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedOption == com.barath.common.dto.DisableOption.UNTIL_CHANGED,
                            onClick = { selectedOption = com.barath.common.dto.DisableOption.UNTIL_CHANGED },
                            colors = RadioButtonDefaults.colors(selectedColor = tokens.brandPrimary)
                        )
                        Text("Until Manual Re-enable", color = tokens.headingInk)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedOption == com.barath.common.dto.DisableOption.CUSTOM,
                            onClick = {
                                selectedOption = com.barath.common.dto.DisableOption.CUSTOM
                                showDatePicker = true
                            },
                            colors = RadioButtonDefaults.colors(selectedColor = tokens.brandPrimary)
                        )
                        Text("Custom Date ${selectedDateIso?.take(10) ?: ""}", color = tokens.headingInk)
                    }
                } else {
                    Text("Re-enable this student's hostel mess & system access?", color = tokens.subtitleInk)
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
                shape = FloatingCapsuleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isEnabled) Color(0xFFC92A2A) else tokens.brandPrimary
                )
            ) {
                Text(if (isEnabled) "Disable Account" else "Enable Account", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.subtitleInk)
            }
        }
    )
}

@Composable
private fun EditStudentBackdrop(
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    val rawPolygonPath = remember { ScallopedBackdropPolygon.toPath().asComposePath() }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .size(240.dp)
                .offset(x = (-40).dp, y = (-30).dp)
                .graphicsLayer { clip = false }
        ) {
            val sizePx = size.minDimension * 1.15f
            val left = size.width / 2f - sizePx / 2f
            val top = size.height / 2f - sizePx / 2f

            val matrix = Matrix().apply {
                translate(left, top)
                scale(sizePx, sizePx)
            }
            val finalPath = Path().apply {
                addPath(rawPolygonPath)
                transform(matrix)
            }
            drawPath(path = finalPath, color = tokens.blobAccentPrimary.copy(alpha = 0.85f), style = Fill)
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 25.dp, y = 15.dp)
                .size(140.dp)
                .rotate(-14f)
                .clip(TiltedSquircleShape)
                .background(tokens.blobAccentSecondary.copy(alpha = 0.75f))
        )
    }
}
