package com.barath.gceshostel.ui.screen


import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.toPath
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.*
import com.barath.common.dto.DailyReviewStats
import com.barath.gceshostel.R
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.common.UiEvent
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.components.ExpressiveButton
import com.barath.gceshostel.ui.components.ExpressiveCard
import com.barath.gceshostel.ui.components.ExpressiveHeroCard
import com.barath.gceshostel.ui.components.ExpressiveScaffold
import com.barath.gceshostel.ui.theme.ExpressiveTokens
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.launch
import java.util.*

@Immutable
data class DashboardItem(
    val label: String,
    val icon: ImageVector?,
    val route: List<String>,
    val containerColor: @Composable () -> Color = { Color.Unspecified }
)

@Composable
fun HomeRoute(
    onShowToast: (String) -> Unit,
    onNav: (routes: List<String>) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val statsState by viewModel.uiState.collectAsStateWithLifecycle()
    val mealEligibility by viewModel.mealEligibility.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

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
            mealEligibility = mealEligibility,
            onNav = onNav,
            onShowToast = onShowToast,
            snackbarHostState = snackbarHostState
        )
    }
}

@Composable
fun HomeScreen(
    user: User,
    stats: DailyReviewStats?,
    isLoadingStats: Boolean,
    onNav: (List<String>) -> Unit,
    onShowToast: (String) -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    mealEligibility: Map<String, Boolean> = emptyMap()
) {
    val menuItems = remember(user) { getDashBoardItems(user = user) }

    // Cache configuration values to avoid recomposition scope expansion
    val configuration = LocalConfiguration.current
    val screenHeightDp = configuration.screenHeightDp
    val screenWidthDp = configuration.screenWidthDp

    val scope = rememberCoroutineScope()

    ExpressiveScaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 150.dp),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = LocalInnerPadding.current.calculateBottomPadding() + 16.dp, // Extra padding to clear bottom navigation and show end of list
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {

            item(span = { GridItemSpan(maxLineSpan) }) {
                val headerHeight = (screenHeightDp * 0.11f).coerceIn(70f, 110f).dp

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(headerHeight)
                ) {
                    val primaryColor = MaterialTheme.colorScheme.primaryContainer
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val path = ExpressiveTokens.ShapeHero.toPath().asComposePath()
                        val sizePx = size.minDimension * 1.2f
                        val left = size.width / 2f - sizePx / 2
                        val top = size.height / 2f - sizePx / 2

                        val matrix = Matrix()
                        matrix.translate(left, top)
                        matrix.scale(sizePx, sizePx)

                        val finalPath = Path()
                        finalPath.addPath(path)
                        finalPath.transform(matrix)

                        drawPath(path = finalPath, color = primaryColor, style = Fill)
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = stringResource(R.string.greeting_prefix),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val name = user.name.split(" ").firstOrNull() ?: "User"
                        Text(
                            text = name,
                            style = MaterialTheme.typography.displayMedium,
                            fontSize = (screenWidthDp * 0.092f).coerceIn(32f, 45f).sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(80.dp)
                            .offset(x = 10.dp, y = (-10).dp)
                            .graphicsLayer {
                                rotationZ = 15f
                                alpha = 0.2f
                            }
                            .background(
                                MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(24.dp)
                            )
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {

                StaggeredItem(index = 0) {
                    AddReviewCard(user, stats, isLoadingStats, onNav, onShowToast, mealEligibility)
                }
            }

            itemsIndexed(
                items = menuItems,
                key = { _, item -> item.label }
            ) { index, item ->
                StaggeredItem(index = index + 1) {
                    val cardColor = item.containerColor()
                    ExpressiveHeroCard(
                        title = item.label,
                        icon = item.icon?.let { { Icon(it, null, modifier = Modifier.size(48.dp)) } },
                        onClick = { onNav(item.route) },
                        modifier = Modifier.aspectRatio(1.3f),
                        containerColor = if (cardColor != Color.Unspecified) cardColor else MaterialTheme.colorScheme.primaryContainer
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
    val isInspection = androidx.compose.ui.platform.LocalInspectionMode.current
    val offset = remember { Animatable(if (isInspection) 0f else 20f) }
    val alphaAnim = remember { Animatable(if (isInspection) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!isInspection) {
            launch {
                offset.animateTo(
                    0f,
                    tween(
                        durationMillis = 300,
                        easing = FastOutSlowInEasing
                    )
                )
            }
            launch {
                alphaAnim.animateTo(
                    1f,
                    tween(
                        durationMillis = 200,
                        delayMillis = 0
                    )
                )
            }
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

private data class MealWindow(val openHour: Int, val openMinute: Int)

private val mealWindows = mapOf(
    "BREAKFAST" to MealWindow(7, 30),
    "LUNCH" to MealWindow(12, 30),
    "DINNER" to MealWindow(19, 30)
)

private fun isMealOpen(meal: String, currentMinutes: Int): Boolean {
    val window = mealWindows[meal.uppercase()] ?: return true
    return currentMinutes >= window.openHour * 60 + window.openMinute
}

private fun mealOpenTimeLabel(meal: String): String {
    val window = mealWindows[meal.uppercase()] ?: return ""
    val h = window.openHour
    val m = window.openMinute
    val suffix = if (h < 12) "AM" else "PM"
    val displayH = if (h > 12) h - 12 else if (h == 0) 12 else h
    return "Opens ${displayH}:${m.toString().padStart(2, '0')} $suffix"
}

@Composable
fun AddReviewCard(
    user: User,
    stats: DailyReviewStats?,
    isLoading: Boolean,
    onNav: (List<String>) -> Unit,
    onShowToast: (String) -> Unit = {},
    mealEligibility: Map<String, Boolean> = emptyMap()
) {
    val breakfastRating = stats?.breakfastStats?.averageRating?.toFloat() ?: 0f
    val lunchRating = stats?.lunchStats?.averageRating?.toFloat() ?: 0f
    val dinnerRating = stats?.dinnerStats?.averageRating?.toFloat() ?: 0f

    val listReview = remember(breakfastRating, lunchRating, dinnerRating) {
        mapOf(
            "Breakfast" to breakfastRating,
            "Lunch" to lunchRating,
            "Dinner" to dinnerRating
        )
    }

    // Compute current time once to avoid Calendar allocations on every recomposition
    val currentMinutes = remember {
        Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
            .let { cal -> cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE) }
    }

    val scope = rememberCoroutineScope()

    ExpressiveCard(
        onClick = {},
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        elevation = 0.dp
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
                    stringResource(R.string.todays_menu),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                if (isLoading) {
                    CircularProgressIndicator(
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
                        Column {
                            Text(
                                i.key.uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                            )
                        }
                        if (isLoading) {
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
                    val isUserAtHome = user is Student && !user.attendance
                    val isTimeOpen = isMealOpen(meal, currentMinutes)
                    val hasPermission = user.permission.reviewCap.canPost
                    val isEnrolled = mealEligibility[meal.uppercase()] ?: true
                    val isOpen = isTimeOpen && hasPermission && !isUserAtHome && isEnrolled
                    ExpressiveButton(
                        onClick = {
                            if (isOpen) {
                                onNav(listOf(Screen.AddReview.createRoute(meal.uppercase())))
                            } else {
                                val reason = when {
                                    !isTimeOpen -> "${meal.lowercase().replaceFirstChar { it.titlecase() }} review ${mealOpenTimeLabel(meal).lowercase()}"
                                    isUserAtHome -> "You are not registered for mess food today"
                                    else -> "Review is currently unavailable"
                                }
                                onShowToast(reason)
                            }
                        },
                        enabled = isEnrolled,
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = 1.dp,
                                color = if (isOpen) MaterialTheme.colorScheme.surfaceTint else Color.Transparent,
                                shape = RoundedCornerShape(16.dp)
                            ),
                        containerColor = if (isOpen)
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        else
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.06f),
                        contentColor = if (isOpen)
                            MaterialTheme.colorScheme.onPrimaryContainer
                        else
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.4f),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (!isOpen) {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                }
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
    }
}

@Composable
fun Review(value: Float) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (value > 0f) {
            Text(
                text = "%.1f".format(value),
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

    if (user.permission.attendanceCap.canPost) {
        items.add(
            DashboardItem(
                label = "Attendance",
                icon = Screen.MyStatus.icon,
                route = listOf(Screen.MyStatus.route)
            )
        )
    }

    if (user.permission.attendanceCap.viewLevel == AttendanceLevel.FULL || user.permission.countPermission.canView) {
        items.add(
            DashboardItem(
                label = "View Status",
                icon = Screen.ViewStatus.icon,
                route = listOf(Screen.ViewStatus.route)
            )
        )
    }

    if (user.permission.menuPermission.canView) {
        items.add(
            DashboardItem(
                label = "Menu",
                icon = Icons.Default.RestaurantMenu,
                route = listOf(Screen.Menu.route)
            )
        )
    }

    if (user.permission.tokenCap.canPost) {
        items.add(
            DashboardItem(
                label = "Token",
                icon = Screen.Token.icon,
                route = listOf(Screen.Token.route)
            )
        )
    }



//    if (user.permission.complaintCapabilities.receiveLevel.isNotEmpty() || user.permission.complaintCapabilities.sendLevel != ComplaintType.NONE) {
//        items.add(
//            DashboardItem(
//                label = "Complaints",
//                icon = Screen.Complaint.icon,
//                route = listOf(Screen.Complaint.route)
//            )
//        )
//    }
    
    if (user.permission.userCapabilities.canEdit && user !is Staff) {
        items.add(
            DashboardItem(
                label = "Student List",
                icon = Icons.Default.ManageAccounts,
                route = listOf(Screen.StudentList.route)
            )
        )
    }
    return items
}

@Preview(name = "Small Phone", device = "spec:width=360dp,height=640dp,dpi=320", showBackground = true)
@Preview(name = "Normal Phone", device = "spec:width=390dp,height=844dp,dpi=320", showBackground = true)
@Preview(name = "Large Phone", device = "spec:width=430dp,height=932dp,dpi=320", showBackground = true)
@Preview(name = "Dark Theme", device = "spec:width=390dp,height=844dp,dpi=320", showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun HomeScreenPreview() {
    GCESHostelTheme {
        HomeScreen(
            user = Student(
                id = "25CS501",
                name = "Christopher",
                dept = "CS",
                gender = Gender.MALE,
                year = 3,
                attendance = true,
                isEnabled = true,
                admin_level = AdminLevel.DEV_ADMIN
            ),
            stats = null,
            isLoadingStats = false,
            onNav = {}
        )
    }
}