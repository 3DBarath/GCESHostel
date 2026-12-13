package com.barath.gceshostel.ui.screen.review

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.FoodAnalyticsDTO
import com.barath.gceshostel.R
import com.barath.gceshostel.ui.components.ExpressiveCard
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.HostelCircleIconButton
import com.barath.gceshostel.ui.components.HostelIllustration
import com.barath.gceshostel.ui.components.HostelSegmentedTabBar
import com.barath.gceshostel.ui.components.HostelSegmentedTabItem
import com.barath.gceshostel.ui.components.MealIllustration
import com.barath.gceshostel.ui.components.StaggeredItem
import com.barath.gceshostel.ui.screen.LocalInnerPadding
import com.barath.gceshostel.ui.screen.menu.parseMenuText
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import kotlinx.coroutines.launch

private val BentoTileShape = RoundedCornerShape(24.dp)
private val CapsulePillShape = RoundedCornerShape(100.dp)
private val MetricSquircleShape = RoundedCornerShape(18.dp)
private val MetadataSlotShape = RoundedCornerShape(14.dp)

private val MONTH_DAY_FORMATTER: java.time.format.DateTimeFormatter by lazy(LazyThreadSafetyMode.NONE) {
    java.time.format.DateTimeFormatter.ofPattern("MMM dd", java.util.Locale.getDefault())
}
private val WEEKLY_DAYS = listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")
private val ANALYTICS_TABS by lazy(LazyThreadSafetyMode.NONE) {
    listOf("Today", "Week", "Insights").mapIndexed { index, title ->
        HostelSegmentedTabItem(
            label = title,
            testTag = "analytics_tab_$index"
        )
    }
}

private val VerdictMedallionPolygon = RoundedPolygon.star(
    numVerticesPerRadius = 12,
    innerRadius = 0.78f,
    rounding = CornerRounding(radius = 0.4f)
)

@Composable
fun getRatingColor(rating: Double): Color {
    val tokens = LocalHostelTokens.current
    return when {
        rating >= 4.0 -> tokens.brandPrimary
        rating < 3.0 -> tokens.errorSoftInk
        else -> tokens.subtitleInk
    }
}

@Composable
fun getRatingContainerColor(rating: Double): Color {
    val tokens = LocalHostelTokens.current
    return when {
        rating >= 4.0 -> tokens.brandContainerActive
        rating < 3.0 -> tokens.errorSoftBg
        else -> tokens.tonalWellFill
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewAnalyticsRoute(
    onReview: (String) -> Unit,
    viewModel: ReviewAnalyticsViewModel = hiltViewModel(),
    windowSizeClass: WindowSizeClass
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (uiState.showDatePicker != null) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = when (uiState.showDatePicker) {
                DatePickerType.START -> uiState.selectedStartDate.atStartOfDay(java.time.ZoneId.systemDefault())
                    .toInstant().toEpochMilli()

                DatePickerType.END -> uiState.selectedEndDate.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant()
                    .toEpochMilli()

                else -> System.currentTimeMillis()
            },
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis <= System.currentTimeMillis()
                }
            }
        )

        DatePickerDialog(
            onDismissRequest = { viewModel.hideDatePicker() },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val date = java.time.Instant.ofEpochMilli(millis)
                            .atZone(java.time.ZoneId.systemDefault())
                            .toLocalDate()

                        if (uiState.showDatePicker == DatePickerType.START) {
                            viewModel.onStartDateSelected(date)
                        } else {
                            viewModel.onEndDateSelected(date)
                        }
                    }
                    viewModel.hideDatePicker()
                }) {
                    Text("Apply date")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.hideDatePicker() }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    ReviewAnalyticsScreen(
        onReview = onReview,
        uiState = uiState,
        onRefresh = { viewModel.refresh() },
        onDateClick = { viewModel.showDatePicker(it) },
        onRange7Days = { viewModel.setRangeLast7Days() },
        onRange30Days = { viewModel.setRangeLast30Days() },
        onRangeThisMonth = { viewModel.setRangeThisMonth() },
        onRangePreviousWeek = { viewModel.setRangePreviousWeek() },
        onRangePreviousMonth = { viewModel.setRangePreviousMonth() },
        windowSizeClass = windowSizeClass
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReviewAnalyticsScreen(
    uiState: AnalyticsUiState,
    onRefresh: () -> Unit = {},
    onDateClick: (DatePickerType) -> Unit = {},
    onRange7Days: () -> Unit = {},
    onRange30Days: () -> Unit = {},
    onRangeThisMonth: () -> Unit = {},
    onRangePreviousWeek: () -> Unit = {},
    onRangePreviousMonth: () -> Unit = {},
    windowSizeClass: WindowSizeClass,
    onReview: (String) -> Unit = {},
    initialTab: Int = 0
) {
    val tokens = LocalHostelTokens.current
    var selectedTab by androidx.compose.runtime.saveable.rememberSaveable(initialTab) { mutableIntStateOf(initialTab) }
    val bottomClearance = LocalInnerPadding.current.calculateBottomPadding() + 24.dp
    val tabItems = ANALYTICS_TABS

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg)
    ) {
        HostelAmbientBackdrop(tokens = tokens)

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 920.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "Reviews",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.headingInk
                                )
                                if (selectedTab == 2) {
                                    val dateRangeText = remember(uiState.selectedStartDate, uiState.selectedEndDate) {
                                        "${uiState.selectedStartDate.format(MONTH_DAY_FORMATTER)} - ${
                                            uiState.selectedEndDate.format(MONTH_DAY_FORMATTER)
                                        }"
                                    }
                                    Text(
                                        dateRangeText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.brandPrimary,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }

                            if (selectedTab == 2) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = { onDateClick(DatePickerType.START) },
                                        shape = CapsulePillShape,
                                        color = tokens.tonalWellFill.copy(alpha = if (tokens.isDark) 0.72f else 0.85f),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .testTag("analytics_date_start_button")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                "Start: ${uiState.selectedStartDate.format(MONTH_DAY_FORMATTER)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = tokens.headingInk,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = { onDateClick(DatePickerType.END) },
                                        shape = CapsulePillShape,
                                        color = tokens.tonalWellFill.copy(alpha = if (tokens.isDark) 0.72f else 0.85f),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .testTag("analytics_date_end_button")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                "End: ${uiState.selectedEndDate.format(MONTH_DAY_FORMATTER)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = tokens.headingInk,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        HostelSegmentedTabBar(
                            tabs = tabItems,
                            selectedIndex = selectedTab,
                            onTabSelected = { selectedTab = it }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 920.dp)
                        .fillMaxSize()
                ) {
                    when (selectedTab) {
                        0 -> TodayReviews(bottomClearance, onReview)
                        1 -> WeeklyPlanView(
                            uiState = uiState,
                            onRefresh = onRefresh,
                            onSwitchToPerformance = { selectedTab = 2 },
                            bottomClearance = bottomClearance
                        )
                        2 -> PerformanceDashboard(
                            uiState = uiState,
                            onDateClick = onDateClick,
                            onRange7Days = onRange7Days,
                            onRange30Days = onRange30Days,
                            onRangeThisMonth = onRangeThisMonth,
                            onRangePreviousWeek = onRangePreviousWeek,
                            onRangePreviousMonth = onRangePreviousMonth,
                            bottomClearance = bottomClearance
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeeklyPlanView(
    uiState: AnalyticsUiState,
    onRefresh: () -> Unit = {},
    onSwitchToPerformance: () -> Unit = {},
    bottomClearance: Dp = 100.dp
) {
    val tokens = LocalHostelTokens.current
    if (uiState.isLoading && uiState.analytics.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = tokens.brandPrimary)
        }
        return
    }

    val days = WEEKLY_DAYS

    val currentDayIndex = remember {
        val today = java.time.LocalDate.now().dayOfWeek.value - 1
        today.coerceIn(0, 6)
    }

    val dayPagerState = rememberPagerState(
        initialPage = currentDayIndex,
        pageCount = { days.size }
    )
    val selectedDayIndex by remember { derivedStateOf { dayPagerState.targetPage } }
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            days.forEachIndexed { index, title ->
                WeeklyDayPill(
                    title = title,
                    isSelected = selectedDayIndex == index,
                    isToday = currentDayIndex == index,
                    tokens = tokens,
                    onClick = {
                        if (dayPagerState.targetPage != index) {
                            scope.launch {
                                val current = dayPagerState.currentPage
                                if (kotlin.math.abs(index - current) > 1) {
                                    dayPagerState.scrollToPage(if (index > current) index - 1 else index + 1)
                                }
                                dayPagerState.animateScrollToPage(
                                    page = index,
                                    animationSpec = spring(
                                        dampingRatio = 0.88f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        HorizontalPager(
            state = dayPagerState,
            beyondViewportPageCount = 1,
            key = { days[it] }
        ) { page ->
            val day = days[page]
            val dailyItems = uiState.groupedAnalytics[day] ?: emptyList()

            if (dailyItems.isEmpty()) {
                val emptyText = remember(day) {
                    "No reviews for ${day.lowercase().replaceFirstChar { it.titlecase() }} yet."
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = bottomClearance),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HostelIllustration(R.drawable.empty_reviews)
                        Text(
                            emptyText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.subtitleInk
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onRefresh,
                                shape = CapsulePillShape,
                                border = BorderStroke(1.dp, tokens.cardBorder),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Refresh", style = MaterialTheme.typography.labelLarge, color = tokens.headingInk)
                            }
                            Button(
                                onClick = onSwitchToPerformance,
                                shape = CapsulePillShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.brandPrimary,
                                    contentColor = tokens.onBrandPrimary
                                ),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("View insights", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 340.dp),
                    contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = bottomClearance),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = dailyItems,
                        key = { _, item -> item.mealType + item.foodName },
                        contentType = { _, _ -> "meal_scorecard" }
                    ) { index, item ->
                        BilingualMealScorecard(
                            item = item,
                            tokens = tokens,
                            showDivider = index < dailyItems.lastIndex
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyDayPill(
    title: String,
    isSelected: Boolean,
    isToday: Boolean,
    tokens: HostelPaletteTokens,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scaleState = animateFloatAsState(
        targetValue = if (isSelected) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = 0.8f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "DayPillScale"
    )
    val pillBg by animateColorAsState(
        targetValue = if (isSelected) tokens.brandPrimary else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "DayPillBg"
    )
    val letterColor by animateColorAsState(
        targetValue = if (isSelected) tokens.onBrandPrimary else tokens.headingInk,
        animationSpec = tween(durationMillis = 180),
        label = "DayPillLetter"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) {
            tokens.onBrandPrimary.copy(alpha = 0.85f)
        } else {
            tokens.subtitleInk
        },
        animationSpec = tween(durationMillis = 180),
        label = "DayPillLabel"
    )

    val dayTag = remember(title) { "analytics_day_${title.take(3).lowercase()}" }
    val shortTitle = remember(title) { title.lowercase().take(3).replaceFirstChar { it.titlecase() } }
    val initialChar = remember(title) { title.first().toString() }

    Surface(
        onClick = onClick,
        modifier = modifier
            .height(64.dp)
            .testTag(dayTag)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            },
        shape = RoundedCornerShape(18.dp),
        color = pillBg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = initialChar,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold
                ),
                color = letterColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = shortTitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = labelColor
            )
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(5.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(tokens.onBrandPrimary)
                    )
                } else if (isToday) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(tokens.brandPrimary)
                    )
                }
            }
        }
    }
}

/**
 * BilingualMealScorecard:
 * Open editorial row separated by hairline dividers — no card borders, no nested score boxes.
 */
@Composable
fun BilingualMealScorecard(
    item: FoodAnalyticsDTO,
    tokens: com.barath.gceshostel.ui.theme.HostelPaletteTokens,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    val isNeedsImprovement = item.totalReviews > 0 && item.averageRating < 3.0

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.mealType.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        ),
                        color = tokens.brandPrimary
                    )

                    if (isNeedsImprovement) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(tokens.errorSoftInk)
                        )
                        Text(
                            text = "Needs Improvement",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = tokens.errorSoftInk
                        )
                    }
                }

                Text(
                    text = parseMenuText(item.foodName),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 24.sp
                    ),
                    color = tokens.headingInk,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                if (item.verdict.isNotBlank()) {
                    Text(
                        text = item.verdict,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                        ),
                        color = tokens.subtitleInk
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (item.totalReviews > 0) String.format("%.1f", item.averageRating) else "—",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = getRatingColor(item.averageRating)
                )

                Text(
                    text = if (item.totalReviews > 0) "${item.totalReviews} votes" else "No ratings",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = tokens.subtitleInk
                )
            }
        }

        if (showDivider) {
            HorizontalDivider(color = tokens.dividerHairline)
        }
    }
}

@Composable
fun PerformanceDashboard(
    uiState: AnalyticsUiState,
    onDateClick: (DatePickerType) -> Unit,
    onRange7Days: () -> Unit,
    onRange30Days: () -> Unit,
    onRangeThisMonth: () -> Unit,
    onRangePreviousWeek: () -> Unit,
    onRangePreviousMonth: () -> Unit,
    bottomClearance: Dp = 100.dp
) {
    val tokens = LocalHostelTokens.current
    if (uiState.isLoading && uiState.performanceAnalytics == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = tokens.brandPrimary)
        }
        return
    }

    val analytics = uiState.performanceAnalytics


    var sortOption by remember { mutableStateOf(AnalyticsSortOption.WORST) }


    val today = remember { java.time.LocalDate.now() }
    val isLast7Days = uiState.selectedStartDate == today.minusDays(6) && uiState.selectedEndDate == today
    val isLast30Days = uiState.selectedStartDate == today.minusDays(29) && uiState.selectedEndDate == today
    val isThisMonth = uiState.selectedStartDate == today.withDayOfMonth(1) && uiState.selectedEndDate == today

    val lastSunday = remember(today) { today.minusDays(today.dayOfWeek.value.toLong()) }
    val lastMonday = remember(lastSunday) { lastSunday.minusDays(6) }
    val isPreviousWeek = uiState.selectedStartDate == lastMonday && uiState.selectedEndDate == lastSunday

    val endPrevMonth = remember(today) { today.withDayOfMonth(1).minusDays(1) }
    val startPrevMonth = remember(endPrevMonth) { endPrevMonth.withDayOfMonth(1) }
    val isPreviousMonth = uiState.selectedStartDate == startPrevMonth && uiState.selectedEndDate == endPrevMonth

    val allItems = remember(analytics, sortOption) {
        if (analytics != null) {
            (analytics.worstItems + analytics.bestItems).distinctBy { it.itemName }
                .let { list ->
                    when (sortOption) {
                        AnalyticsSortOption.WORST -> list.sortedBy { it.avgRating }
                        AnalyticsSortOption.BEST -> list.sortedByDescending { it.avgRating }
                    }
                }
        } else {
            emptyList()
        }
    }

    // RATIONALE — BENTO GRID ARCHITECTURE:
    // GridCells.Adaptive(minSize = 340.dp) cleanly scales the executive analytics cards
    // between portrait phones (single column) and tablets/desktops (two-column bento).
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 340.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = bottomClearance, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        item(span = { GridItemSpan(maxLineSpan) }, contentType = "filter_bar") {
            LazyRow(
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                    item {
                        TactileDateFilterPill(
                            label = "Last 7 Days",
                            isSelected = isLast7Days,
                            tokens = tokens,
                            onClick = onRange7Days
                        )
                    }
                    item {
                        TactileDateFilterPill(
                            label = "Previous Week",
                            isSelected = isPreviousWeek,
                            tokens = tokens,
                            onClick = onRangePreviousWeek
                        )
                    }
                    item {
                        TactileDateFilterPill(
                            label = "This Month",
                            isSelected = isThisMonth,
                            tokens = tokens,
                            onClick = onRangeThisMonth
                        )
                    }
                    item {
                        TactileDateFilterPill(
                            label = "Last 30 Days",
                            isSelected = isLast30Days,
                            tokens = tokens,
                            onClick = onRange30Days
                        )
                    }
                    item {
                        TactileDateFilterPill(
                            label = "Previous Month",
                            isSelected = isPreviousMonth,
                            tokens = tokens,
                            onClick = onRangePreviousMonth
                        )
                    }
            }
        }

        if (uiState.isLoading) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "loading_bar") {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = tokens.brandPrimary,
                    trackColor = tokens.tonalWellFill
                )
            }
        }

        if (analytics != null) {

            // 1. Sculpted Hero Health Card (24dp CardPure container, 38sp tabular health score, scalloped verdict)
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "hero_metric") {
                StaggeredItem(index = 0) {
                    HeroMetricCard(analytics.overallStats, analytics.confidenceScore)
                }
            }

            // 2. Trend Graph Section (Cubic bezier curve, halo dots, gradient area fill)
            if (analytics.dailyTrend.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "trend_graph") {
                    StaggeredItem(index = 1) {
                        TrendGraphSection(analytics.dailyTrend)
                    }
                }
            }

            // 3. Studio-Grade Attention Bento (ScoreCoralBg container, ScoreCoralInk text, Tamil menu typography)
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "alert_section") {
                StaggeredItem(index = 2) {
                    AlertSection(analytics.worstItems)
                }
            }

            // 4. Best & Worst Duality Bento (Side-by-side Bento cards with sculpted rating squircles)
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "quick_stats") {
                StaggeredItem(index = 3) {
                    QuickStatsRow(analytics.bestItems, analytics.worstItems)
                }
            }

            // 5. Detailed Breakdown Header & Sorting Pills
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "ranking_header") {
                StaggeredItem(index = 4) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Dish Ranking",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.headingInk
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AnalyticsSortOption.entries.forEach { option ->
                                TactileSortPill(
                                    label = option.label,
                                    isSelected = sortOption == option,
                                    tokens = tokens,
                                    onClick = { sortOption = option }
                                )
                            }
                        }
                    }
                }
            }

            // 6. Detailed Item Rows with Stable Keying (flat editorial list)
            itemsIndexed(
                items = allItems,
                key = { _, item -> item.itemName },
                contentType = { _, _ -> "item_perf_row" }
            ) { index, item ->
                StaggeredItem(index = 5) {
                    ItemPerformanceRow(
                        item = item,
                        showDivider = index < allItems.lastIndex
                    )
                }
            }

            // 7. Harmonious Participation Notice
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "participation_insight") {
                StaggeredItem(index = 6) {
                    ParticipationInsight(analytics.overallStats.participationRate)
                }
            }
        } else if (!uiState.isLoading) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "empty_state") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp)
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HostelIllustration(R.drawable.empty_analytics, 96.dp)
                        if (uiState.error != null) {
                            Text(uiState.error, color = tokens.scoreCoralInk, fontWeight = FontWeight.SemiBold)
                        } else {
                            Text(
                                "No review analytics available for this date window",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.subtitleInk
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TactileDateFilterPill(
    label: String,
    isSelected: Boolean,
    tokens: HostelPaletteTokens,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pillScale"
    )

    val bgColor = if (isSelected) tokens.brandPrimary else tokens.tonalWellFill.copy(alpha = 0.6f)
    val contentColor = if (isSelected) tokens.onBrandPrimary else tokens.subtitleInk
    val pillTag = remember(label) { "analytics_filter_${label.lowercase().replace(" ", "_")}" }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .testTag(pillTag)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            },
        shape = CapsulePillShape,
        color = bgColor,
        border = null,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = tokens.onBrandPrimary,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun TactileSortPill(
    label: String,
    isSelected: Boolean,
    tokens: HostelPaletteTokens,
    onClick: () -> Unit
) {
    val bgColor = if (isSelected) tokens.brandContainerActive else tokens.tonalWellFill.copy(alpha = 0.5f)
    val contentColor = if (isSelected) tokens.onBrandContainerActive else tokens.subtitleInk

    Surface(
        onClick = onClick,
        shape = CapsulePillShape,
        color = bgColor,
        border = null,
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .testTag("analytics_sort_${label.lowercase().replace(" ", "_")}")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}


enum class AnalyticsSortOption(val label: String) {
    WORST("Worst Rated"),
    BEST("Best Rated"),

}


@Composable
fun PaddingWrapper(content: @Composable () -> Unit) {
    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        content()
    }
}


@Composable
fun HighlightCard(item: FoodAnalyticsDTO, title: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.1f))
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
            Text(
                text = parseMenuText(item.foodName),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                String.format("%.1f ★", item.averageRating),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun AnalyticsCard(item: FoodAnalyticsDTO) {
    val tokens = LocalHostelTokens.current
    val ratingColor = getRatingColor(item.averageRating)
    val containerColor = getRatingContainerColor(item.averageRating)

    ExpressiveCard(
        onClick = null,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        containerColor = tokens.cardSurface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = ShapePill,
                    color = tokens.tonalWellFill,
                    modifier = Modifier.padding(bottom = 2.dp)
                ) {
                    Text(
                        text = item.mealType.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.brandPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Text(
                    text = parseMenuText(item.foodName),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.headingInk,
                    maxLines = 2
                )

                Text(
                    text = item.verdict,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    color = containerColor,
                    shape = ShapeInnerSlot
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (item.totalReviews > 0) String.format("%.1f", item.averageRating) else "—",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = ratingColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (item.totalReviews > 0) "${item.totalReviews} votes" else "No ratings",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.subtitleInk
                )
            }
        }
    }
}

@Composable
fun DateRangeHeader(
    startDate: java.time.LocalDate,
    endDate: java.time.LocalDate,
    onDateClick: (DatePickerType) -> Unit
) {
    val formatter = MONTH_DAY_FORMATTER
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {},
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.clickable { onDateClick(DatePickerType.START) }) {
                Text("FROM", style = MaterialTheme.typography.labelSmall)
                Text(
                    startDate.format(formatter),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(
                modifier = Modifier.clickable { onDateClick(DatePickerType.END) },
                horizontalAlignment = Alignment.End
            ) {
                Text("TO", style = MaterialTheme.typography.labelSmall)
                Text(
                    endDate.format(formatter),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun GlobalStatsCard(stats: com.barath.common.dto.RangeSummaryDTO) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Verdict: ${stats.verdict}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Rating: ${String.format("%.1f", stats.avgRating)} ★")
                Text("Votes: ${stats.totalVotes}")
                Text("Partic.: ${String.format("%.0f%%", stats.participationRate)}")
            }
        }
    }
}

@Composable
fun ItemPerformanceCard(item: com.barath.common.dto.ItemPerformanceDTO, isPositive: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (isPositive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer)
    ) {
        Row(
            Modifier
                .padding(12.dp)
                .fillMaxWidth(), verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    parseMenuText(item.itemName),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "${item.mealType} • ${item.totalVotes} votes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    String.format("%.1f", item.avgRating),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                Text(item.trend.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun ConfidenceCard(score: Double) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            Modifier
                .padding(16.dp)
                .fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Confidence Score")
            Text("${score.toInt()}/100", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun HeroMetricCard(stats: com.barath.common.dto.RangeSummaryDTO, confidence: Double) {
    val tokens = LocalHostelTokens.current
    if (stats.totalVotes.toLong() == 0L) {
        Text("No reviews for this period", color = tokens.subtitleInk, modifier = Modifier.padding(20.dp))
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Average meal rating",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = tokens.brandPrimary
            )

            // Organic verdict pill
            val (verdictBg, verdictInk) = when {
                stats.avgRating >= 4.0 -> tokens.brandContainerActive to tokens.brandPrimary
                stats.avgRating >= 3.0 -> tokens.tonalWellFill to tokens.headingInk
                else -> tokens.scoreCoralBg to tokens.scoreCoralInk
            }

            Surface(
                shape = CapsulePillShape,
                color = verdictBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(verdictInk)
                    )
                    Text(
                        text = stats.verdict.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = verdictInk
                    )
                }
            }
        }

        // Big 40sp tabular health score & vote metadata
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = String.format("%.1f", stats.avgRating),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 40.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = tokens.headingInk
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    repeat(5) { index ->
                        val starFilled = (index + 1) <= stats.avgRating
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = if (starFilled) tokens.committeeGoldBorder else tokens.subtitleInk.copy(alpha = 0.2f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = "${stats.totalVotes} verified reviews analyzed",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = tokens.subtitleInk
                )
            }
        }

        HorizontalDivider(color = tokens.dividerHairline)

        // Open 3-column inline metric strip (Confidence | Participation | Trend)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetricStat("Confidence", "${confidence.toInt()}%", tokens, modifier = Modifier.weight(1f))
            Box(modifier = Modifier.width(1.dp).height(24.dp).background(tokens.dividerHairline))
            MetricStat("Participation", "${stats.participationRate.toInt()}%", tokens, modifier = Modifier.weight(1f))
            Box(modifier = Modifier.width(1.dp).height(24.dp).background(tokens.dividerHairline))
            MetricStat("Trend", stats.trend.name, tokens, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun MetricStat(label: String, value: String, tokens: HostelPaletteTokens, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = tokens.headingInk
        )
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            color = tokens.subtitleInk
        )
    }
}

// Retain overload for backward compatibility
@Composable
fun MetricStat(label: String, value: String) {
    val tokens = LocalHostelTokens.current
    MetricStat(label, value, tokens)
}

@Composable
fun AlertSection(worstItems: List<com.barath.common.dto.ItemPerformanceDTO>) {
    val tokens = LocalHostelTokens.current
    val criticalItems = remember(worstItems) { worstItems.filter { it.avgRating < 3.0 } }

    if (criticalItems.isNotEmpty()) {
        val visibleItems = remember(criticalItems) { criticalItems.take(3) }
        Surface(
            shape = ShapeBentoTile,
            color = tokens.errorSoftBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = tokens.errorSoftInk,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "ATTENTION REQUIRED",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = tokens.errorSoftInk
                    )
                }

                visibleItems.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = parseMenuText(item.itemName),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    lineHeight = 24.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = tokens.headingInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.mealType} • ${item.totalVotes} votes",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.subtitleInk
                            )
                        }

                        Text(
                            text = String.format("%.1f ★", item.avgRating),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold,
                            color = tokens.errorSoftInk
                        )
                    }

                    if (index < visibleItems.lastIndex) {
                        HorizontalDivider(color = tokens.errorSoftInk.copy(alpha = 0.16f))
                    }
                }
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = tokens.successInk,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    "Quality Standards Met",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
                Text(
                    "All monitored dishes are rating at or above target satisfaction.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk
                )
            }
        }
    }
}

@Composable
fun QuickStatsRow(
    bestItems: List<com.barath.common.dto.ItemPerformanceDTO>,
    worstItems: List<com.barath.common.dto.ItemPerformanceDTO>
) {
    val tokens = LocalHostelTokens.current
    val best = remember(bestItems) { bestItems.maxByOrNull { it.avgRating } }
    val worst = remember(worstItems) { worstItems.minByOrNull { it.avgRating } }

    if (best == null && worst == null) return

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeBentoTile,
        color = tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.50f else 0.68f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(18.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (best != null) {
                QuickStatCard(
                    title = "BEST DISH",
                    item = best,
                    isBest = true,
                    tokens = tokens,
                    modifier = Modifier.weight(1f)
                )
            }
            if (best != null && worst != null) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(tokens.dividerHairline)
                )
            }
            if (worst != null) {
                QuickStatCard(
                    title = "LOWEST RATED",
                    item = worst,
                    isBest = false,
                    tokens = tokens,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun QuickStatCard(
    title: String,
    item: com.barath.common.dto.ItemPerformanceDTO,
    isBest: Boolean,
    tokens: HostelPaletteTokens,
    modifier: Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                color = if (isBest) tokens.brandPrimary else tokens.errorSoftInk
            )

            Text(
                text = String.format("%.1f", item.avgRating),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
                color = if (isBest) tokens.brandPrimary else tokens.errorSoftInk
            )
        }

        Text(
            text = parseMenuText(item.itemName),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = tokens.headingInk,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${item.mealType} • ${item.totalVotes} votes",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.subtitleInk
            )

            Icon(
                imageVector = if (isBest) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                contentDescription = null,
                tint = if (isBest) tokens.brandPrimary else tokens.errorSoftInk,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

// Retain QuickStatCard overload for backward compatibility
@Composable
fun QuickStatCard(title: String, item: com.barath.common.dto.ItemPerformanceDTO, color: Color, modifier: Modifier) {
    val tokens = LocalHostelTokens.current
    QuickStatCard(title = title, item = item, isBest = item.avgRating >= 3.5, tokens = tokens, modifier = modifier)
}

/**
 * RATIONALE — CUBIC SPLINE & GRADIENT AREA TREND GRAPH:
 * Draws an Apple Fitness-grade smooth cubic bezier spline over daily rating points,
 * with circular halo data nodes and a soft vertical gradient area fill descending to transparent.
 * Phase-deferred canvas operations prevent recomposition lag during gesture frames.
 */
@Composable
fun TrendGraphSection(dailyTrend: List<com.barath.common.dto.DailyRating>) {
    val tokens = LocalHostelTokens.current

    Surface(
        shape = ShapeHeroCard,
        color = tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.50f else 0.68f),
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rating trend",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    color = tokens.brandPrimary
                )

                Text(
                    text = "Last ${dailyTrend.size} Days",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.subtitleInk
                )
            }

            Spacer(Modifier.height(14.dp))

            if (dailyTrend.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "No trend data points captured for this period",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                }
            } else {
                val lineColor = tokens.brandPrimary
                val gradientStart = tokens.brandPrimary.copy(alpha = 0.25f)
                val gradientEnd = tokens.brandPrimary.copy(alpha = 0.00f)
                val neutralDotColor = tokens.subtitleInk
                val lowDotColor = tokens.scoreCoralInk
                val surfaceDotColor = tokens.cardSurface

                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val verticalPaddingPx = 12.dp.toPx()
                            val topOffsetPx = 6.dp.toPx()
                            val height = size.height - verticalPaddingPx
                            val stepX = if (dailyTrend.size > 1) size.width / (dailyTrend.size - 1) else size.width
                            val coordinates = ArrayList<Offset>(dailyTrend.size)
                            val dotColors = ArrayList<Color>(dailyTrend.size)

                            for (index in dailyTrend.indices) {
                                val rating = dailyTrend[index].avgRating.toFloat()
                                val x = index * stepX
                                val normalized = (rating - 1.0f) / 4.0f
                                val y = height - (normalized * height) + topOffsetPx
                                coordinates.add(Offset(x, y))
                                dotColors.add(
                                    if (rating >= 4.0f) lineColor
                                    else if (rating < 3.0f) lowDotColor
                                    else neutralDotColor
                                )
                            }

                            val linePath = Path()
                            val areaPath = Path()
                            if (coordinates.isNotEmpty()) {
                                val first = coordinates.first()
                                linePath.moveTo(first.x, first.y)
                                areaPath.moveTo(first.x, size.height)
                                areaPath.lineTo(first.x, first.y)

                                for (i in 0 until coordinates.size - 1) {
                                    val p0 = coordinates[i]
                                    val p1 = coordinates[i + 1]
                                    val controlX = (p0.x + p1.x) / 2f
                                    linePath.cubicTo(controlX, p0.y, controlX, p1.y, p1.x, p1.y)
                                    areaPath.cubicTo(controlX, p0.y, controlX, p1.y, p1.x, p1.y)
                                }

                                val last = coordinates.last()
                                areaPath.lineTo(last.x, size.height)
                                areaPath.close()
                            }

                            val areaBrush = Brush.verticalGradient(
                                colors = listOf(gradientStart, gradientEnd),
                                startY = 0f,
                                endY = size.height
                            )
                            val lineStroke = Stroke(
                                width = 3.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                            val haloRadius = 7.dp.toPx()
                            val midRadius = 4.dp.toPx()
                            val coreRadius = 2.5.dp.toPx()

                            onDrawBehind {
                                if (coordinates.isNotEmpty()) {
                                    drawPath(path = areaPath, brush = areaBrush)
                                    drawPath(path = linePath, color = lineColor, style = lineStroke)
                                    for (idx in coordinates.indices) {
                                        val offset = coordinates[idx]
                                        val dotColor = dotColors[idx]
                                        drawCircle(
                                            color = dotColor.copy(alpha = 0.25f),
                                            radius = haloRadius,
                                            center = offset
                                        )
                                        drawCircle(
                                            color = surfaceDotColor,
                                            radius = midRadius,
                                            center = offset
                                        )
                                        drawCircle(
                                            color = dotColor,
                                            radius = coreRadius,
                                            center = offset
                                        )
                                    }
                                }
                            }
                        }
                )
            }
        }
    }
}

@Composable
fun ItemPerformanceRow(
    item: com.barath.common.dto.ItemPerformanceDTO,
    showDivider: Boolean = true
) {
    val tokens = LocalHostelTokens.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = parseMenuText(item.itemName),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.headingInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.mealType.uppercase()} • ${item.totalVotes} reviews",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = String.format("%.1f", item.avgRating),
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.ExtraBold,
                    color = getRatingColor(item.avgRating)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = when (item.trend) {
                            com.barath.common.dto.TrendDirection.UP -> Icons.AutoMirrored.Filled.TrendingUp
                            com.barath.common.dto.TrendDirection.DOWN -> Icons.AutoMirrored.Filled.TrendingDown
                            else -> Icons.Default.Remove
                        },
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = if (item.trend == com.barath.common.dto.TrendDirection.UP) tokens.brandPrimary else tokens.subtitleInk
                    )
                    Text(
                        text = item.trend.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.subtitleInk
                    )
                }
            }
        }

        if (showDivider) {
            HorizontalDivider(color = tokens.dividerHairline)
        }
    }
}

@Composable
fun ParticipationInsight(rate: Double) {
    val tokens = LocalHostelTokens.current
    val isGood = rate >= 50.0
    val accentInk = if (isGood) tokens.successInk else tokens.errorSoftInk

    Surface(
        shape = ShapeBentoTile,
        color = tokens.tonalWellFill.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Default.People,
                contentDescription = null,
                tint = accentInk,
                modifier = Modifier.size(22.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isGood) "HEALTHY AUDIENCE PARTICIPATION" else "LOW PARTICIPATION NOTICE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    color = accentInk
                )
                Text(
                    text = if (isGood)
                        "${rate.toInt()}% of eligible students submitted meal reviews during this period."
                    else
                        "Only ${rate.toInt()}% of students submitted feedback. Encourage attendance check-ins.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = tokens.headingInk
                )
            }
        }
    }
}

private fun sampleAnalyticsUiState(): AnalyticsUiState {
    val today = java.time.LocalDate.now()
    val todayName = today.dayOfWeek.name
    val sampleWeekly = listOf(
        FoodAnalyticsDTO(
            day = todayName,
            mealType = "BREAKFAST",
            foodName = "Idly, Vada & Coconut Chutney",
            averageRating = 4.4,
            totalReviews = 62,
            verdict = "Crisp vada and fresh sambar appreciated by most."
        ),
        FoodAnalyticsDTO(
            day = todayName,
            mealType = "LUNCH",
            foodName = "Steamed Rice, Sambar, Rasam & Curd",
            averageRating = 3.8,
            totalReviews = 74,
            verdict = "Consistent taste; portion sizing was well balanced."
        ),
        FoodAnalyticsDTO(
            day = todayName,
            mealType = "DINNER",
            foodName = "Chapati & Veg Kurma",
            averageRating = 2.6,
            totalReviews = 51,
            verdict = "Kurma consistency rated too watery."
        )
    )
    val bestItems = listOf(
        com.barath.common.dto.ItemPerformanceDTO(
            itemName = "Idly, Vada & Coconut Chutney",
            mealType = "BREAKFAST",
            avgRating = 4.4,
            totalVotes = 62,
            weightedScore = 4.3,
            verdict = "Strong favorite",
            trend = com.barath.common.dto.TrendDirection.UP,
            dailyBreakdown = emptyList()
        ),
        com.barath.common.dto.ItemPerformanceDTO(
            itemName = "Masala Dosa & Sambar",
            mealType = "BREAKFAST",
            avgRating = 4.2,
            totalVotes = 58,
            weightedScore = 4.1,
            verdict = "Popular choice",
            trend = com.barath.common.dto.TrendDirection.STABLE,
            dailyBreakdown = emptyList()
        )
    )
    val worstItems = listOf(
        com.barath.common.dto.ItemPerformanceDTO(
            itemName = "Chapati & Veg Kurma",
            mealType = "DINNER",
            avgRating = 2.6,
            totalVotes = 51,
            weightedScore = 2.7,
            verdict = "Needs Improvement",
            trend = com.barath.common.dto.TrendDirection.DOWN,
            dailyBreakdown = emptyList()
        )
    )
    val dailyTrend = listOf(
        com.barath.common.dto.DailyRating("Mon", 3.9, 120),
        com.barath.common.dto.DailyRating("Tue", 4.1, 134),
        com.barath.common.dto.DailyRating("Wed", 3.6, 118),
        com.barath.common.dto.DailyRating("Thu", 4.2, 140),
        com.barath.common.dto.DailyRating("Fri", 4.3, 149)
    )
    return AnalyticsUiState(
        analytics = sampleWeekly,
        groupedAnalytics = mapOf(todayName to sampleWeekly),
        performanceAnalytics = com.barath.common.dto.AdminAnalyticsDTO(
            dateRange = "Last 7 Days",
            overallStats = com.barath.common.dto.RangeSummaryDTO(
                avgRating = 4.1,
                totalVotes = 412,
                weightedScore = 4.05,
                trend = com.barath.common.dto.TrendDirection.UP,
                verdict = "Good",
                participationRate = 72.0
            ),
            bestItems = bestItems,
            worstItems = worstItems,
            mealBreakdown = emptyList(),
            participationTrend = emptyList(),
            dailyTrend = dailyTrend,
            confidenceScore = 86.0
        ),
        selectedStartDate = today.minusDays(6),
        selectedEndDate = today
    )
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Preview(name = "Review Analytics Weekly Light", showBackground = true, widthDp = 390, heightDp = 844)
@Preview(name = "Review Analytics Weekly Dark", showBackground = true, widthDp = 390, heightDp = 844, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ReviewAnalyticsScreenPreview() {
    GCESHostelTheme(isFemale = false) {
        ReviewAnalyticsScreen(
            uiState = sampleAnalyticsUiState(),
            windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(390.dp, 844.dp)),
            initialTab = 1
        )
    }
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Preview(name = "Review Analytics Performance Light", showBackground = true, widthDp = 390, heightDp = 844)
@Preview(name = "Review Analytics Performance Dark", showBackground = true, widthDp = 390, heightDp = 844, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ReviewAnalyticsPerformancePreview() {
    GCESHostelTheme(isFemale = false) {
        ReviewAnalyticsScreen(
            uiState = sampleAnalyticsUiState(),
            windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(390.dp, 844.dp)),
            initialTab = 2
        )
    }
}

@Composable
private fun TodayReviews(
    clearance: androidx.compose.ui.unit.Dp,
    onReview: (String) -> Unit,
    model: com.barath.gceshostel.ui.viewmodel.HomeViewModel = hiltViewModel()
) {
    val colors = LocalHostelTokens.current
    val user by model.user.collectAsStateWithLifecycle()
    val dishes by model.todayDishes.collectAsStateWithLifecycle()
    val eligibility by model.mealEligibility.collectAsStateWithLifecycle()
    val now = com.barath.gceshostel.ui.screen.rememberCampusMinute()
    val reviewed by androidx.compose.runtime.produceState<Set<String>?>(null, user?.id, now) {
        value = model.reviewedToday()
    }
    val current = user
    val away = current is com.barath.common.data.Student && !current.attendance
    val meals = listOf("Breakfast" to 450, "Lunch" to 750, "Dinner" to 1170)
    val eligible = meals.filter { eligibility[it.first.uppercase()] == true }
    androidx.compose.foundation.lazy.LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 18.dp, end = 18.dp, top = 10.dp, bottom = clearance
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (current?.permission?.reviewCap?.canPost == true && !away && eligible.isNotEmpty() && reviewed != null) {
            item {
                val completed = eligible.count { it.first.uppercase() in reviewed.orEmpty() }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("$completed of ${eligible.size} meals reviewed", color = colors.subtitleInk)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(eligible.size) { index ->
                            Box(Modifier.weight(1f).height(5.dp).clip(CapsulePillShape)
                                .background(if (index < completed) colors.brandPrimary else colors.cardBorder))
                        }
                    }
                }
            }
        }
        items(meals.size) { index ->
            val (name, opens) = meals[index]
            val key = name.uppercase()
            val reason = when {
                current == null || reviewed == null -> "Checking eligibility…"
                key in reviewed.orEmpty() -> "Reviewed ✓"
                !current.permission.reviewCap.canPost -> "Reviews unavailable for this account"
                away -> "Away from hostel"
                eligibility[key] == false -> "Not enrolled"
                eligibility[key] == null -> "Checking eligibility…"
                now < opens -> "Opens at " + listOf("7:30 AM", "12:30 PM", "7:30 PM")[index]
                else -> null
            }
            Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp), color = colors.cardSurface) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(name, style = MaterialTheme.typography.titleLarge, color = colors.headingInk)
                            dishes[key]?.let { Text(it, color = colors.subtitleInk, style = MaterialTheme.typography.bodyLarge) }
                        }
                        MealIllustration(key, 76.dp)
                    }
                    if (reason != null) {
                        Text(reason, color = if (key in reviewed.orEmpty()) colors.successInk else colors.subtitleInk)
                    } else {
                        androidx.compose.material3.Button(onClick = { onReview(key) }) {
                            Text("Rate " + name.lowercase())
                        }
                    }
                }
            }
        }
    }
}
