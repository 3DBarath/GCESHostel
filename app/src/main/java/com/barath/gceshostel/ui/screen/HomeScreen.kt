package com.barath.gceshostel.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.*
import com.barath.common.dto.DailyReviewStats
import com.barath.gceshostel.R
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.common.UiEvent
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.launch
import java.util.*

// Shared Geometry Tokens
private val HeroCardShape = RoundedCornerShape(28.dp)
private val BentoTileShape = RoundedCornerShape(24.dp)
private val InnerSlotShape = RoundedCornerShape(16.dp)
private val SquircleMedallionShape = RoundedCornerShape(16.dp)
private val CapsuleShape = RoundedCornerShape(100.dp)
private val DecorativeSquircleShape = RoundedCornerShape(24.dp)

private val M3ScallopedPolygon = RoundedPolygon.star(
    numVerticesPerRadius = 12,
    innerRadius = 0.72f,
    rounding = CornerRounding(radius = 0.4f)
)

@Immutable
data class DashboardItem(
    val label: String,
    val icon: ImageVector?,
    val route: List<String>,
    val containerColor: @Composable () -> Color = { Color.Unspecified }
)

@Composable
fun HomeRoute(
    onNav: (List<String>) -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val statsState by viewModel.uiState.collectAsStateWithLifecycle()
    val mealEligibility by viewModel.mealEligibility.collectAsStateWithLifecycle()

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
        val isLoading = currentStatsState is UiState.Loading
        val stats = if (currentStatsState is UiState.Success) currentStatsState.data else null

        HomeScreen(
            user = currentUser,
            stats = stats,
            isLoadingStats = isLoading,
            onNav = onNav,
            onShowToast = onShowToast,
            mealEligibility = mealEligibility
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
    mealEligibility: Map<String, Boolean> = emptyMap()
) {
    val tokens = LocalHostelTokens.current
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp
    val screenHeightDp = configuration.screenHeightDp

    val menuItems = remember(user) { getDashBoardItems(user) }
    val maxLineSpan = 2

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg)
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 20.dp,
                bottom = 100.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // ─── Header: Scalloped Cookie + Tilted Squircle + Two-Tone Greeting
            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeExpressiveHeader(
                    user = user,
                    tokens = tokens,
                    screenWidthDp = screenWidthDp,
                    screenHeightDp = screenHeightDp
                )
            }

            // ─── Collapsed 3-Slot Live Meal Hero Card
            item(span = { GridItemSpan(maxLineSpan) }) {
                StaggeredItem(index = 0) {
                    CollapsedTodayMenuHeroCard(
                        user = user,
                        stats = stats,
                        isLoading = isLoadingStats,
                        onNav = onNav,
                        onShowToast = onShowToast,
                        mealEligibility = mealEligibility,
                        tokens = tokens
                    )
                }
            }

            // ─── Tactile 2x2 Bento Action Grid (Attendance, View Status, Menu, Token, etc.)
            itemsIndexed(
                items = menuItems,
                key = { _, item -> item.label }
            ) { index, item ->
                StaggeredItem(index = index + 1) {
                    TactileBentoActionTile(
                        item = item,
                        tokens = tokens,
                        onClick = {
                            // [TODO: Agent A — wire navigation callback]
                            onNav(item.route)
                        }
                    )
                }
            }
        }
    }
}

/**
 * Home Expressive Header:
 * - Caches M3 scalloped cookie path across recompositions.
 * - Tilted squircle rotated 14deg on top-right.
 * - Two-Tone Greeting ("Hello," in SubtitleInk & user's first name in ExtraBold BrandPrimary).
 */
@Composable
fun HomeExpressiveHeader(
    user: User,
    tokens: HostelPaletteTokens,
    screenWidthDp: Int,
    screenHeightDp: Int,
    modifier: Modifier = Modifier
) {
    val headerHeight = (screenHeightDp * 0.11f).coerceIn(76f, 110f).dp
    val rawPolygonPath = remember { M3ScallopedPolygon.toPath().asComposePath() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(headerHeight)
    ) {
        // Scalloped Cookie Blob in BlobAccentPrimary
        Canvas(
            modifier = Modifier
                .size(160.dp)
                .offset(x = (-30).dp, y = (-20).dp)
                .graphicsLayer { clip = false }
        ) {
            val sizePx = size.minDimension * 1.1f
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
            drawPath(path = finalPath, color = tokens.blobAccentPrimary, style = Fill)
        }

        // Tilted squircle in BlobAccentSecondary on top-right
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(80.dp)
                .offset(x = 10.dp, y = (-8).dp)
                .rotate(14f)
                .clip(DecorativeSquircleShape)
                .background(tokens.blobAccentSecondary)
        )

        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(R.string.greeting_prefix),
                style = TextStyle(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = tokens.subtitleInk
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val name = user.name.split(" ").firstOrNull() ?: "Student"
            Text(
                text = name.uppercase(),
                style = TextStyle(
                    fontSize = (screenWidthDp * 0.088f).coerceIn(30f, 40f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.02).sp,
                    color = tokens.brandPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Today's Menu Card:
 * Retains the beloved original layout (meal breakdown rows with rating stars + horizontal review CTA bar at the bottom),
 * elevated with the new Daylight Material 3 aesthetic:
 * - Pure white Bento card container (HeroCardShape 28dp, 1.5dp pure white border, diffused daylight shadow).
 * - Warm gold star ratings for live ratings, and soft "Menu pending" capsule pill instead of a raw "-".
 * - Tactile bottom review buttons with spring touch response, lock indicator icons, and BrandPrimary accents.
 */
@Composable
fun CollapsedTodayMenuHeroCard(
    user: User,
    stats: DailyReviewStats?,
    isLoading: Boolean,
    onNav: (List<String>) -> Unit,
    onShowToast: (String) -> Unit,
    mealEligibility: Map<String, Boolean>,
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    val breakfastRating = stats?.breakfastStats?.averageRating?.toFloat() ?: 0f
    val lunchRating = stats?.lunchStats?.averageRating?.toFloat() ?: 0f
    val dinnerRating = stats?.dinnerStats?.averageRating?.toFloat() ?: 0f

    val listReview = remember(breakfastRating, lunchRating, dinnerRating) {
        listOf(
            "BREAKFAST" to breakfastRating,
            "LUNCH" to lunchRating,
            "DINNER" to dinnerRating
        )
    }

    val currentMinutes = remember {
        Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
            .let { cal -> cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE) }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 14.dp,
                shape = HeroCardShape,
                ambientColor = tokens.brandPrimary.copy(alpha = 0.06f),
                spotColor = tokens.brandPrimary.copy(alpha = 0.10f)
            )
            .border(
                width = 1.5.dp,
                color = Color.White.copy(alpha = 0.95f),
                shape = HeroCardShape
            ),
        shape = HeroCardShape,
        color = tokens.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(SquircleMedallionShape)
                            .background(tokens.tonalWellFill),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestaurantMenu,
                            contentDescription = null,
                            tint = tokens.brandPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.todays_menu),
                        style = TextStyle(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = tokens.headingInk
                        )
                    )
                }

                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = tokens.brandPrimary
                    )
                }
            }

            // Meal Rating Breakdown Rows (Original list layout, upgraded with Daylight tokens)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listReview.forEach { (mealName, rating) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(InnerSlotShape)
                            .background(tokens.tonalWellFill.copy(alpha = 0.5f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = mealName,
                            style = TextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.04.sp,
                                color = tokens.headingInk
                            )
                        )

                        if (isLoading) {
                            Box(
                                modifier = Modifier
                                    .size(width = 44.dp, height = 20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(tokens.subtitleInk.copy(alpha = 0.1f))
                            )
                        } else if (rating > 0f) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "%.1f".format(rating),
                                    style = TextStyle(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.headingInk
                                    )
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = tokens.committeeGoldBorder,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            Surface(
                                shape = CapsuleShape,
                                color = tokens.cardSurface
                            ) {
                                Text(
                                    text = "Menu pending",
                                    style = TextStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = tokens.subtitleInk
                                    ),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Review Action Bar (Original horizontal 3-button layout, elevated with spring physics and Daylight tokens)
            val mealWindows = mapOf(
                "BREAKFAST" to (7 * 60 + 30),
                "LUNCH" to (12 * 60 + 30),
                "DINNER" to (19 * 60 + 30)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Breakfast", "Lunch", "Dinner").forEach { meal ->
                    val mealKey = meal.uppercase()
                    val openMin = mealWindows[mealKey] ?: 0
                    val isUserAtHome = user is Student && !user.attendance
                    val isTimeOpen = currentMinutes >= openMin
                    val hasPermission = user.permission.reviewCap.canPost
                    val isEnrolled = mealEligibility[mealKey] ?: true
                    val isOpen = isTimeOpen && hasPermission && !isUserAtHome && isEnrolled

                    HomeMealReviewButton(
                        meal = meal,
                        isOpen = isOpen,
                        isEnrolled = isEnrolled,
                        tokens = tokens,
                        onClick = {
                            if (isOpen) {
                                onNav(listOf(Screen.AddReview.createRoute(mealKey)))
                            } else {
                                val reason = when {
                                    !isTimeOpen -> "$meal review opens later today"
                                    isUserAtHome -> "You are not registered for mess food today"
                                    !isEnrolled -> "Not enrolled for $meal"
                                    else -> "Review is currently unavailable"
                                }
                                onShowToast(reason)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun HomeMealReviewButton(
    meal: String,
    isOpen: Boolean,
    isEnrolled: Boolean,
    tokens: HostelPaletteTokens,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && isEnrolled) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "MealBtnScale"
    )

    Surface(
        onClick = onClick,
        enabled = isEnrolled,
        modifier = modifier
            .height(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = if (isOpen) tokens.brandContainerActive else tokens.tonalWellFill,
        border = if (isOpen) androidx.compose.foundation.BorderStroke(1.dp, tokens.brandPrimary.copy(alpha = 0.3f)) else null
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (!isOpen) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = tokens.lockedChipInk,
                    modifier = Modifier.size(11.dp)
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = meal.uppercase(),
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.05.sp,
                    color = if (isOpen) tokens.brandPrimary else tokens.lockedChipInk
                )
            )
        }
    }
}

/**
 * Tactile 2x2 Bento Action Grid Tile:
 * - Sculpted BentoTileShape (24dp) over CanvasBg with 1.5dp pure white border.
 * - 52dp TonalSurface squircle medallion (16dp radius) tinted with BrandPrimary.
 * - 0.96x spring scale press response evaluated inside graphicsLayer.
 */
@Composable
fun TactileBentoActionTile(
    item: DashboardItem,
    tokens: HostelPaletteTokens,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "BentoScale"
    )

    Surface(
        modifier = modifier
            .aspectRatio(1.25f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = 10.dp,
                shape = BentoTileShape,
                ambientColor = tokens.brandPrimary.copy(alpha = 0.05f),
                spotColor = tokens.brandPrimary.copy(alpha = 0.08f)
            )
            .border(
                width = 1.5.dp,
                color = Color.White.copy(alpha = 0.95f),
                shape = BentoTileShape
            )
            .clip(BentoTileShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = BentoTileShape,
        color = tokens.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(SquircleMedallionShape)
                    .background(tokens.tonalWellFill),
                contentAlignment = Alignment.Center
            ) {
                if (item.icon != null) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = tokens.brandPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Text(
                text = item.label,
                style = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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

    if (user.permission.complaintCapabilities.receiveLevel.isNotEmpty() || user.permission.complaintCapabilities.sendLevel != ComplaintType.NONE) {
        items.add(
            DashboardItem(
                label = "Complaints",
                icon = Screen.Complaint.icon,
                route = listOf(Screen.Complaint.route)
            )
        )
    }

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

@Preview(name = "Home Screen Boys", showBackground = true, widthDp = 390, heightDp = 844)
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
            onNav = {}
        )
    }
}
