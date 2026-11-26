package com.barath.gceshostel.ui.screen

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AdminLevel
import com.barath.common.data.AttendanceLevel
import com.barath.common.data.ComplaintType
import com.barath.common.data.Gender
import com.barath.common.data.Staff
import com.barath.common.data.Student
import com.barath.common.data.User
import com.barath.common.dto.DailyReviewStats
import com.barath.gceshostel.R
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.common.UiEvent
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.components.AdminBadge
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.StaggeredItem
import com.barath.gceshostel.ui.theme.DisplayFontFamily
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.Haptics
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.MotionTokens
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.theme.rememberReducedMotion
import com.barath.gceshostel.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.TimeZone

@Immutable
data class DashboardItem(
    val label: String,
    val subtitle: String = "",
    val icon: ImageVector?,
    val route: List<String>,
    val containerColor: @Composable () -> Color = { Color.Unspecified },
    val iconTint: @Composable () -> Color = { Color.Unspecified },
    val rimAccent: @Composable () -> Color = iconTint
)

@Composable
fun HomeRoute(
    onNav: (List<String>) -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val statsState by viewModel.uiState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val mealEligibility by viewModel.mealEligibility.collectAsStateWithLifecycle()
    val todayDishes by viewModel.todayDishes.collectAsStateWithLifecycle()
    val reducedMotion = rememberReducedMotion()
    val tokens = LocalHostelTokens.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowToast -> onShowToast(event.message)
                else -> {}
            }
        }
    }

    val currentUser = user
    var showSkeleton by remember { mutableStateOf(false) }
    LaunchedEffect(currentUser == null) {
        if (currentUser == null) {
            delay(300)
            showSkeleton = true
        } else {
            showSkeleton = false
        }
    }

    val phase = when {
        currentUser != null -> 2
        showSkeleton -> 1
        else -> 0
    }

    Crossfade(
        targetState = phase,
        animationSpec = if (reducedMotion) snap() else MotionTokens.fluidTween(220),
        label = "HomeRouteCrossfade"
    ) { targetPhase ->
        when (targetPhase) {
            2 -> {
                val loadedUser = currentUser ?: return@Crossfade
                val currentStatsState = statsState
                val isLoading = currentStatsState is UiState.Loading
                val stats = (currentStatsState as? UiState.Success)?.data
                val statsError = (currentStatsState as? UiState.Error)?.message

                HomeScreen(
                    user = loadedUser,
                    stats = stats,
                    isLoadingStats = isLoading,
                    statsError = statsError,
                    onRetryStats = viewModel::refresh,
                    isRefreshing = isRefreshing,
                    onRefresh = viewModel::refresh,
                    onNav = onNav,
                    onShowToast = onShowToast,
                    mealEligibility = mealEligibility,
                    todayDishes = todayDishes
                )
            }
            1 -> SkeletonHomeScreen()
            else -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.canvasBg)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    user: User,
    stats: DailyReviewStats?,
    isLoadingStats: Boolean,
    onNav: (List<String>) -> Unit,
    onShowToast: (String) -> Unit = {},
    mealEligibility: Map<String, Boolean> = emptyMap(),
    todayDishes: Map<String, String> = emptyMap(),
    statsError: String? = null,
    onRetryStats: () -> Unit = {},
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {}
) {
    val tokens = LocalHostelTokens.current
    val view = LocalView.current
    val innerPadding = LocalInnerPadding.current
    val bottomPadding = innerPadding.calculateBottomPadding() + 16.dp
    val menuItems = rememberDashboardItems(user)
    val maxLineSpan = 2

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg),
        contentAlignment = Alignment.TopCenter
    ) {
        HostelAmbientBackdrop(tokens = tokens)

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                Haptics.confirm(view)
                onRefresh()
            },
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 14.dp,
                        bottom = bottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                ) {
                    item(
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "home_header"
                    ) {
                        HomeExpressiveHeader(
                            user = user,
                            tokens = tokens,
                            onProfileClick = {
                                Haptics.clockTick(view)
                                onNav(listOf(Screen.Profile.route))
                            }
                        )
                    }

                    item(
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "home_menu_hero"
                    ) {
                        StaggeredItem(index = 0) {
                            AuroraAccordionMenuHeroCard(
                                user = user,
                                stats = stats,
                                todayDishes = todayDishes,
                                isLoading = isLoadingStats,
                                statsError = statsError,
                                onRetryStats = onRetryStats,
                                onNav = onNav,
                                onShowToast = onShowToast,
                                mealEligibility = mealEligibility,
                                tokens = tokens
                            )
                        }
                    }

                    itemsIndexed(
                        items = menuItems,
                        key = { _, item -> item.label },
                        contentType = { _, _ -> "home_action_tile" },
                        span = { index, _ ->
                            val isOddTrailing = menuItems.size % 2 == 1 && index == menuItems.lastIndex
                            GridItemSpan(if (isOddTrailing) maxLineSpan else 1)
                        }
                    ) { index, item ->
                        val isOddTrailing = menuItems.size % 2 == 1 && index == menuItems.lastIndex
                        StaggeredItem(index = index + 1) {
                            ChromaticAuroraBentoTile(
                                item = item,
                                tokens = tokens,
                                isFullWidth = isOddTrailing,
                                onClick = {
                                    Haptics.clockTick(view)
                                    onNav(item.route)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeExpressiveHeader(
    user: User,
    tokens: HostelPaletteTokens,
    onProfileClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val greeting = remember {
        val hour = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
            .get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val firstName = remember(user.name) {
        val raw = user.name.trim().split(" ").firstOrNull().orEmpty().ifBlank { "Student" }
        raw.lowercase().replaceFirstChar { it.uppercase() }
    }
    val initial = remember(user.name) {
        user.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.subtitleInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = firstName,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp
                    ),
                    color = tokens.headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val avatarClickable = if (onProfileClick != null) {
                Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onProfileClick)
            } else {
                Modifier
            }

            val avatarBg = if (tokens.isDark) tokens.brandContainerActive else tokens.brandPrimary
            val avatarInk = if (tokens.isDark) tokens.onBrandContainerActive else tokens.onBrandPrimary
            val avatarRing = if (tokens.isDark) tokens.brandPrimary.copy(alpha = 0.55f) else tokens.crestGoldHalo

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(avatarBg)
                    .border(2.dp, avatarRing, CircleShape)
                    .then(avatarClickable)
                    .testTag("home_avatar_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = avatarInk
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (user) {
                is Student -> {
                    Surface(
                        shape = ShapePill,
                        color = if (user.attendance) tokens.successBg else tokens.warningBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (user.attendance) tokens.successInk else tokens.warningInk)
                            )
                            Text(
                                text = stringResource(
                                    if (user.attendance) R.string.subtitle_mess_active else R.string.subtitle_at_home
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (user.attendance) tokens.successInk else tokens.warningInk,
                                maxLines = 1
                            )
                        }
                    }

                    if (user.admin_level != AdminLevel.NONE) {
                        AdminBadge(level = user.admin_level)
                    }
                }
                is Staff -> {
                    Surface(
                        shape = ShapePill,
                        color = tokens.brandContainerActive
                    ) {
                        Text(
                            text = user.role.displayName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.onBrandContainerActive,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberDashboardItems(user: User): List<DashboardItem> {
    val student = user as? Student
    val isAttendanceActive = student?.attendance ?: true
    val activeTokenCount = student?.active_tokens?.size ?: 0

    val attendanceSubtitle = "Update mess status"
    val viewStatusSubtitle = stringResource(R.string.subtitle_view_status)
    val menuSubtitle = stringResource(R.string.subtitle_weekly_menu)
    val tokenSubtitle = if (activeTokenCount > 0) {
        stringResource(R.string.subtitle_token_active, activeTokenCount)
    } else {
        stringResource(R.string.subtitle_token_default)
    }
    val complaintsSubtitle = stringResource(R.string.subtitle_complaints)
    val studentListSubtitle = stringResource(R.string.subtitle_student_list)

    return remember(
        user.permission,
        user is Staff,
        isAttendanceActive,
        activeTokenCount,
        attendanceSubtitle,
        viewStatusSubtitle,
        menuSubtitle,
        tokenSubtitle,
        complaintsSubtitle,
        studentListSubtitle
    ) {
        buildList {
            if (user.permission.attendanceCap.canPost) {
                add(
                    DashboardItem(
                        label = "Attendance",
                        subtitle = attendanceSubtitle,
                        icon = Screen.MyStatus.icon,
                        route = listOf(Screen.MyStatus.route),
                        containerColor = {
                            val t = LocalHostelTokens.current
                            if (isAttendanceActive) t.successBg else t.warningBg
                        },
                        iconTint = {
                            val t = LocalHostelTokens.current
                            if (isAttendanceActive) t.successInk else t.warningInk
                        }
                    )
                )
            }

            if (user.permission.attendanceCap.viewLevel == AttendanceLevel.FULL || user.permission.countPermission.canView) {
                add(
                    DashboardItem(
                        label = "View Status",
                        subtitle = viewStatusSubtitle,
                        icon = Screen.ViewStatus.icon,
                        route = listOf(Screen.ViewStatus.route),
                        containerColor = { LocalHostelTokens.current.brandContainerActive },
                        iconTint = { LocalHostelTokens.current.onBrandContainerActive },
                        rimAccent = { LocalHostelTokens.current.brandPrimary }
                    )
                )
            }

            if (user.permission.menuPermission.canView) {
                add(
                    DashboardItem(
                        label = "Menu",
                        subtitle = menuSubtitle,
                        icon = Icons.Default.RestaurantMenu,
                        route = listOf(Screen.Menu.route),
                        containerColor = { LocalHostelTokens.current.committeeGoldBg },
                        iconTint = { LocalHostelTokens.current.committeeGoldInk },
                        rimAccent = { LocalHostelTokens.current.committeeGoldBorder }
                    )
                )
            }

            if (user.permission.tokenCap.canPost) {
                add(
                    DashboardItem(
                        label = "Token",
                        subtitle = tokenSubtitle,
                        icon = Screen.Token.icon,
                        route = listOf(Screen.Token.route),
                        containerColor = { MaterialTheme.colorScheme.secondaryContainer },
                        iconTint = { MaterialTheme.colorScheme.onSecondaryContainer },
                        rimAccent = { LocalHostelTokens.current.brandPrimary }
                    )
                )
            }

            if (user.permission.complaintCapabilities.receiveLevel.isNotEmpty() || user.permission.complaintCapabilities.sendLevel != ComplaintType.NONE) {
                add(
                    DashboardItem(
                        label = "Complaints",
                        subtitle = complaintsSubtitle,
                        icon = Screen.Complaint.icon,
                        route = listOf(Screen.Complaint.route),
                        containerColor = { LocalHostelTokens.current.errorSoftBg },
                        iconTint = { LocalHostelTokens.current.errorSoftInk }
                    )
                )
            }

            if (user.permission.userCapabilities.canEdit && user !is Staff) {
                add(
                    DashboardItem(
                        label = "Student List",
                        subtitle = studentListSubtitle,
                        icon = Icons.Default.ManageAccounts,
                        route = listOf(Screen.StudentList.route),
                        containerColor = { MaterialTheme.colorScheme.tertiaryContainer },
                        iconTint = { MaterialTheme.colorScheme.onTertiaryContainer }
                    )
                )
            }
        }
    }
}

@Preview(name = "Home Screen Boys Light", showBackground = true, widthDp = 390, heightDp = 844)
@Preview(name = "Home Screen Boys Dark", showBackground = true, widthDp = 390, heightDp = 844, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun HomeScreenPreview() {
    GCESHostelTheme(isFemale = false) {
        HomeScreen(
            user = Student(
                id = "25CS501",
                name = "Barath B",
                dept = "CSE",
                gender = Gender.MALE,
                year = 3,
                attendance = true,
                isEnabled = true,
                admin_level = AdminLevel.NORMAL
            ),
            stats = null,
            isLoadingStats = false,
            todayDishes = mapOf(
                "BREAKFAST" to "Idly, Vada, Sambar & Coconut Chutney",
                "LUNCH" to "Steamed Rice, Sambar, Rasam, Curd & Poriyal",
                "DINNER" to "Chapati, Paneer Butter Masala & Veg Fried Rice"
            ),
            onNav = {}
        )
    }
}
