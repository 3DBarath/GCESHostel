package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.view.drawToBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.*
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.components.SkeletonCard
import com.barath.gceshostel.ui.theme.AppShapes
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.RevealMode
import com.barath.gceshostel.ui.theme.ThemeTransitionController
import com.barath.gceshostel.ui.viewmodel.ProfileViewmodel
import com.barath.gceshostel.ui.components.AdminBadge
import com.barath.gceshostel.ui.components.ColorPickerDialog
import com.barath.gceshostel.ui.components.ProfileItem
import com.barath.gceshostel.ui.components.SectionTitle

@Composable
fun ProfileRoute(
    onShowToast: (String) -> Unit,
    viewModel: ProfileViewmodel,
    onNavigateToClearancePortal: () -> Unit = {},
    onNavigateToDeveloperConsole: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    windowSizeClass: WindowSizeClass
) {
    val userUiState by viewModel.userUiState.collectAsStateWithLifecycle()
    val currentTheme by viewModel.themeOverride.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val logsLoading by viewModel.logsLoading.collectAsStateWithLifecycle()

    if (userUiState.loading) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SkeletonCard(lines = 2, hasTitle = false)
            SkeletonCard(lines = 3)
            SkeletonCard(lines = 2)
        }
    } else if (userUiState.user != null) {
        ProfileScreen(
            user = userUiState.user!!,
            auditLogs = auditLogs,
            logsLoading = logsLoading,
            onFetchLogs = viewModel::fetchAuditLogs,
            onClearLog = viewModel::clearAuditLog,
            onLogout = viewModel::onLogout,
            onShowToast = onShowToast,
            onNavigateToClearancePortal = onNavigateToClearancePortal,
            onNavigateToDeveloperConsole = onNavigateToDeveloperConsole,
            onNavigateToSettings = onNavigateToSettings,
            windowSizeClass = windowSizeClass
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                shape = AppShapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LockReset,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Session Expired",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Your login session has expired or profile details are unavailable. Please log in again to continue.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Button(
                        onClick = {
                            viewModel.onLogout()
                            onShowToast("Logged out successfully")
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Log Out & Re-login")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    user: User,
    auditLogs: List<com.barath.common.dto.AdminLogEntryDTO>,
    logsLoading: Boolean,
    onFetchLogs: () -> Unit,
    onClearLog: (Long) -> Unit,
    onLogout: () -> Unit,
    onShowToast: (String) -> Unit,
    onNavigateToClearancePortal: () -> Unit = {},
    onNavigateToDeveloperConsole: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    windowSizeClass: WindowSizeClass
) {
    val padding = LocalInnerPadding.current
    val isExpanded = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
    var showBottomSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onFetchLogs()
    }

    if (showBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBottomSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            AuditLogsSheetContent(
                logs = auditLogs,
                loading = logsLoading,
                onClearLog = onClearLog
            )
        }
    }

    Scaffold(
        topBar = { },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(padding)
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                // Left Column: Header
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(24.dp))
                    ProfileHeader(
                        user = user
                    )
                }

                // Right Column: Details + Actions
                Column(
                    modifier = Modifier
                        .weight(1.5f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Spacer(Modifier.height(24.dp))
                    ProfileDetailsSection(
                        user = user,
                        auditLogs = auditLogs,
                        onNavigateToDeveloperConsole = onNavigateToDeveloperConsole,
                        onNavigateToSettings = onNavigateToSettings,
                        onShowAuditLogs = { showBottomSheet = true }
                    )

                    ClearancePortalCard(onNavigateToClearancePortal)


                    OutlinedButton(
                        onClick = {
                            onLogout()
                            onShowToast("Logged out successfully")
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Logout")
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(padding)

                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ProfileHeader(
                    user = user
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                ProfileDetailsSection(
                    user = user,
                    auditLogs = auditLogs,
                    onNavigateToDeveloperConsole = onNavigateToDeveloperConsole,
                    onNavigateToSettings = onNavigateToSettings,
                    onShowAuditLogs = { showBottomSheet = true }
                )

                ClearancePortalCard(onNavigateToClearancePortal)


                OutlinedButton(
                    onClick = {
                        onLogout()
                        onShowToast("Logged out successfully")
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Logout")
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun ProfileDetailsSection(
    user: User,
    auditLogs: List<com.barath.common.dto.AdminLogEntryDTO>,
    onNavigateToDeveloperConsole: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onShowAuditLogs: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionTitle("System")

        Card(
            onClick = onNavigateToSettings,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            shape = AppShapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("App Settings", fontWeight = FontWeight.Bold)
                    Text("Theme, Notifications, and more", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }

        if (user is Student && auditLogs.isNotEmpty()) {
            Card(
                onClick = onShowAuditLogs,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                shape = AppShapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("Profile Edit History", fontWeight = FontWeight.Bold)
                        Text("View who edited your meal plan or details", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionTitle("Personal Information")

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            shape = AppShapes.large
        ) {
            Column(Modifier.padding(vertical = 8.dp)) {
                ProfileItem(
                    icon = Icons.Outlined.AccountCircle,
                    label = if (user is Student) "Register Number" else "User ID",
                    value = com.barath.gceshostel.ui.util.formatDisplayId((user as? Student)?.registerNumber?.toString(), user.id).ifBlank { "N/A" }
                )
                if (user is Student) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    ProfileItem(
                        icon = Icons.Outlined.School,
                        label = "Department",
                        value = user.dept ?: "N/A"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    ProfileItem(
                        icon = Icons.Default.CalendarToday,
                        label = "Year",
                        value = user.year?.toString() ?: "N/A"
                    )
                } else if (user is Staff) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    ProfileItem(
                        icon = Icons.Default.Work,
                        label = "Role",
                        value = (user as? com.barath.common.data.Staff)?.role?.displayName ?: "Staff"
                    )
                }
            }
        }
    }

    val u = user as? Student
    if (u != null && u.admin_level == AdminLevel.DEV_ADMIN) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionTitle("Admin Console")

            ElevatedCard(
                onClick = onNavigateToDeveloperConsole,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.DeveloperMode, contentDescription = null)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            "Developer Console",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Live Configure App Settings",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForwardIos,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ProfileHeader(
    user: User
) {
    val adminLevel = (user as? Student)?.admin_level
    val ringModifier = when (adminLevel) {
        AdminLevel.DEV_ADMIN -> Modifier.border(
            width = 3.dp,
            brush = Brush.linearGradient(
                listOf(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.tertiary
                )
            ),
            shape = CircleShape
        )

        AdminLevel.HEAD -> Modifier.border(
            width = 3.dp,
            color = MaterialTheme.colorScheme.primary,
            shape = CircleShape
        )

        AdminLevel.HEAD_DEPT -> Modifier.border(
            width = 3.dp,
            color = MaterialTheme.colorScheme.secondary,
            shape = CircleShape
        )

        AdminLevel.NORMAL -> Modifier.border(
            width = 2.dp,
            color = MaterialTheme.colorScheme.tertiary,
            shape = CircleShape
        )

        else -> Modifier
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Box(modifier = ringModifier.padding(if (adminLevel != null && adminLevel != AdminLevel.NONE) 3.dp else 0.dp)) {
                InitialsAvatar(
                    name = user.name,
                    size = 120.dp,
                    style = MaterialTheme.typography.displayMedium,
                )
            }
        }

        Text(
            text = user.name,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        // Show admin badge directly below name if applicable
        if (adminLevel != null && adminLevel != AdminLevel.NONE) {
            AdminBadge(adminLevel)
        } else {
            SuggestionChip(
                onClick = {},
                label = {
                    Text(
                        if (user is Student) "Student" else (user as? com.barath.common.data.Staff)?.role?.displayName ?: "Staff",
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                colors = SuggestionChipDefaults.suggestionChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                border = null
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClearancePortalCard(onNavigateToClearancePortal: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionTitle("University Services")

        ElevatedCard(
            onClick = onNavigateToClearancePortal,
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.School, contentDescription = null)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(
                        "No Due Clearance Portal",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Access the official clearance portal",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    )
                }
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForwardIos,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

// ─── Previews ─────────────────────────────────────────────────────────────────

@Preview(name = "Profile Header Light", showBackground = true)
@Preview(name = "Profile Header Dark", showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ProfileHeaderPreview() {
    GCESHostelTheme {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.padding(24.dp)
        ) {
            ProfileHeader(
                user = Student(
                    id = "25CS501",
                    name = "Barath",
                    dept = "CS",
                    gender = Gender.MALE,
                    year = 3,
                    attendance = true,
                    isEnabled = true,
                    admin_level = AdminLevel.HEAD
                )
            )
        }
    }
}

@Preview(name = "Section Titles Light", showBackground = true)
@Preview(name = "Section Titles Dark", showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SectionTitlePreview() {
    GCESHostelTheme {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SectionTitle("App Settings")
                SectionTitle("Personal Information")
                SectionTitle("Admin Console")
                SectionTitle("University Services")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditLogsSheetContent(
    logs: List<com.barath.common.dto.AdminLogEntryDTO>,
    loading: Boolean,
    onClearLog: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Icon
        Box(
            modifier = Modifier
                .padding(top = 16.dp)
                .size(64.dp)
                .background(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(32.dp)
            )
        }

        // Title & Description
        Text(
            text = "Profile Edit History",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Text(
            text = "Logs of all modifications made to your profile or diet plans by hostel admins and department representatives.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        // Content
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 400.dp),
            contentAlignment = Alignment.Center
        ) {
            if (loading) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 24.dp)
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Fetching activity logs...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (logs.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "No Modification Logs",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Any edits made to your meal preferences or attendance by an administrator will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(
                        count = logs.size,
                        key = { index -> logs[index].id }
                    ) { index ->
                        val log = logs[index]
                        AuditLogItem(
                            log = log,
                            onClearLog = onClearLog
                        )
                    }
                }
            }
        }
    }
}

private fun formatWeeklyPlan(planStr: String): String {
    if (planStr.equals("None", ignoreCase = true) || planStr.equals("null", ignoreCase = true) || planStr.isBlank()) {
        return "No Plan"
    }
    return try {
        val parts = planStr.split(",").map { it.trim() }
        val bf = parts.firstOrNull { it.startsWith("BF:") }?.substringAfter(":") ?: "0"
        val ln = parts.firstOrNull { it.startsWith("LN:") }?.substringAfter(":") ?: "0"
        val dn = parts.firstOrNull { it.startsWith("DN:") }?.substringAfter(":") ?: "0"
        "Breakfast: $bf, Lunch: $ln, Dinner: $dn"
    } catch (e: Exception) {
        planStr
    }
}

private fun formatDailyPlan(planStr: String): String {
    if (planStr.equals("None", ignoreCase = true) || planStr.equals("null", ignoreCase = true) || planStr.isBlank()) {
        return "No Plan"
    }
    return try {
        val parts = planStr.split(",").map { it.trim() }
        val bf = parts.firstOrNull { it.startsWith("BF:") }?.substringAfter(":")?.toBoolean() ?: false
        val ln = parts.firstOrNull { it.startsWith("LN:") }?.substringAfter(":")?.toBoolean() ?: false
        val dn = parts.firstOrNull { it.startsWith("DN:") }?.substringAfter(":")?.toBoolean() ?: false
        val meals = mutableListOf<String>()
        if (bf) meals.add("Breakfast")
        if (ln) meals.add("Lunch")
        if (dn) meals.add("Dinner")
        if (meals.isEmpty()) "No Meals" else meals.joinToString(", ")
    } catch (e: Exception) {
        planStr
    }
}

private data class LogDetails(
    val title: String,
    val icon: ImageVector,
    val before: String?,
    val after: String?
)

@Composable
fun AuditLogItem(
    log: com.barath.common.dto.AdminLogEntryDTO,
    onClearLog: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val actorWithRole = log.message.substringAfterLast(" by ", "")
    val actorName = actorWithRole.substringBefore(" (", actorWithRole).trim()
    val rawRole = actorWithRole.substringAfter(" (", "").removeSuffix(")").trim()
    val actorRole = when (rawRole) {
        "HEAD" -> "Hostel Rep"
        "HEAD_DEPT" -> "Dept. Rep"
        "NORMAL" -> "Mess Committee"
        "NONE" -> "Student"
        "DEV_ADMIN" -> "Dev Admin"
        "STAFF_WARDEN" -> "Warden"
        "STAFF_MESS" -> "Mess Staff"
        "STAFF_ADMIN" -> "Staff Admin"
        "STAFF_MAINTENANCE" -> "Maintenance"
        "STAFF_ELECTRICIAN" -> "Electrician"
        "STAFF_NORMAL" -> "Staff"
        else -> rawRole
    }

    val actionDesc = log.message.substringBeforeLast(" by ", log.message)

    val details = remember(actionDesc) {
        val isAttendance = actionDesc.contains("Attendance", ignoreCase = true)
        val isWeekly = actionDesc.contains("Weekly", ignoreCase = true)
        val isTomorrow = actionDesc.contains("Tomorrow", ignoreCase = true)

        val titleText = when {
            isAttendance -> "Attendance Status"
            isWeekly -> "Weekly Diet Plan"
            isTomorrow -> "Tomorrow's Meals"
            else -> "Profile Modification"
        }

        val iconImage = when {
            isAttendance -> Icons.Default.CheckCircle
            isWeekly -> Icons.Default.CalendarToday
            isTomorrow -> Icons.Default.RestaurantMenu
            else -> Icons.Default.Info
        }

        val hasFromTo = actionDesc.contains("from '") && actionDesc.contains("to '")
        val rawFrom = if (hasFromTo) actionDesc.substringAfter("from '", "").substringBefore("'", "") else ""
        val rawTo = if (hasFromTo) actionDesc.substringAfter("to '", "").substringBefore("'", "") else ""

        val formattedFrom = if (hasFromTo) {
            when {
                isAttendance -> if (rawFrom == "true") "Enabled" else "Disabled"
                isWeekly -> formatWeeklyPlan(rawFrom)
                isTomorrow -> formatDailyPlan(rawFrom)
                else -> rawFrom.ifEmpty { "N/A" }
            }
        } else null

        val formattedTo = if (hasFromTo) {
            when {
                isAttendance -> if (rawTo == "true") "Enabled" else "Disabled"
                isWeekly -> formatWeeklyPlan(rawTo)
                isTomorrow -> formatDailyPlan(rawTo)
                else -> rawTo.ifEmpty { "N/A" }
            }
        } else actionDesc

        LogDetails(titleText, iconImage, formattedFrom, formattedTo)
    }

    var isExpanded by remember { mutableStateOf(false) }
    val isExpandable = details.before != null

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        shape = AppShapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isExpandable) {
                    Modifier.clickable { isExpanded = !isExpanded }
                } else {
                    Modifier
                }
            )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Log Action Type Icon
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = details.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(16.dp))

                // Text info
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = details.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append("Edited by ")
                            append(actorName.ifEmpty { "System" })
                            if (actorRole.isNotEmpty()) {
                                append(" ($actorRole)")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }

                if (isExpandable) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }

                if (log.canClear) {
                    IconButton(
                        onClick = { onClearLog(log.id) },
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Acknowledge Log",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded && isExpandable
            ) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "BEFORE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = details.before ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(16.dp)
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AFTER",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = details.after ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            val displayTime = remember(log.timestamp) {
                try {
                    val parsed = java.time.LocalDateTime.parse(log.timestamp)
                    val formatter = java.time.format.DateTimeFormatter.ofPattern("MMM dd, yyyy - hh:mm a")
                    parsed.format(formatter)
                } catch (e: Exception) {
                    log.timestamp
                }
            }
            Text(
                text = displayTime,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}