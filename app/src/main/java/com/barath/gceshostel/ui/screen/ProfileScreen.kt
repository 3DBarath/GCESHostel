package com.barath.gceshostel.ui.screen

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.drawToBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.*
import com.barath.common.dto.AdminLogEntryDTO
import com.barath.gceshostel.BuildConfig
import com.barath.gceshostel.R
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.components.AdminBadge
import com.barath.gceshostel.ui.components.ColorPickerDialog
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.HostelEmblemMedallion
import com.barath.gceshostel.ui.components.SectionTitle
import com.barath.gceshostel.ui.components.SkeletonCard
import com.barath.gceshostel.ui.theme.DisplayFontFamily
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.RevealMode
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.theme.ThemeOverride
import com.barath.gceshostel.ui.theme.ThemeTransitionController
import com.barath.gceshostel.ui.util.formatDisplayId
import com.barath.gceshostel.ui.viewmodel.ProfileViewmodel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun ProfileRoute(
    onShowToast: (String) -> Unit,
    viewModel: ProfileViewmodel,
    onNavigateToClearancePortal: () -> Unit = {},
    onNavigateToDeveloperConsole: () -> Unit = {},
    onNavigateToManageUsers: (List<String>) -> Unit = {},
    onNavigateToPortfolio: () -> Unit = {},
    windowSizeClass: WindowSizeClass
) {
    val userUiState by viewModel.userUiState.collectAsStateWithLifecycle()
    val themeOverride by viewModel.themeOverride.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val logsLoading by viewModel.logsLoading.collectAsStateWithLifecycle()
    val tokens = LocalHostelTokens.current
    val innerPadding = LocalInnerPadding.current

    if (userUiState.loading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.canvasBg)
        ) {
            HostelAmbientBackdrop(tokens = tokens)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .padding(bottom = innerPadding.calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SkeletonCard(lines = 2, hasTitle = false)
                SkeletonCard(lines = 3)
                SkeletonCard(lines = 2)
            }
        }
    } else if (userUiState.user != null) {
        ProfileScreen(
            user = userUiState.user!!,
            currentTheme = themeOverride,
            auditLogs = auditLogs,
            logsLoading = logsLoading,
            onFetchLogs = viewModel::fetchAuditLogs,
            onClearLog = viewModel::clearAuditLog,
            onThemeOverride = viewModel::setThemeOverride,
            onGenerateTheme = viewModel::generateRandomTheme,
            onLogout = viewModel::onLogout,
            onShowToast = onShowToast,
            onNavigateToClearancePortal = onNavigateToClearancePortal,
            onNavigateToDeveloperConsole = onNavigateToDeveloperConsole,
            onNavigateToManageUsers = onNavigateToManageUsers,
            onNavigateToPortfolio = onNavigateToPortfolio,
            windowSizeClass = windowSizeClass
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.canvasBg)
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            HostelAmbientBackdrop(tokens = tokens)
            Surface(
                shape = ShapeHeroCard,
                color = tokens.cardSurface,
                border = BorderStroke(1.dp, tokens.cardBorder),
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    HostelEmblemMedallion(
                        backgroundColor = tokens.scoreCoralBg,
                        iconTint = tokens.scoreCoralInk,
                        icon = Icons.Default.LockReset,
                        size = 84.dp,
                        iconSize = 36.dp
                    )
                    Text(
                        text = "Session Expired",
                        style = MaterialTheme.typography.headlineSmall,
                        color = tokens.headingInk
                    )
                    Text(
                        text = "Your login session has expired or profile details are unavailable. Please log in again to continue.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.subtitleInk,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = {
                            viewModel.onLogout()
                            onShowToast("Logged out successfully")
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("profile_relogin_button"),
                        shape = ShapeInnerSlot
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Log Out & Re-login", style = MaterialTheme.typography.labelLarge)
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
    currentTheme: ThemeOverride = ThemeOverride.SystemDefault,
    auditLogs: List<AdminLogEntryDTO>,
    logsLoading: Boolean,
    onFetchLogs: () -> Unit,
    onClearLog: (Long) -> Unit,
    onThemeOverride: (ThemeOverride) -> Unit = {},
    onGenerateTheme: (Color, Boolean) -> Unit = { _, _ -> },
    onLogout: () -> Unit,
    onShowToast: (String) -> Unit,
    onNavigateToClearancePortal: () -> Unit = {},
    onNavigateToDeveloperConsole: () -> Unit = {},
    onNavigateToManageUsers: (List<String>) -> Unit = {},
    onNavigateToPortfolio: () -> Unit = {},
    windowSizeClass: WindowSizeClass
) {
    val tokens = LocalHostelTokens.current
    val innerPadding = LocalInnerPadding.current
    val bottomClearance = innerPadding.calculateBottomPadding() + 20.dp
    val isExpanded = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
    var showAuditLogsSheet by remember { mutableStateOf(false) }
    var showAdminSheet by remember { mutableStateOf(false) }

    val studentUser = user as? Student
    val isDevAdmin = studentUser?.admin_level == AdminLevel.DEV_ADMIN
    val isStudentAdmin = studentUser != null &&
        (studentUser.admin_level == AdminLevel.HEAD || studentUser.admin_level == AdminLevel.DEV_ADMIN)

    LaunchedEffect(Unit) {
        onFetchLogs()
    }

    if (showAuditLogsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAuditLogsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.cardSurface,
            dragHandle = { BottomSheetDefaults.DragHandle(color = tokens.cardBorder) }
        ) {
            AuditLogsSheetContent(
                logs = auditLogs,
                loading = logsLoading,
                onClearLog = onClearLog
            )
        }
    }

    if (showAdminSheet && studentUser != null && isStudentAdmin) {
        ModalBottomSheet(
            onDismissRequest = { showAdminSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.cardSurface,
            dragHandle = { BottomSheetDefaults.DragHandle(color = tokens.cardBorder) }
        ) {
            AdminActionsSheetContent(
                student = studentUser,
                tokens = tokens,
                onManageUsers = { routes ->
                    showAdminSheet = false
                    onNavigateToManageUsers(routes)
                },
                onDeveloperConsole = {
                    showAdminSheet = false
                    onNavigateToDeveloperConsole()
                }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg),
        contentAlignment = Alignment.TopCenter
    ) {
        HostelAmbientBackdrop(tokens = tokens)

        if (isExpanded) {
            Row(
                modifier = Modifier
                    .widthIn(max = 980.dp)
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 16.dp, bottom = bottomClearance),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ProfileTopRow(
                        tokens = tokens,
                        showAdminAction = isStudentAdmin,
                        onOpenAdminActions = { showAdminSheet = true }
                    )
                    ProfileHeader(user = user)
                }

                Column(
                    modifier = Modifier
                        .weight(1.45f)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 16.dp, bottom = bottomClearance),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    ProfileDetailsSection(
                        user = user,
                        auditLogs = auditLogs,
                        onNavigateToClearancePortal = onNavigateToClearancePortal,
                        onShowAuditLogs = { showAuditLogsSheet = true }
                    )

                    ProfileAppearanceSection(
                        currentTheme = currentTheme,
                        isDevAdmin = isDevAdmin,
                        tokens = tokens,
                        onThemeOverride = onThemeOverride,
                        onGenerateTheme = onGenerateTheme
                    )

                    ProfileAboutSection(
                        tokens = tokens,
                        onNavigateToPortfolio = onNavigateToPortfolio
                    )

                    ProfileLogoutButton(
                        onClick = {
                            onLogout()
                            onShowToast("Logged out successfully")
                        }
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = bottomClearance),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ProfileTopRow(
                    tokens = tokens,
                    showAdminAction = isStudentAdmin,
                    onOpenAdminActions = { showAdminSheet = true }
                )

                ProfileHeader(user = user)

                ProfileDetailsSection(
                    user = user,
                    auditLogs = auditLogs,
                    onNavigateToClearancePortal = onNavigateToClearancePortal,
                    onShowAuditLogs = { showAuditLogsSheet = true }
                )

                ProfileAppearanceSection(
                    currentTheme = currentTheme,
                    isDevAdmin = isDevAdmin,
                    tokens = tokens,
                    onThemeOverride = onThemeOverride,
                    onGenerateTheme = onGenerateTheme
                )

                ProfileAboutSection(
                    tokens = tokens,
                    onNavigateToPortfolio = onNavigateToPortfolio
                )

                ProfileLogoutButton(
                    onClick = {
                        onLogout()
                        onShowToast("Logged out successfully")
                    }
                )
            }
        }
    }
}

@Composable
private fun ProfileTopRow(
    tokens: HostelPaletteTokens,
    showAdminAction: Boolean,
    onOpenAdminActions: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "My Profile",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = tokens.headingInk
        )

        if (showAdminAction) {
            Surface(
                onClick = onOpenAdminActions,
                shape = ShapePill,
                color = tokens.cardSurface,
                shadowElevation = if (tokens.isDark) 0.dp else 2.dp,
                border = BorderStroke(1.dp, tokens.cardBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("profile_top_admin_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = "Admin Actions",
                        tint = tokens.brandPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Admin",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = tokens.headingInk
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileLogoutButton(onClick: () -> Unit) {
    val tokens = LocalHostelTokens.current
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = tokens.scoreCoralBg,
            contentColor = tokens.scoreCoralInk
        ),
        border = BorderStroke(1.dp, tokens.scoreCoralInk.copy(alpha = 0.25f)),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("profile_logout_button"),
        shape = ShapeBentoTile
    ) {
        Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Logout", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileHeader(
    user: User,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    val adminLevel = (user as? Student)?.admin_level
    val isPrivileged = adminLevel != null && adminLevel != AdminLevel.NONE
    val displayId = formatDisplayId((user as? Student)?.registerNumber?.toString(), user.id).ifBlank { "N/A" }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ShapeHeroCard,
        color = tokens.cardSurface,
        tonalElevation = 1.dp,
        shadowElevation = if (tokens.isDark) 0.dp else 3.dp,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle theme-matched ambient gradient band (avoids muddy gold tint in dark mode)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                tokens.brandContainerActive.copy(alpha = if (tokens.isDark) 0.18f else 0.42f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val avatarBg = if (tokens.isDark) tokens.brandContainerActive else tokens.brandPrimary
                    val avatarInk = if (tokens.isDark) tokens.onBrandContainerActive else tokens.onBrandPrimary
                    val avatarRing = when {
                        isPrivileged -> tokens.committeeGoldBorder
                        tokens.isDark -> tokens.brandPrimary.copy(alpha = 0.55f)
                        else -> tokens.crestGoldHalo
                    }

                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .border(
                                width = 2.dp,
                                color = avatarRing,
                                shape = CircleShape
                            )
                            .clip(CircleShape)
                            .background(avatarBg),
                        contentAlignment = Alignment.Center
                    ) {
                        val initial = user.name.firstOrNull()?.uppercaseChar() ?: 'U'
                        Text(
                            text = initial.toString(),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = avatarInk
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = user.name,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp
                            ),
                            color = tokens.headingInk,
                            maxLines = 2
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isPrivileged) {
                                AdminBadge(adminLevel!!)
                            } else {
                                Surface(
                                    shape = ShapePill,
                                    color = tokens.tonalWellFill,
                                    border = BorderStroke(1.dp, tokens.cardBorder)
                                ) {
                                    Text(
                                        text = if (user is Student) "Student" else (user as? Staff)?.role?.displayName ?: "Staff",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = tokens.subtitleInk,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            if (user is Student) {
                                Surface(
                                    shape = ShapePill,
                                    color = if (user.attendance) tokens.successBg else tokens.warningBg
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(if (user.attendance) tokens.successInk else tokens.warningInk)
                                        )
                                        Text(
                                            text = if (user.attendance) "Mess Active" else "At Home",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (user.attendance) tokens.successInk else tokens.warningInk
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Embedded Campus ID Tray
                Surface(
                    shape = ShapeInnerSlot,
                    color = tokens.tonalWellFill,
                    border = BorderStroke(1.dp, tokens.dividerHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AccountCircle,
                                    contentDescription = null,
                                    tint = tokens.brandPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (user is Student) "Register Number" else "User ID",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.subtitleInk
                                )
                            }
                            Text(
                                text = displayId,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold
                                ),
                                color = tokens.headingInk
                            )
                        }

                        HorizontalDivider(color = tokens.dividerHairline, thickness = 1.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            val leftLabel = if (user is Student) "Department" else "Role"
                            val leftValue = if (user is Student) {
                                user.dept?.takeIf { it.isNotBlank() } ?: "—"
                            } else {
                                (user as? Staff)?.role?.displayName ?: "Staff"
                            }
                            val rightLabel = if (user is Student) "Year" else "Hostel"
                            val rightValue = if (user is Student) {
                                user.year?.let { if (it > 0) "Year $it" else "—" } ?: "—"
                            } else {
                                (user as? Staff)?.gender?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "All"
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = leftLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.subtitleInk
                                )
                                Text(
                                    text = leftValue,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.headingInk
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(tokens.dividerHairline)
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = rightLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.subtitleInk
                                )
                                Text(
                                    text = rightValue,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.headingInk
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileDetailsSection(
    user: User,
    auditLogs: List<AdminLogEntryDTO>,
    onNavigateToClearancePortal: () -> Unit,
    onShowAuditLogs: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    val showAuditLogs = user is Student && auditLogs.isNotEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Services & Tools")

        ProfileSectionGroup(tokens = tokens) {
            ProfileNavRow(
                icon = Icons.Default.School,
                title = "No Due Clearance Portal",
                tokens = tokens,
                iconContainerColor = tokens.brandContainerActive,
                iconTint = tokens.onBrandContainerActive,
                onClick = onNavigateToClearancePortal,
                modifier = Modifier.testTag("profile_clearance_portal_row")
            )

            if (showAuditLogs) {
                HorizontalDivider(
                    color = tokens.dividerHairline,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                ProfileNavRow(
                    icon = Icons.Default.History,
                    title = "Profile Edit History",
                    tokens = tokens,
                    iconContainerColor = tokens.committeeGoldBg,
                    iconTint = tokens.committeeGoldInk,
                    trailingBadge = auditLogs.size.toString(),
                    onClick = onShowAuditLogs,
                    modifier = Modifier.testTag("profile_audit_logs_row")
                )
            }
        }
    }
}

@Composable
private fun ProfileAppearanceSection(
    currentTheme: ThemeOverride,
    isDevAdmin: Boolean,
    tokens: HostelPaletteTokens,
    onThemeOverride: (ThemeOverride) -> Unit,
    onGenerateTheme: (Color, Boolean) -> Unit
) {
    val view = LocalView.current
    var switchCenter by remember { mutableStateOf(Offset.Zero) }
    val isDark = when (currentTheme) {
        ThemeOverride.ForceDark, ThemeOverride.ForceMaleDark, ThemeOverride.ForceFemaleDark -> true
        ThemeOverride.ForceLight, ThemeOverride.ForceMaleLight, ThemeOverride.ForceFemaleLight -> false
        is ThemeOverride.CustomTheme -> currentTheme.isDark
        ThemeOverride.SystemDefault -> isSystemInDarkTheme()
    }

    val toggleDarkMode: (Boolean) -> Unit = { checked ->
        val bitmap = try {
            view.drawToBitmap().asImageBitmap()
        } catch (_: Exception) {
            null
        }
        if (bitmap != null) {
            val mode = if (checked) RevealMode.CONTRACT else RevealMode.EXPAND
            ThemeTransitionController.startReveal(bitmap, switchCenter, mode)
        }
        onThemeOverride(if (checked) ThemeOverride.ForceDark else ThemeOverride.ForceLight)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.appearance_section))

        ProfileSectionGroup(tokens = tokens) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 60.dp)
                    .clickable { toggleDarkMode(!isDark) }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("profile_dark_mode_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(ShapeInnerSlot)
                            .background(tokens.tonalWellFill),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Default.DarkMode else Icons.Default.LightMode,
                            contentDescription = null,
                            tint = tokens.brandPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = stringResource(R.string.dark_mode),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.headingInk
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = isDark,
                    onCheckedChange = toggleDarkMode,
                    modifier = Modifier
                        .onGloballyPositioned { coords ->
                            switchCenter = coords.positionInRoot() + Offset(
                                coords.size.width / 2f,
                                coords.size.height / 2f
                            )
                        }
                        .testTag("profile_dark_mode_switch")
                )
            }

            if (isDevAdmin) {
                HorizontalDivider(
                    color = tokens.dividerHairline,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                var expanded by remember { mutableStateOf(false) }
                var showColorPicker by remember { mutableStateOf(false) }
                var isPickingDarkTheme by remember { mutableStateOf(false) }

                Box {
                    ProfileNavRow(
                        icon = Icons.Default.Palette,
                        title = stringResource(R.string.theme_palette),
                        tokens = tokens,
                        onClick = { expanded = true },
                        modifier = Modifier.testTag("profile_theme_palette_row")
                    )

                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        containerColor = tokens.cardSurface
                    ) {
                        val overrides = listOf(
                            ThemeOverride.SystemDefault to stringResource(R.string.system_default),
                            ThemeOverride.ForceMaleLight to "Force Male Light",
                            ThemeOverride.ForceMaleDark to "Force Male Dark",
                            ThemeOverride.ForceFemaleLight to "Force Female Light",
                            ThemeOverride.ForceFemaleDark to "Force Female Dark"
                        )
                        overrides.forEach { (override, label) ->
                            DropdownMenuItem(
                                text = { Text(label, color = tokens.headingInk) },
                                onClick = {
                                    onThemeOverride(override)
                                    expanded = false
                                }
                            )
                        }
                        HorizontalDivider(color = tokens.dividerHairline)
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.custom_color_light), color = tokens.headingInk) },
                            onClick = {
                                showColorPicker = true
                                isPickingDarkTheme = false
                                expanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.custom_color_dark), color = tokens.headingInk) },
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
                        onColorSelected = { color, dark ->
                            onGenerateTheme(color, dark)
                            showColorPicker = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileAboutSection(
    tokens: HostelPaletteTokens,
    onNavigateToPortfolio: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.about_section))

        ProfileSectionGroup(tokens = tokens) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(ShapeInnerSlot)
                        .background(tokens.tonalWellFill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = tokens.brandPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.headingInk
                    )
                    Text(
                        text = stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                }
            }

            HorizontalDivider(
                color = tokens.dividerHairline,
                thickness = 1.dp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            ProfileNavRow(
                icon = Icons.Default.Code,
                title = stringResource(R.string.about_developer),
                tokens = tokens,
                iconContainerColor = tokens.brandContainerActive,
                iconTint = tokens.onBrandContainerActive,
                onClick = onNavigateToPortfolio,
                modifier = Modifier.testTag("profile_about_developer_row")
            )
        }
    }
}

@Composable
private fun AdminActionsSheetContent(
    student: Student,
    tokens: HostelPaletteTokens,
    onManageUsers: (List<String>) -> Unit,
    onDeveloperConsole: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDevAdmin = student.admin_level == AdminLevel.DEV_ADMIN
    val routes = remember(student) {
        buildList {
            if (isDevAdmin) {
                add(Screen.AddStudent.route)
            }
            if (student.gender == Gender.MALE || isDevAdmin) {
                add(Screen.BulkDisable.route)
                if (isDevAdmin) {
                    add(Screen.PromotionScreen.route)
                }
            }
            add(Screen.PassAdminAccess.route)
        }
    }
    val isFemaleHead = student.gender == Gender.FEMALE && student.admin_level == AdminLevel.HEAD

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        HostelEmblemMedallion(
            backgroundColor = tokens.brandContainerActive,
            iconTint = tokens.onBrandContainerActive,
            icon = Icons.Default.AdminPanelSettings,
            size = 72.dp,
            iconSize = 30.dp
        )

        Text(
            text = "Admin Actions",
            style = MaterialTheme.typography.headlineSmall,
            color = tokens.headingInk
        )

        ProfileSectionGroup(tokens = tokens) {
            if (routes.isNotEmpty()) {
                ProfileNavRow(
                    icon = if (isFemaleHead) Icons.Default.AdminPanelSettings else Icons.Default.People,
                    title = stringResource(if (isFemaleHead) R.string.pass_access else R.string.manage_students),
                    tokens = tokens,
                    onClick = { onManageUsers(routes) },
                    modifier = Modifier.testTag("profile_admin_manage_users_row")
                )
            }

            if (isDevAdmin) {
                if (routes.isNotEmpty()) {
                    HorizontalDivider(
                        color = tokens.dividerHairline,
                        thickness = 1.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                ProfileNavRow(
                    icon = Icons.Default.DeveloperMode,
                    title = "Developer Console",
                    tokens = tokens,
                    iconContainerColor = if (tokens.isDark) Color(0xFFB8B5FF).copy(alpha = 0.14f) else Color(0xFFE5DEFF),
                    iconTint = if (tokens.isDark) Color(0xFFC4C2FF) else Color(0xFF3E248C),
                    onClick = onDeveloperConsole,
                    modifier = Modifier.testTag("profile_admin_dev_console_row")
                )
            }
        }
    }
}

@Composable
private fun ProfileNavRow(
    icon: ImageVector,
    title: String,
    tokens: HostelPaletteTokens,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingBadge: String? = null,
    iconContainerColor: Color = tokens.tonalWellFill,
    iconTint: Color = tokens.brandPrimary
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(ShapeInnerSlot)
                .background(iconContainerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.headingInk
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk
                )
            }
        }
        if (!trailingBadge.isNullOrBlank()) {
            Surface(
                shape = ShapePill,
                color = tokens.tonalWellFill,
                border = BorderStroke(1.dp, tokens.cardBorder),
                modifier = Modifier.padding(end = 8.dp)
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = tokens.brandPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = tokens.subtitleInk.copy(alpha = 0.6f),
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
fun ProfileSectionGroup(
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ShapeHeroCard,
        color = tokens.cardSurface,
        tonalElevation = 1.dp,
        shadowElevation = if (tokens.isDark) 0.dp else 2.dp,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

@Composable
fun ProfileItemRow(
    icon: ImageVector,
    label: String,
    value: String,
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier,
    isMonospace: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(ShapeInnerSlot)
                .background(tokens.tonalWellFill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.brandPrimary,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.subtitleInk
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = if (isMonospace) FontFamily.Monospace else null,
                    fontFeatureSettings = if (isMonospace) "tnum" else null,
                    fontWeight = FontWeight.SemiBold
                ),
                color = tokens.headingInk
            )
        }
    }
}

@Composable
fun ClearancePortalCard(onNavigateToClearancePortal: () -> Unit) {
    val tokens = LocalHostelTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("University Services")

        ProfileSectionGroup(tokens = tokens) {
            ProfileNavRow(
                icon = Icons.Default.School,
                title = "No Due Clearance Portal",
                tokens = tokens,
                iconContainerColor = tokens.brandContainerActive,
                iconTint = tokens.onBrandContainerActive,
                onClick = onNavigateToClearancePortal,
                modifier = Modifier.testTag("profile_clearance_portal_row")
            )
        }
    }
}

@Preview(name = "Profile Header Light", showBackground = true)
@Preview(
    name = "Profile Header Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ProfileHeaderPreview() {
    GCESHostelTheme {
        Surface(
            color = LocalHostelTokens.current.canvasBg,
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
@Preview(
    name = "Section Titles Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun SectionTitlePreview() {
    GCESHostelTheme {
        Surface(
            color = LocalHostelTokens.current.canvasBg,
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

@Composable
fun AuditLogsSheetContent(
    logs: List<AdminLogEntryDTO>,
    loading: Boolean,
    onClearLog: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        HostelEmblemMedallion(
            backgroundColor = tokens.brandContainerActive,
            iconTint = tokens.onBrandContainerActive,
            icon = Icons.Default.History,
            size = 72.dp,
            iconSize = 30.dp
        )

        Text(
            text = "Profile Edit History",
            style = MaterialTheme.typography.headlineSmall,
            color = tokens.headingInk
        )

        HorizontalDivider(color = tokens.dividerHairline)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 400.dp),
            contentAlignment = Alignment.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    color = tokens.brandPrimary,
                    modifier = Modifier.size(32.dp)
                )
            } else if (logs.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = tokens.subtitleInk.copy(alpha = 0.5f),
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "No modification logs",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.subtitleInk
                    )
                }
            } else {
                LazyColumn(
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
    log: AdminLogEntryDTO,
    onClearLog: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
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

    Surface(
        color = tokens.tonalWellFill,
        shape = ShapeBentoTile,
        border = BorderStroke(1.dp, tokens.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .clip(ShapeBentoTile)
            .then(
                if (isExpandable) {
                    Modifier.clickable { isExpanded = !isExpanded }
                } else {
                    Modifier
                }
            )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tokens.cardSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = details.icon,
                        contentDescription = null,
                        tint = tokens.brandPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = details.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.headingInk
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
                        color = tokens.subtitleInk
                    )
                }

                if (isExpandable) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = tokens.subtitleInk,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (log.canClear) {
                    IconButton(
                        onClick = { onClearLog(log.id) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Acknowledge Log",
                            tint = tokens.subtitleInk,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded && isExpandable) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = tokens.dividerHairline)
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "BEFORE",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.subtitleInk
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = details.before ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.bodyInk
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = tokens.subtitleInk,
                            modifier = Modifier.size(16.dp)
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AFTER",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.brandPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = details.after ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.brandPrimary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            val displayTime = remember(log.timestamp) {
                try {
                    val parsed = LocalDateTime.parse(log.timestamp)
                    val formatter = DateTimeFormatter.ofPattern("MMM dd, yyyy - hh:mm a")
                    parsed.format(formatter)
                } catch (e: Exception) {
                    log.timestamp
                }
            }
            Text(
                text = displayTime,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.subtitleInk.copy(alpha = 0.75f),
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}