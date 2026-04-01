package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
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

@Composable
fun ProfileRoute(
    onShowToast: (String) -> Unit,
    viewModel: ProfileViewmodel,
    onNavigateToManageUsers: (List<String>) -> Unit = {},
    onNavigateToClearancePortal: () -> Unit = {},
    onNavigateToPersonalSite: () -> Unit = {},
    onNavigateToDeveloperConsole: () -> Unit = {},
    windowSizeClass: WindowSizeClass
) {
    val userUiState by viewModel.userUiState.collectAsStateWithLifecycle()
    val currentTheme by viewModel.themeOverride.collectAsStateWithLifecycle()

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
            currentTheme = currentTheme,
            onShowToast = onShowToast,
            onLogout = viewModel::onLogout,
            onThemeOverride = viewModel::setThemeOverride,
            onGenerateTheme = viewModel::generateRandomTheme,
            onNavigateToManageUsers = onNavigateToManageUsers,
            onNavigateToClearancePortal = onNavigateToClearancePortal,
            onNavigateToPersonalSite = onNavigateToPersonalSite,
            onNavigateToDeveloperConsole = onNavigateToDeveloperConsole,
            windowSizeClass = windowSizeClass
        )
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("User not found")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    user: User,
    currentTheme: com.barath.gceshostel.ui.theme.ThemeOverride,
    onLogout: () -> Unit,
    onThemeOverride: (com.barath.gceshostel.ui.theme.ThemeOverride) -> Unit = {},
    onGenerateTheme: (androidx.compose.ui.graphics.Color, Boolean) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit,
    onNavigateToManageUsers: (List<String>) -> Unit = {},
    onNavigateToClearancePortal: () -> Unit = {},
    onNavigateToPersonalSite: () -> Unit = {},
    onNavigateToDeveloperConsole: () -> Unit = {},
    windowSizeClass: WindowSizeClass
) {
    val padding = LocalInnerPadding.current
    val isExpanded = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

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
                    ProfileDetailsSection(user, currentTheme, onThemeOverride, onGenerateTheme, onNavigateToManageUsers, onNavigateToDeveloperConsole)

                    ClearancePortalCard(onNavigateToClearancePortal)

                    val showPersonalSite = false
                    if (showPersonalSite) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Visit Personal Site",
                            modifier = Modifier.clickable { onNavigateToPersonalSite() },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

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

                ProfileDetailsSection(user, currentTheme, onThemeOverride, onGenerateTheme, onNavigateToManageUsers, onNavigateToDeveloperConsole)

                ClearancePortalCard(onNavigateToClearancePortal)

                val showPersonalSite = false
                if (showPersonalSite) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Visit Personal Site",
                        modifier = Modifier.clickable { onNavigateToPersonalSite() },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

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
    currentTheme: com.barath.gceshostel.ui.theme.ThemeOverride,
    onThemeOverride: (com.barath.gceshostel.ui.theme.ThemeOverride) -> Unit,
    onGenerateTheme: (androidx.compose.ui.graphics.Color, Boolean) -> Unit,
    onNavigateToManageUsers: (List<String>) -> Unit,
    onNavigateToDeveloperConsole: () -> Unit
) {
    val view = LocalView.current
    // Tracks the Switch centre in root-relative coordinates
    var switchCenter by remember { mutableStateOf(Offset.Zero) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionTitle("App Settings")

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            shape = AppShapes.large
        ) {
            val isDark = when (currentTheme) {
                com.barath.gceshostel.ui.theme.ThemeOverride.ForceMaleDark, com.barath.gceshostel.ui.theme.ThemeOverride.ForceFemaleDark -> true
                com.barath.gceshostel.ui.theme.ThemeOverride.ForceMaleLight, com.barath.gceshostel.ui.theme.ThemeOverride.ForceFemaleLight -> false
                is com.barath.gceshostel.ui.theme.ThemeOverride.CustomTheme -> currentTheme.isDark
                com.barath.gceshostel.ui.theme.ThemeOverride.SystemDefault -> androidx.compose.foundation.isSystemInDarkTheme()
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isDark) Icons.Default.DarkMode else Icons.Default.LightMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = "Dark Mode",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Switch(
                    checked = isDark,
                    onCheckedChange = { checked ->
                        // 1. Capture the current screen BEFORE the theme recomposes
                        val bitmap = try {
                            view.drawToBitmap().asImageBitmap()
                        } catch (e: Exception) {
                            null
                        }

                        // 2. Start the circular reveal from the Switch centre
                        if (bitmap != null) {
                            // → Light: circle EXPANDS (bright spreads out from switch)
                            // → Dark:  circle CONTRACTS (old light collapses into switch)
                            val mode = if (checked) RevealMode.CONTRACT else RevealMode.EXPAND
                            ThemeTransitionController.startReveal(bitmap, switchCenter, mode)
                        }

                        // 3. Switch theme — Compose re-renders new theme underneath the overlay
                        val isFemale = (user as? Student)?.gender == Gender.FEMALE
                        val overrideParams = when {
                            checked && isFemale -> com.barath.gceshostel.ui.theme.ThemeOverride.ForceFemaleDark
                            checked && !isFemale -> com.barath.gceshostel.ui.theme.ThemeOverride.ForceMaleDark
                            !checked && isFemale -> com.barath.gceshostel.ui.theme.ThemeOverride.ForceFemaleLight
                            else -> com.barath.gceshostel.ui.theme.ThemeOverride.ForceMaleLight
                        }
                        onThemeOverride(overrideParams)
                    },
                    modifier = Modifier.onGloballyPositioned { coords ->
                        // Keep track of the Switch centre in root coordinates
                        switchCenter = coords.positionInRoot() + Offset(
                            coords.size.width / 2f,
                            coords.size.height / 2f
                        )
                    }
                )
            }
            if ((user as? Student)?.admin_level == AdminLevel.DEV_ADMIN) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                
                var expanded by remember { mutableStateOf(false) }
                var showColorPicker by remember { mutableStateOf(false) }
                var isPickingDarkTheme by remember { mutableStateOf(false) }
                
                Box {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expanded = true }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = "Theme Palette",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        val overrides = listOf(
                            com.barath.gceshostel.ui.theme.ThemeOverride.SystemDefault to "System Default",
                            com.barath.gceshostel.ui.theme.ThemeOverride.ForceMaleLight to "Force Male Light",
                            com.barath.gceshostel.ui.theme.ThemeOverride.ForceMaleDark to "Force Male Dark",
                            com.barath.gceshostel.ui.theme.ThemeOverride.ForceFemaleLight to "Force Female Light",
                            com.barath.gceshostel.ui.theme.ThemeOverride.ForceFemaleDark to "Force Female Dark"
                        )
                        overrides.forEach { (override, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    onThemeOverride(override)
                                    expanded = false
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Custom Color (Light)...") },
                            onClick = {
                                showColorPicker = true
                                isPickingDarkTheme = false
                                expanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Custom Color (Dark)...") },
                            onClick = {
                                showColorPicker = true
                                isPickingDarkTheme = true
                                expanded = false
                            }
                        )
                    }
                }
                
                if (showColorPicker) {
                    ColorPickerDialog(
                        isDark = isPickingDarkTheme,
                        onDismiss = { showColorPicker = false },
                        onColorSelected = { color: androidx.compose.ui.graphics.Color, dark: Boolean ->
                            onGenerateTheme(color, dark)
                            showColorPicker = false
                        }
                    )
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
                    label = "User ID",
                    value = user.id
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
                        value = "Staff Member"
                    )
                }
            }
        }
    }


    val u = user as? Student
    if (u != null && (u.admin_level == AdminLevel.HEAD || u.admin_level == AdminLevel.DEV_ADMIN)) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionTitle("Admin Console")

            val routes = mutableListOf<String>()
            routes.add(Screen.AddStudent.route)
            if (u.gender == Gender.MALE) {
                routes.add(Screen.BulkDisable.route)
                routes.add(Screen.PromotionScreen.route)
            }
            routes.add(Screen.PassAdminAccess.route)

            ElevatedCard(
                onClick = { onNavigateToManageUsers(routes) },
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
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            "Manage Students",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Add, disable, or promote students",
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

            if (u.admin_level == AdminLevel.DEV_ADMIN) {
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

        else -> Modifier
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Box(modifier = ringModifier.padding(if (adminLevel != null && adminLevel != AdminLevel.NORMAL) 3.dp else 0.dp)) {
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
        if (adminLevel != null && adminLevel != AdminLevel.NORMAL) {
            AdminBadge(adminLevel)
        } else {
            SuggestionChip(
                onClick = {},
                label = {
                    Text(
                        if (user is Student) "Student" else "Staff",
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

@Composable
fun SectionTitle(title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 4.dp)
    ) {
        // Left accent bar — premium pattern used in high-end Material apps
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(18.dp)
                .background(
                    MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(2.dp)
                )
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ProfileItem(icon: ImageVector, label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun AdminBadge(level: AdminLevel) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${level.name} ADMIN",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ColorPickerDialog(
    isDark: Boolean,
    onDismiss: () -> Unit,
    onColorSelected: (androidx.compose.ui.graphics.Color, Boolean) -> Unit
) {
    var hue by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }

    // Quick discrete standard colors 
    val commonColors = listOf(
        Pair("Red", androidx.compose.ui.graphics.Color(0xFFE53935)),
        Pair("Pink", androidx.compose.ui.graphics.Color(0xFFD81B60)),
        Pair("Purple", androidx.compose.ui.graphics.Color(0xFF8E24AA)),
        Pair("Deep Purple", androidx.compose.ui.graphics.Color(0xFF5E35B1)),
        Pair("Indigo", androidx.compose.ui.graphics.Color(0xFF3949AB)),
        Pair("Blue", androidx.compose.ui.graphics.Color(0xFF1E88E5)),
        Pair("Light Blue", androidx.compose.ui.graphics.Color(0xFF039BE5)),
        Pair("Cyan", androidx.compose.ui.graphics.Color(0xFF00ACC1)),
        Pair("Teal", androidx.compose.ui.graphics.Color(0xFF00897B)),
        Pair("Green", androidx.compose.ui.graphics.Color(0xFF43A047)),
        Pair("Light Green", androidx.compose.ui.graphics.Color(0xFF7CB342)),
        Pair("Lime", androidx.compose.ui.graphics.Color(0xFFC0CA33)),
        Pair("Yellow", androidx.compose.ui.graphics.Color(0xFFFDD835)),
        Pair("Amber", androidx.compose.ui.graphics.Color(0xFFFFB300)),
        Pair("Orange", androidx.compose.ui.graphics.Color(0xFFFB8C00)),
        Pair("Deep Orange", androidx.compose.ui.graphics.Color(0xFFF4511E)),
        Pair("Brown", androidx.compose.ui.graphics.Color(0xFF6D4C41)),
        Pair("Blue Grey", androidx.compose.ui.graphics.Color(0xFF546E7A))
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick Custom Theme Color") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "Select a base color. Material 3 will intelligently generate primary, secondary, tertiary, surface, and background tones based on this.",
                    style = MaterialTheme.typography.bodySmall
                )

                // Colors Grid
                val chunkedColors = commonColors.chunked(6)
                chunkedColors.forEach { rowColors ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        rowColors.forEach { (name, color) ->
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(color = color, shape = CircleShape)
                                    .clickable {
                                        onColorSelected(color, isDark)
                                    }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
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