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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.*
import com.barath.common.dto.AdminLogEntryDTO
import com.barath.gceshostel.ui.components.AdminBadge
import com.barath.gceshostel.ui.components.HostelActionRow
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.HostelEmblemMedallion
import com.barath.gceshostel.ui.components.SectionTitle
import com.barath.gceshostel.ui.components.SkeletonCard
import com.barath.gceshostel.ui.theme.DisplayFontFamily
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.Haptics
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.theme.ThemeOverride
import com.barath.gceshostel.ui.util.formatDisplayId
import com.barath.gceshostel.ui.viewmodel.ProfileViewmodel
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val AUDIT_LOG_TIME_FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy - hh:mm a")

@Composable
fun ProfileRoute(
    onShowToast: (String) -> Unit,
    viewModel: ProfileViewmodel,
    onNavigateToClearancePortal: () -> Unit = {},
    onNavigateToMessReduction: (String) -> Unit = {},
    onNavigateToMessReductionStudent: () -> Unit = {},
    onNavigateToOutpass: (String) -> Unit = {},
    onNavigateToRoom: () -> Unit = {},
    onNavigateToNotifications: () -> Unit = {},
    onNavigateToDeveloperConsole: () -> Unit = {},
    onNavigateToManageUsers: (List<String>) -> Unit = {},
    onNavigateToPortfolio: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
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
        val coroutineScope = rememberCoroutineScope()
        var openingOutpass by remember { mutableStateOf(false) }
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
            onNavigateToRoom = onNavigateToRoom,
            onNavigateToNotifications = onNavigateToNotifications,
            onNavigateToMessReduction = {
                // Students use Mess Reduction in the app; staff keep the web workspace.
                if (userUiState.user is Student) {
                    onNavigateToMessReductionStudent()
                } else {
                    coroutineScope.launch {
                        onNavigateToMessReduction(viewModel.resolveMessReductionPortalUrl(userUiState.user))
                    }
                }
            },
            onNavigateToOutpass = {
                if (!openingOutpass) {
                    openingOutpass = true
                    coroutineScope.launch {
                        val url = viewModel.outpassPortalUrl()
                        openingOutpass = false
                        if (url != null) onNavigateToOutpass(url)
                        else onShowToast("Could not open Outpass. Check your internet and try again.")
                    }
                }
            },
            onNavigateToDeveloperConsole = onNavigateToDeveloperConsole,
            onNavigateToManageUsers = onNavigateToManageUsers,
            onNavigateToPortfolio = onNavigateToPortfolio,
            onNavigateToSettings = onNavigateToSettings,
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
                        backgroundColor = tokens.errorSoftBg,
                        iconTint = tokens.errorSoftInk,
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
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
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
    onNavigateToMessReduction: () -> Unit = {},
    onNavigateToOutpass: () -> Unit = {},
    onNavigateToRoom: () -> Unit = {},
    onNavigateToNotifications: () -> Unit = {},
    onNavigateToDeveloperConsole: () -> Unit = {},
    onNavigateToManageUsers: (List<String>) -> Unit = {},
    onNavigateToPortfolio: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    windowSizeClass: WindowSizeClass
) {
    val tokens = LocalHostelTokens.current
    val view = LocalView.current
    val innerPadding = LocalInnerPadding.current
    val bottomClearance = innerPadding.calculateBottomPadding() + 20.dp
    val isExpanded = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
    var showAuditLogsSheet by rememberSaveable { mutableStateOf(false) }
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onFetchLogs()
    }

    if (showAuditLogsSheet) {
        val sheetSnackbarHostState = remember { SnackbarHostState() }
        val coroutineScope = rememberCoroutineScope()
        ModalBottomSheet(
            onDismissRequest = { showAuditLogsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.cardSurface,
            dragHandle = { BottomSheetDefaults.DragHandle(color = tokens.cardBorder) }
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                AuditLogsSheetContent(
                    logs = auditLogs,
                    loading = logsLoading,
                    onClearLog = { logId ->
                        Haptics.confirm(view)
                        onClearLog(logId)
                        coroutineScope.launch {
                            sheetSnackbarHostState.showSnackbar(
                                message = "Log entry acknowledged",
                                duration = SnackbarDuration.Short
                            )
                        }
                    }
                )
                SnackbarHost(
                    hostState = sheetSnackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
    }

    if (showLogoutDialog) {
        Dialog(
            onDismissRequest = { showLogoutDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 400.dp)
                    .fillMaxWidth(),
                shape = ShapeHeroCard,
                color = tokens.cardSurface,
                tonalElevation = 2.dp,
                shadowElevation = if (tokens.isDark) 0.dp else 10.dp,
                border = BorderStroke(1.dp, tokens.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HostelEmblemMedallion(
                        backgroundColor = tokens.errorSoftBg,
                        iconTint = tokens.errorSoftInk,
                        icon = Icons.AutoMirrored.Filled.Logout,
                        size = 68.dp,
                        iconSize = 28.dp
                    )

                    Text(
                        text = "Log out?",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = tokens.headingInk,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Are you sure you want to log out of your account?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.subtitleInk,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showLogoutDialog = false },
                            shape = ShapeInnerSlot,
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("profile_logout_cancel_button")
                        ) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = tokens.headingInk
                            )
                        }

                        Button(
                            onClick = {
                                showLogoutDialog = false
                                Haptics.confirm(view)
                                onLogout()
                                onShowToast("Logged out successfully")
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.errorSoftBg,
                                contentColor = tokens.errorSoftInk
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                            shape = ShapeInnerSlot,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("profile_logout_confirm_button")
                        ) {
                            Text(
                                text = "Log out",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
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
                        onOpenSettings = {
                            Haptics.clockTick(view)
                            onNavigateToSettings()
                        }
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
                        onNavigateToMessReduction = onNavigateToMessReduction,
                        onNavigateToOutpass = onNavigateToOutpass,
                        onNavigateToRoom = onNavigateToRoom,
                        onNavigateToNotifications = onNavigateToNotifications,
                        onShowAuditLogs = { showAuditLogsSheet = true }
                    )

                    ProfileLogoutButton(
                        onClick = { showLogoutDialog = true }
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
                    onOpenSettings = {
                        Haptics.clockTick(view)
                        onNavigateToSettings()
                    }
                )

                ProfileHeader(user = user)

                ProfileDetailsSection(
                    user = user,
                    auditLogs = auditLogs,
                    onNavigateToClearancePortal = onNavigateToClearancePortal,
                    onNavigateToMessReduction = onNavigateToMessReduction,
                    onNavigateToOutpass = onNavigateToOutpass,
                    onNavigateToRoom = onNavigateToRoom,
                    onNavigateToNotifications = onNavigateToNotifications,
                    onShowAuditLogs = { showAuditLogsSheet = true }
                )

                ProfileLogoutButton(
                    onClick = { showLogoutDialog = true }
                )
            }
        }
    }
}

@Composable
private fun ProfileTopRow(
    tokens: HostelPaletteTokens,
    onOpenSettings: () -> Unit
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

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("profile_settings_button")
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = tokens.headingInk
            )
        }
    }
}

@Composable
private fun ProfileLogoutButton(onClick: () -> Unit) {
    val tokens = LocalHostelTokens.current
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = tokens.errorSoftInk
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("profile_logout_button"),
        shape = ShapeBentoTile
    ) {
        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Log out", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
    }
}

@Composable
fun ProfileHeader(
    user: User,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    val adminLevel = (user as? Student)?.admin_level
    val isPrivileged = adminLevel != null && adminLevel != AdminLevel.NONE
    val displayId = remember(user) {
        formatDisplayId((user as? Student)?.registerNumber?.toString(), user.id).ifBlank { "N/A" }
    }

    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val idLabel = if (user is Student) "Register No." else "User ID"
    val deptLabel = if (user is Student) "Department" else "Role"
    val deptValue = if (user is Student) {
        user.dept?.takeIf { it.isNotBlank() } ?: "—"
    } else {
        (user as? Staff)?.role?.displayName ?: "Staff"
    }
    val yearLabel = if (user is Student) "Year" else "Hostel"
    val yearValue = if (user is Student) {
        user.year?.let { if (it > 0) "Year $it" else "—" } ?: "—"
    } else {
        (user as? Staff)?.gender?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "All"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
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
                    .size(64.dp)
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
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = tokens.headingInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (isPrivileged) {
                    AdminBadge(adminLevel!!)
                } else {
                    Text(
                        text = if (user is Student) "Student" else (user as? Staff)?.role?.displayName ?: "Staff",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.subtitleInk,
                        modifier = Modifier
                            .clip(ShapePill)
                            .background(tokens.tonalWellFill.copy(alpha = 0.7f))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = tokens.dividerHairline, thickness = 1.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(ShapeInnerSlot)
                .background(tokens.tonalWellFill.copy(alpha = 0.35f))
                .padding(vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1.25f)
                    .clickable(enabled = displayId != "N/A", onClickLabel = "Copy ID") {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(displayId))
                    }
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "$idLabel  ⧉",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.subtitleInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = displayId,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold
                    ),
                    color = tokens.headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = deptLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.subtitleInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = deptValue,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = tokens.headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
                    .weight(0.9f)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = yearLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.subtitleInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = yearValue,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = tokens.headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ProfileDetailsSection(
    user: User,
    auditLogs: List<AdminLogEntryDTO>,
    onNavigateToClearancePortal: () -> Unit,
    onNavigateToMessReduction: () -> Unit = {},
    onNavigateToOutpass: () -> Unit = {},
    onNavigateToRoom: () -> Unit = {},
    onNavigateToNotifications: () -> Unit = {},
    onShowAuditLogs: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    val showAuditLogs = user is Student && auditLogs.isNotEmpty()
    val sectionBg = tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.52f else 0.70f)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Services")

        Surface(
            shape = ShapeBentoTile,
            color = sectionBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HostelActionRow(
                    icon = Icons.Default.School,
                    title = "No Due Clearance Portal",
                    tokens = tokens,
                    iconContainerColor = tokens.brandContainerActive,
                    iconTint = tokens.onBrandContainerActive,
                    onClick = onNavigateToClearancePortal,
                    modifier = Modifier.testTag("profile_clearance_portal_row")
                )

                HorizontalDivider(
                    color = tokens.dividerHairline,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                HostelActionRow(
                    icon = Icons.Default.RestaurantMenu,
                    title = "Mess Reduction",
                    tokens = tokens,
                    iconContainerColor = tokens.brandContainerActive,
                    iconTint = tokens.onBrandContainerActive,
                    onClick = onNavigateToMessReduction,
                    modifier = Modifier.testTag("profile_mess_reduction_row")
                )

                // Outpass is used by the girls' hostel; the Outpass server checks this again.
                if (user is Student && user.gender == Gender.FEMALE) {
                    HorizontalDivider(color = tokens.dividerHairline, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                    HostelActionRow(
                        icon = Icons.Default.ConfirmationNumber,
                        title = "Outpass",
                        tokens = tokens,
                        iconContainerColor = tokens.brandContainerActive,
                        iconTint = tokens.onBrandContainerActive,
                        onClick = onNavigateToOutpass,
                        modifier = Modifier.testTag("profile_outpass_row")
                    )
                }

                if (user is Student) {
                    HorizontalDivider(color = tokens.dividerHairline, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                    HostelActionRow(
                        icon = Icons.Default.MeetingRoom,
                        title = "Room number",
                        tokens = tokens,
                        iconContainerColor = tokens.brandContainerActive,
                        iconTint = tokens.onBrandContainerActive,
                        onClick = onNavigateToRoom,
                        modifier = Modifier.testTag("profile_room_row")
                    )
                }

                HorizontalDivider(color = tokens.dividerHairline, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                HostelActionRow(
                    icon = Icons.Default.Notifications,
                    title = "Notifications",
                    tokens = tokens,
                    iconContainerColor = tokens.brandContainerActive,
                    iconTint = tokens.onBrandContainerActive,
                    onClick = onNavigateToNotifications,
                    modifier = Modifier.testTag("profile_notifications_row")
                )

                if (showAuditLogs) {
                    HorizontalDivider(
                        color = tokens.dividerHairline,
                        thickness = 1.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    HostelActionRow(
                        icon = Icons.Default.History,
                        title = "Profile Edit History",
                        tokens = tokens,
                        iconContainerColor = tokens.brandContainerActive,
                        iconTint = tokens.onBrandContainerActive,
                        trailingBadge = auditLogs.size.toString(),
                        onClick = onShowAuditLogs,
                        modifier = Modifier.testTag("profile_audit_logs_row")
                    )
                }
            }
        }
    }
}

@Composable
fun ClearancePortalCard(onNavigateToClearancePortal: () -> Unit) {
    val tokens = LocalHostelTokens.current
    val sectionBg = tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.52f else 0.70f)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("University Services")

        Surface(
            shape = ShapeBentoTile,
            color = sectionBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            HostelActionRow(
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

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Preview(name = "Profile Screen Light", showBackground = true, widthDp = 390, heightDp = 844)
@Preview(
    name = "Profile Screen Dark",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ProfileScreenPreview() {
    GCESHostelTheme(isFemale = false) {
        ProfileScreen(
            user = Student(
                id = "25CS501",
                name = "Barath B",
                dept = "CSE",
                gender = Gender.MALE,
                year = 3,
                attendance = true,
                isEnabled = true,
                admin_level = AdminLevel.HEAD,
                registerNumber = "617723104012"
            ),
            auditLogs = listOf(
                AdminLogEntryDTO(
                    id = 1L,
                    message = "Attendance Status changed from 'false' to 'true' by Warden (STAFF_WARDEN)",
                    timestamp = "2026-11-26T09:15:00"
                ),
                AdminLogEntryDTO(
                    id = 2L,
                    message = "Weekly Diet Plan changed from 'BF:1,LN:1,DN:0' to 'BF:1,LN:1,DN:1' by Arun (HEAD)",
                    timestamp = "2026-11-25T18:30:00"
                )
            ),
            logsLoading = false,
            onFetchLogs = {},
            onClearLog = {},
            onLogout = {},
            onShowToast = {},
            windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(390.dp, 844.dp))
        )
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
                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 16.dp)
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
                        color = tokens.headingInk
                    )
                    Text(
                        text = "Changes made to your profile, attendance, or meal plan by wardens or reps will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(
                        count = logs.size,
                        key = { index -> logs[index].id },
                        contentType = { "audit_log" }
                    ) { index ->
                        val log = logs[index]
                        AuditLogItem(
                            log = log,
                            onClearLog = onClearLog,
                            modifier = Modifier.animateItem()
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
    val after: String?,
    val editedByText: String
)

@Composable
fun AuditLogItem(
    log: AdminLogEntryDTO,
    onClearLog: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    val details = remember(log.message) {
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

        val editedByText = buildString {
            append("Edited by ")
            append(actorName.ifEmpty { "System" })
            if (actorRole.isNotEmpty()) {
                append(" ($actorRole)")
            }
        }

        LogDetails(titleText, iconImage, formattedFrom, formattedTo, editedByText)
    }

    var isExpanded by rememberSaveable(log.id) { mutableStateOf(false) }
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
                        text = details.editedByText,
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
                    parsed.format(AUDIT_LOG_TIME_FORMATTER)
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