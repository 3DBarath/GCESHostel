package com.barath.gceshostel.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.DinnerDining
import androidx.compose.material.icons.filled.FreeBreakfast
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LunchDining
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.*
import com.barath.common.dto.DailyReviewStats
import com.barath.gceshostel.R
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.common.UiEvent
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.components.AdminBadge
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.theme.DisplayFontFamily
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.launch
import java.util.*

@Immutable
data class DashboardItem(
    val label: String,
    val icon: ImageVector?,
    val route: List<String>,
    val containerColor: @Composable () -> Color = { Color.Unspecified },
    val iconTint: @Composable () -> Color = { Color.Unspecified }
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

    val currentUser = user
    if (currentUser != null) {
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
    } else {
        SkeletonHomeScreen()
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
    val innerPadding = LocalInnerPadding.current
    val bottomPadding = innerPadding.calculateBottomPadding() + 16.dp
    val menuItems = remember(user) { getDashBoardItems(user) }
    val maxLineSpan = 2

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg),
        contentAlignment = Alignment.TopCenter
    ) {
        HostelAmbientBackdrop(tokens = tokens)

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
            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeExpressiveHeader(
                    user = user,
                    tokens = tokens,
                    onProfileClick = { onNav(listOf(Screen.Profile.route)) }
                )
            }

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

            itemsIndexed(
                items = menuItems,
                key = { _, item -> item.label },
                span = { index, _ ->
                    val isOddTrailing = menuItems.size % 2 == 1 && index == menuItems.lastIndex
                    GridItemSpan(if (isOddTrailing) maxLineSpan else 1)
                }
            ) { index, item ->
                val isOddTrailing = menuItems.size % 2 == 1 && index == menuItems.lastIndex
                StaggeredItem(index = index + 1) {
                    TactileBentoActionTile(
                        item = item,
                        tokens = tokens,
                        isFullWidth = isOddTrailing,
                        onClick = { onNav(item.route) }
                    )
                }
            }
        }
    }
}

@Composable
fun HomeExpressiveHeader(
    user: User,
    tokens: HostelPaletteTokens,
    screenWidthDp: Int = 0,
    screenHeightDp: Int = 0,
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
                    .clickable(onClick = onProfileClick)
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
                    val deptText = listOfNotNull(
                        user.dept?.takeIf { it.isNotBlank() },
                        user.year?.let { "Yr $it" }
                    ).joinToString(" • ")

                    if (deptText.isNotBlank()) {
                        Surface(
                            shape = ShapePill,
                            color = tokens.cardSurface,
                            shadowElevation = if (tokens.isDark) 0.dp else 1.dp,
                            border = BorderStroke(1.dp, tokens.cardBorder)
                        ) {
                            Text(
                                text = deptText,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = tokens.bodyInk,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Surface(
                        shape = ShapePill,
                        color = if (user.attendance) tokens.successBg else tokens.warningBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
                                text = if (user.attendance) "Mess Active" else "At Home",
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

private data class HomeMealRowModel(
    val title: String,
    val key: String,
    val openMinute: Int,
    val icon: ImageVector,
    val rating: Float
)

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

    val meals = remember(breakfastRating, lunchRating, dinnerRating) {
        listOf(
            HomeMealRowModel("Breakfast", "BREAKFAST", 7 * 60 + 30, Icons.Default.FreeBreakfast, breakfastRating),
            HomeMealRowModel("Lunch", "LUNCH", 12 * 60 + 30, Icons.Default.LunchDining, lunchRating),
            HomeMealRowModel("Dinner", "DINNER", 19 * 60 + 30, Icons.Default.DinnerDining, dinnerRating)
        )
    }

    val currentMinutes = remember {
        Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
            .let { cal -> cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE) }
    }

    val isUserAtHome = user is Student && !user.attendance
    val hasReviewPermission = user.permission.reviewCap.canPost

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ShapeHeroCard,
        color = tokens.cardSurface,
        tonalElevation = 1.dp,
        shadowElevation = if (tokens.isDark) 0.dp else 3.dp,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(ShapeInnerSlot)
                            .background(tokens.brandContainerActive),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestaurantMenu,
                            contentDescription = null,
                            tint = tokens.onBrandContainerActive,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.todays_menu),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = tokens.headingInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = tokens.brandPrimary
                    )
                } else if (user.permission.menuPermission.canView) {
                    Surface(
                        onClick = { onNav(listOf(Screen.Menu.route)) },
                        shape = ShapePill,
                        color = tokens.brandContainerActive,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_view_full_menu")
                    ) {
                        Text(
                            text = stringResource(R.string.full_menu),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = tokens.onBrandContainerActive,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Unified Meal Rating & Review Rows
            Surface(
                shape = ShapeInnerSlot,
                color = tokens.tonalWellFill,
                border = BorderStroke(1.dp, tokens.dividerHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    meals.forEachIndexed { index, meal ->
                        val isTimeOpen = currentMinutes >= meal.openMinute
                        val isEnrolled = mealEligibility[meal.key] ?: true
                        val isOpen = isTimeOpen && hasReviewPermission && !isUserAtHome && isEnrolled

                        val (mealBadgeBg, mealBadgeInk) = when (meal.key) {
                            "BREAKFAST" -> tokens.committeeGoldBg to tokens.committeeGoldInk
                            "LUNCH" -> tokens.successBg to tokens.successInk
                            else -> tokens.brandContainerActive to tokens.onBrandContainerActive
                        }

                        val onRowClick = {
                            if (isOpen) {
                                onNav(listOf(Screen.AddReview.createRoute(meal.key)))
                            } else {
                                val reason = when {
                                    !isTimeOpen -> "${meal.title} review opens later today"
                                    isUserAtHome -> "You are not registered for mess food today"
                                    !isEnrolled -> "Not enrolled for ${meal.title}"
                                    else -> "Review is currently unavailable"
                                }
                                onShowToast(reason)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 58.dp)
                                .clickable(enabled = isEnrolled, onClick = onRowClick)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("home_review_${meal.title.lowercase()}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(mealBadgeBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = meal.icon,
                                        contentDescription = null,
                                        tint = mealBadgeInk,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = meal.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isEnrolled) tokens.headingInk else tokens.subtitleInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isLoading) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 48.dp, height = 24.dp)
                                            .clip(ShapePill)
                                            .background(tokens.cardBorder)
                                    )
                                } else if (meal.rating > 0f) {
                                    Surface(
                                        shape = ShapePill,
                                        color = tokens.committeeGoldBg,
                                        border = BorderStroke(
                                            1.dp,
                                            tokens.committeeGoldBorder.copy(alpha = if (tokens.isDark) 0.45f else 0.7f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "%.1f".format(meal.rating),
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = tokens.committeeGoldInk
                                            )
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = null,
                                                tint = tokens.committeeGoldInk,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }

                                if (isOpen) {
                                    Surface(
                                        shape = ShapePill,
                                        color = tokens.brandPrimary
                                    ) {
                                        Text(
                                            text = stringResource(R.string.rate_action),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = tokens.onBrandPrimary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(tokens.lockedChipBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "${meal.title} locked",
                                            tint = tokens.lockedChipInk,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (index < meals.lastIndex) {
                            HorizontalDivider(
                                color = tokens.dividerHairline,
                                thickness = 1.dp,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TactileBentoActionTile(
    item: DashboardItem,
    tokens: HostelPaletteTokens,
    onClick: () -> Unit,
    isFullWidth: Boolean = false,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = 0.75f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "TileScale"
    )

    val tileTag = remember(item.label) {
        "home_action_${item.label.lowercase().replace(' ', '_')}"
    }

    val resolvedBadgeBg = item.containerColor().let {
        if (it != Color.Unspecified) it else tokens.tonalWellFill
    }
    val resolvedIconTint = item.iconTint().let {
        if (it != Color.Unspecified) it else tokens.brandPrimary
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (isFullWidth) 72.dp else 104.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag(tileTag),
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        tonalElevation = 1.dp,
        shadowElevation = if (tokens.isDark) 0.dp else 3.dp,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Soft corner bloom (light mode) + subtle silhouette watermark (light & dark)
            val bloomAlignment = if (isFullWidth) Alignment.CenterEnd else Alignment.BottomEnd
            val bloomOffsetX = if (isFullWidth) (-40).dp else 24.dp
            val bloomOffsetY = if (isFullWidth) 8.dp else 24.dp
            val tileWellBg = if (tokens.isDark) resolvedIconTint.copy(alpha = 0.13f) else resolvedBadgeBg
            val tileWellBorder = if (tokens.isDark) resolvedIconTint.copy(alpha = 0.22f) else resolvedIconTint.copy(alpha = 0.16f)

            if (!tokens.isDark) {
                Box(
                    modifier = Modifier
                        .size(if (isFullWidth) 88.dp else 98.dp)
                        .align(bloomAlignment)
                        .offset(x = bloomOffsetX, y = bloomOffsetY)
                        .clip(CircleShape)
                        .background(resolvedBadgeBg.copy(alpha = 0.50f))
                )
            }

            if (item.icon != null) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = resolvedIconTint.copy(alpha = if (tokens.isDark) 0.08f else 0.15f),
                    modifier = Modifier
                        .size(if (isFullWidth) 62.dp else 72.dp)
                        .align(bloomAlignment)
                        .offset(
                            x = if (isFullWidth) (-48).dp else 10.dp,
                            y = if (isFullWidth) 6.dp else 10.dp
                        )
                        .rotate(-14f)
                )
            }

            if (isFullWidth) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(ShapeInnerSlot)
                            .background(tileWellBg)
                            .border(1.dp, tileWellBorder, ShapeInnerSlot),
                        contentAlignment = Alignment.Center
                    ) {
                        if (item.icon != null) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = resolvedIconTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.headingInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(tokens.tonalWellFill),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = tokens.subtitleInk,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(ShapeInnerSlot)
                                .background(tileWellBg)
                                .border(1.dp, tileWellBorder, ShapeInnerSlot),
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.icon != null) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = resolvedIconTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(tokens.tonalWellFill),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = tokens.subtitleInk,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.headingInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
    val isInspection = LocalInspectionMode.current
    val offset = remember { Animatable(if (isInspection) 0f else 18f) }
    val alphaAnim = remember { Animatable(if (isInspection) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!isInspection) {
            val delay = (index * 30).coerceAtMost(150)
            launch {
                offset.animateTo(
                    0f,
                    tween(
                        durationMillis = 260,
                        delayMillis = delay,
                        easing = FastOutSlowInEasing
                    )
                )
            }
            launch {
                alphaAnim.animateTo(
                    1f,
                    tween(
                        durationMillis = 200,
                        delayMillis = delay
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
                route = listOf(Screen.MyStatus.route),
                containerColor = { LocalHostelTokens.current.successBg },
                iconTint = { LocalHostelTokens.current.successInk }
            )
        )
    }

    if (user.permission.attendanceCap.viewLevel == AttendanceLevel.FULL || user.permission.countPermission.canView) {
        items.add(
            DashboardItem(
                label = "View Status",
                icon = Screen.ViewStatus.icon,
                route = listOf(Screen.ViewStatus.route),
                containerColor = { LocalHostelTokens.current.brandContainerActive },
                iconTint = { LocalHostelTokens.current.onBrandContainerActive }
            )
        )
    }

    if (user.permission.menuPermission.canView) {
        items.add(
            DashboardItem(
                label = "Menu",
                icon = Icons.Default.RestaurantMenu,
                route = listOf(Screen.Menu.route),
                containerColor = { LocalHostelTokens.current.committeeGoldBg },
                iconTint = { LocalHostelTokens.current.committeeGoldInk }
            )
        )
    }

    if (user.permission.tokenCap.canPost) {
        items.add(
            DashboardItem(
                label = "Token",
                icon = Screen.Token.icon,
                route = listOf(Screen.Token.route),
                containerColor = { MaterialTheme.colorScheme.secondaryContainer },
                iconTint = { MaterialTheme.colorScheme.onSecondaryContainer }
            )
        )
    }

    if (user.permission.complaintCapabilities.receiveLevel.isNotEmpty() || user.permission.complaintCapabilities.sendLevel != ComplaintType.NONE) {
        items.add(
            DashboardItem(
                label = "Complaints",
                icon = Screen.Complaint.icon,
                route = listOf(Screen.Complaint.route),
                containerColor = { LocalHostelTokens.current.scoreCoralBg },
                iconTint = { LocalHostelTokens.current.scoreCoralInk }
            )
        )
    }

    if (user.permission.userCapabilities.canEdit && user !is Staff) {
        items.add(
            DashboardItem(
                label = "Student List",
                icon = Icons.Default.ManageAccounts,
                route = listOf(Screen.StudentList.route),
                containerColor = {
                    if (LocalHostelTokens.current.isDark) Color(0xFFB8B5FF).copy(alpha = 0.13f) else Color(0xFFE5DEFF)
                },
                iconTint = {
                    if (LocalHostelTokens.current.isDark) Color(0xFFC4C2FF) else Color(0xFF3E248C)
                }
            )
        )
    }
    return items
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
            onNav = {}
        )
    }
}
