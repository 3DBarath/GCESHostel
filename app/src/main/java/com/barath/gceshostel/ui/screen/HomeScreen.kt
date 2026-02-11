package com.barath.gceshostel.ui.screen

// Add these imports
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.toPath
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AttendanceLevel
import com.barath.common.data.User
import com.barath.common.dto.DailyReviewStats
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.common.UiEvent
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.components.ExpressiveButton
import com.barath.gceshostel.ui.components.ExpressiveCard
import com.barath.gceshostel.ui.components.ExpressiveHeroCard
import com.barath.gceshostel.ui.components.ExpressiveScaffold
import com.barath.gceshostel.ui.theme.ExpressiveTokens
import com.barath.gceshostel.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.launch

@Immutable
data class DashboardItem(
    val label: String,
    val icon: ImageVector?,
    val route: List<String>
)

@Composable
fun HomeRoute(
    onShowToast: (String) -> Unit,
    onNav: (routes: List<String>) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val statsState by viewModel.uiState.collectAsStateWithLifecycle()

    // Handle events (toasts, etc.)
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowToast -> onShowToast(event.message)
                else -> {}
            }
        }
    }

    user?.let { currentUser ->
        val currentStatsState = statsState
        val isLoadingStats = currentStatsState is UiState.Loading
        val stats = if (currentStatsState is UiState.Success) currentStatsState.data else null

        HomeScreen(
            user = currentUser,
            stats = stats,
            isLoadingStats = isLoadingStats,
            onNav = onNav
        )
    }
}

@Composable
fun HomeScreen(
    user: User,
    stats: DailyReviewStats?,
    isLoadingStats: Boolean,
    onNav: (List<String>) -> Unit
) {
    val menuItems = remember(user) { getDashBoardItems(user = user) }
    val listState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()

    // "Pre-scrolled" behavior: Scroll to the bottom when the screen loads
    LaunchedEffect(Unit) {
        if (menuItems.isNotEmpty()) {
            // Total items: 1 (Header) + 1 (Review) + menuItems.size
            // Limit scrolling to the last item
            listState.scrollToItem(index = menuItems.size + 1)
        }
    }

    ExpressiveScaffold(
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        LazyVerticalGrid(
            state = listState,
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 16.dp, // Add top padding for status bar/header
                bottom = 100.dp, // Space for bottom bar
                start = 16.dp, // Standardize spacing
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Header / Greeting
            item(span = { GridItemSpan(2) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                        .height(180.dp) // Sufficient height for the hero shape
                ) {
                    // Decorative Background Polygon
                    val primaryColor = MaterialTheme.colorScheme.primaryContainer
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val path = ExpressiveTokens.ShapeHero.toPath().asComposePath()
                        val sizePx = size.minDimension * 1.2f
                        val left = size.width / 2f - sizePx / 2
                        val top = size.height / 2f - sizePx / 2

                        val matrix = androidx.compose.ui.graphics.Matrix()
                        matrix.translate(left, top)
                        matrix.scale(sizePx, sizePx)

                        // Center pivot for scale is 0,0 in the matrix operation relative to the translated origin?
                        // Actually standard matrix ops:
                        // 1. Scale
                        // 2. Translate
                        // Matrix order matters. Compose Matrix is pre or post?
                        // verify logic:
                        // reset()
                        // translate(left, top)
                        // scale(sizePx, sizePx) -> this scales from (0,0).
                        // The shape is normalized (0..1 approx).
                        // So scaling from 0,0 is correct if shape is around 0,0.
                        // ShapeHero (Star) from graphics-shapes is centered at 0,0 with radius 1?

                        // Assuming Shape is unit size.
                        // We want to scale it to sizePx.
                        // And move it to (left, top) - wait, if it's centered at 0,0, we want to move it to center of view?
                        // Center of view = size.width/2, size.height/2.

                        // Path.transform operates in-place or on copy?
                        // Compose Path.transform(matrix) mutates the path.
                        // Since 'path' is a fresh instance from toPath().asComposePath(), we can mutate it.
                        // Or we can create a copy.
                        val finalPath = androidx.compose.ui.graphics.Path()
                        finalPath.addPath(path)
                        finalPath.transform(matrix)

                        // Draw
                        drawPath(path = finalPath, color = primaryColor, style = Fill)
                    }

                    // Actual Header Content
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Hello,",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = user.name.split(" ").firstOrNull() ?: "User",
                            style = MaterialTheme.typography.displayMedium, // Upgraded to DisplayMedium
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Decorative Polygon Shape (Visual)
                    // We use an Icon or Box with the shape
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(120.dp)
                            .offset(x = 20.dp, y = (-20).dp)
                            .graphicsLayer {
                                rotationZ = 15f
                                alpha = 0.2f
                            }
                            .background(
                                MaterialTheme.colorScheme.primary,
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(30.dp)
                            )
                    )
                }
            }

            item(span = { GridItemSpan(2) }) {
                // Animate the Review Card in first
                StaggeredItem(index = 0) {
                    AddReviewCard(stats, isLoadingStats, onNav)
                }
            }

            itemsIndexed(
                items = menuItems,
                key = { _, item -> item.label } // Stable key based on unique label
            ) { index, item ->
                StaggeredItem(index = index + 1) {
                    ExpressiveHeroCard(
                        title = item.label,
                        icon = item.icon?.let { { Icon(it, null, modifier = Modifier.size(48.dp)) } },
                        onClick = { onNav(item.route) },
                        modifier = Modifier.height(140.dp) // Taller for Hero feel
                    )
                }
            }
        }
    }
}

@Composable
fun StaggeredItem(
    index: Int,
    content: @Composable () -> Unit
) {
    val offset = remember { Animatable(20f) } // Very subtle offset (20dp)
    val alphaAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // Standard, subtle entrance
        launch {
            offset.animateTo(
                0f,
                tween(
                    durationMillis = 300,
                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                )
            )
        }
        launch {
            alphaAnim.animateTo(
                1f,
                tween(
                    durationMillis = 200,
                    delayMillis = 0 // Instant start for alpha
                )
            )
        }
    }

    Box(
        modifier = Modifier
            .graphicsLayer {
                translationY = offset.value
                alpha = alphaAnim.value
            }
    ) {
        content()
    }
}

@Composable
fun AddReviewCard(stats: DailyReviewStats?, isLoading: Boolean, onNav: (List<String>) -> Unit) {
    val breakfastRating = stats?.breakfastStats?.averageRating?.toFloat() ?: 0f
    val lunchRating = stats?.lunchStats?.averageRating?.toFloat() ?: 0f
    val dinnerRating = stats?.dinnerStats?.averageRating?.toFloat() ?: 0f

    val listReview = mapOf(
        Pair("Breakfast", breakfastRating),
        Pair("Lunch", lunchRating),
        Pair("Dinner", dinnerRating)
    )

    ExpressiveCard(
        onClick = {}, // Non-clickable container, internal buttons are clickable
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        elevation = 0.dp // Flat on container
    ) {
        Column(
            Modifier.fillMaxWidth(),
            Arrangement.spacedBy(16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Today's Menu",
                    style = MaterialTheme.typography.headlineSmall, // Expressive
                    fontWeight = FontWeight.Bold
                )
                if (isLoading) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(Icons.Default.RestaurantMenu, null, tint = MaterialTheme.colorScheme.primary)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in listReview) {
                    Row(
                        Modifier.fillMaxWidth(),
                        Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            i.key.uppercase(), // Expressive All Caps
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        if (isLoading) {
                            // Small placeholder for rating
                            Box(
                                Modifier
                                    .size(width = 40.dp, height = 20.dp)
                                    .background(
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f),
                                        RoundedCornerShape(4.dp)
                                    )
                            )
                        } else {
                            Review(i.value)
                        }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Breakfast", "Lunch", "Dinner").forEach { meal ->
                    ExpressiveButton(
                        onClick = {
                            onNav(listOf(Screen.AddReview.createRoute(meal.uppercase())))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.surfaceTint,
                                shape = RoundedCornerShape(16.dp)
                            ),
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        contentPadding = PaddingValues(vertical = 8.dp) // Compact
                    ) {
                        Text(
                            meal.uppercase(),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Review(value: Float) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (value > 0) {
            Text(
                text = String.format("%.1f", value),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(end = 4.dp)
            )
            Icon(
                Icons.Default.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(16.dp)
            )
        } else {
            Text("-", style = MaterialTheme.typography.bodyMedium)
        }
    }
}


fun getDashBoardItems(user: User): List<DashboardItem> {
    val items = mutableListOf<DashboardItem>()

    // New unified "My Status" for students (combines attendance + daily count)
    if (user.permission.attendanceCap.canPost || user.permission.countPermission.canEnter) {
        items.add(
            DashboardItem(
                "Attendance",
                Screen.MyStatus.icon,
                listOf(Screen.MyStatus.route)
            )
        )
    }

    // New unified "View Status" for admins (combines view attendance + view count)
    if (user.permission.attendanceCap.viewLevel == AttendanceLevel.FULL || user.permission.countPermission.canView) {
        items.add(
            DashboardItem(
                "View Status",
                Screen.ViewStatus.icon,
                listOf(Screen.ViewStatus.route)
            )
        )
    }

    if (user.permission.menuPermission.canView) {
        if (user.permission.menuPermission.canEdit) {
            items.add(
                DashboardItem(
                    "Menu",
                    Icons.Default.RestaurantMenu,
                    listOf(Screen.Menu.route)
                )
            )
        } else {
            items.add(DashboardItem("Menu", Icons.Default.RestaurantMenu, listOf(Screen.Menu.route)))
        }
    }
    // TODO FUTURE RELEASE
//    if (user.permission.complaintCapabilities.sendLevel != ComplaintType.NONE || user.permission.complaintCapabilities.receiveLevel.isNotEmpty()) items.add(
//        DashboardItem("Complaint", Icons.Filled.Build, listOf(Screen.Complaint.route))
//    )
//    if (user.permission.announcementCapabilities.canSend || user.permission.announcementCapabilities.canReceive) items.add(
//        DashboardItem("Announcement", Icons.Default.RecordVoiceOver, listOf(Screen.Announcement.route))
//    )
//    if (user.permission.tokenCap.canPost) {
//        val routes = mutableListOf(Screen.Token.route)
//        if (user.permission.tokenCap.canView) {
//            routes.add(Screen.ViewToken.route)
//        }
//        items.add(
//            DashboardItem(
//                "Token",
//                Icons.Default.Egg,
//                routes.toList()
//            )
//        )
//
//    }
    if (user is com.barath.common.data.Student && (user.admin_level == com.barath.common.data.AdminLevel.HEAD || user.admin_level == com.barath.common.data.AdminLevel.HEAD_DEPT)) {
        items.add(
            DashboardItem(
                "Student List",
                Icons.Default.ManageAccounts,
                listOf(Screen.StudentList.route)
            )
        )
    }
    return items
}

