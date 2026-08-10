package com.barath.gceshostel.ui.screen.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.FoodAnalyticsDTO
import com.barath.gceshostel.ui.components.ExpressiveCard
import com.barath.gceshostel.ui.components.ExpressiveScaffold
import com.barath.gceshostel.ui.components.StaggeredItem
import com.barath.gceshostel.ui.screen.LocalInnerPadding
import com.barath.gceshostel.ui.screen.menu.parseMenuText
import kotlinx.coroutines.launch


@Composable
fun getRatingColor(rating: Double): Color {
    return when {
        rating >= 4.0 -> MaterialTheme.colorScheme.primary
        rating < 3.0 -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
fun getRatingContainerColor(rating: Double): Color {
    return when {
        rating >= 4.0 -> MaterialTheme.colorScheme.primaryContainer
        rating < 3.0 -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewAnalyticsRoute(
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
                    Text("OK")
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
    windowSizeClass: WindowSizeClass
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Weekly View", "Performance")

    ExpressiveScaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.background)
                    .padding(top = LocalInnerPadding.current.calculateTopPadding())
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "Mess Review",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (selectedTab == 1) {
                            val formatter = java.time.format.DateTimeFormatter.ofPattern("MMM dd")
                            val dateRangeText = "${uiState.selectedStartDate.format(formatter)} - ${
                                uiState.selectedEndDate.format(formatter)
                            }"
                            Text(
                                dateRangeText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }

                    if (selectedTab == 1) {
                        IconButton(
                            onClick = { onDateClick(DatePickerType.START) },
                            colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.DateRange, contentDescription = "Select Date Range")
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))


                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.primary,
                    indicator = { tabPositions ->
                        if (selectedTab < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                height = 3.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    divider = {}
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = {
                                Text(
                                    title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            selectedContentColor = MaterialTheme.colorScheme.primary,
                            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .padding(bottom = LocalInnerPadding.current.calculateBottomPadding())
        ) {
            when (selectedTab) {
                0 -> WeeklyPlanView(uiState)
                1 -> PerformanceDashboard(
                    uiState = uiState,
                    onDateClick = onDateClick,
                    onRange7Days = onRange7Days,
                    onRange30Days = onRange30Days,
                    onRangeThisMonth = onRangeThisMonth,
                    onRangePreviousWeek = onRangePreviousWeek,
                    onRangePreviousMonth = onRangePreviousMonth
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeeklyPlanView(uiState: AnalyticsUiState) {
    if (uiState.isLoading && uiState.analytics.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val days = remember { listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY") }
    
    val currentDayIndex = remember { 
        val today = java.time.LocalDate.now().dayOfWeek.value - 1 // 1=Monday -> 0=Index
        today.coerceIn(0, 6)
    }
    
    val dayPagerState = rememberPagerState(
        initialPage = currentDayIndex,
        pageCount = { days.size }
    )
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            days.forEachIndexed { index, title ->
                val isSelected = dayPagerState.currentPage == index
                val isToday = currentDayIndex == index

                val backgroundColor = when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f)
                }

                val contentColor = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    isToday -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }

                val borderColor = when {
                    isToday && !isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    else -> Color.Transparent
                }

                Card(
                    onClick = { scope.launch { dayPagerState.animateScrollToPage(index) } },
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = backgroundColor,
                        contentColor = contentColor
                    ),
                    border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = title.first().toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = contentColor
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = title.lowercase().take(3).replaceFirstChar { it.titlecase() },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor.copy(alpha = 0.7f)
                        )
                        if (isToday) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .background(
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                        shape = CircleShape
                                    )
                                )
                        }
                    }
                }
            }
        }

        HorizontalPager(state = dayPagerState) { page ->
            val day = days[page]

            val dailyItems = uiState.groupedAnalytics[day] ?: emptyList()

            if (dailyItems.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No reviews for $day yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 340.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(dailyItems) { item ->
                        AnalyticsCard(item)
                    }
                }
            }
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
    onRangePreviousMonth: () -> Unit
) {
    if (uiState.isLoading && uiState.performanceAnalytics == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val analytics = uiState.performanceAnalytics


    var sortOption by remember { mutableStateOf(AnalyticsSortOption.WORST) }


    val today = java.time.LocalDate.now()
    val isLast7Days = uiState.selectedStartDate == today.minusDays(6) && uiState.selectedEndDate == today
    val isLast30Days = uiState.selectedStartDate == today.minusDays(29) && uiState.selectedEndDate == today
    val isThisMonth = uiState.selectedStartDate == today.withDayOfMonth(1) && uiState.selectedEndDate == today

    val lastSunday = today.minusDays(today.dayOfWeek.value.toLong())
    val lastMonday = lastSunday.minusDays(6)
    val isPreviousWeek = uiState.selectedStartDate == lastMonday && uiState.selectedEndDate == lastSunday

    val endPrevMonth = today.withDayOfMonth(1).minusDays(1)
    val startPrevMonth = endPrevMonth.withDayOfMonth(1)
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



    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 340.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 100.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        item(span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(
                contentPadding = PaddingValues(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    FilterChip(
                        selected = isLast7Days,
                        onClick = onRange7Days,
                        label = { Text("Last 7 Days") },
                        leadingIcon = if (isLast7Days) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
                item {
                    FilterChip(
                        selected = isPreviousWeek,
                        onClick = onRangePreviousWeek,
                        label = { Text("Previous Week") },
                        leadingIcon = if (isPreviousWeek) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
                item {
                    FilterChip(
                        selected = isThisMonth,
                        onClick = onRangeThisMonth,
                        label = { Text("This Month") },
                        leadingIcon = if (isThisMonth) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
                item {
                    FilterChip(
                        selected = isLast30Days,
                        onClick = onRange30Days,
                        label = { Text("Last 30 Days") },
                        leadingIcon = if (isLast30Days) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
                item {
                    FilterChip(
                        selected = isPreviousMonth,
                        onClick = onRangePreviousMonth,
                        label = { Text("Previous Month") },
                        leadingIcon = if (isPreviousMonth) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
            }
        }


        if (uiState.isLoading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (analytics != null) {

            item(span = { GridItemSpan(maxLineSpan) }) {
                StaggeredItem(index = 0) {
                    HeroMetricCard(analytics.overallStats, analytics.confidenceScore)
                }
            }


            item(span = { GridItemSpan(maxLineSpan) }) {
                StaggeredItem(index = 1) {
                    AlertSection(analytics.worstItems)
                }
            }


            item(span = { GridItemSpan(maxLineSpan) }) {
                StaggeredItem(index = 2) {
                    QuickStatsRow(analytics.bestItems, analytics.worstItems)
                }
            }









            item(span = { GridItemSpan(maxLineSpan) }) {
                StaggeredItem(index = 3) {
                    Column {
                        Text(
                            "Detailed Breakdown",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnalyticsSortOption.entries.forEach { option ->
                        FilterChip(
                            selected = sortOption == option,
                            onClick = { sortOption = option },
                            label = { Text(option.label) },
                            leadingIcon = if (sortOption == option) {
                                {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null
                        )
                    }
                }
            }

            items(allItems) { item ->
                StaggeredItem(index = 4) {
                    ExpressiveCard(onClick = {}) {
                        ItemPerformanceRow(item)
                    }
                }
            }


            item(span = { GridItemSpan(maxLineSpan) }) {
                StaggeredItem(index = 5) {
                    ParticipationInsight(analytics.overallStats.participationRate)
                }
            }
        } else if (!uiState.isLoading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(200.dp), contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (uiState.error != null) {
                            Text(uiState.error, color = MaterialTheme.colorScheme.error)
                        } else {
                            Text("No data available for this range", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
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
            Text(parseMenuText(item.foodName), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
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
    val ratingColor = getRatingColor(item.averageRating)
    val containerColor = getRatingContainerColor(item.averageRating)

    ExpressiveCard(
        onClick = {},
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp)
                ) {
                    Text(
                        text = item.mealType.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = parseMenuText(item.foodName),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2
                )

                Text(
                    text = item.verdict,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = String.format("%.1f", item.averageRating),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = ratingColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${item.totalReviews} votes",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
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
    val formatter = java.time.format.DateTimeFormatter.ofPattern("MMM dd", java.util.Locale.getDefault())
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
    ExpressiveCard(
        onClick = {},
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "OVERALL HEALTH",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    String.format("%.1f", stats.avgRating),
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(
                        stats.verdict.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        "${stats.totalVotes} votes analyzed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricStat("Confidence", "${confidence.toInt()}%")
                MetricStat("Participation", "${stats.participationRate.toInt()}%")
                MetricStat("Trend", stats.trend.name)
            }
        }
    }
}

@Composable
fun MetricStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun AlertSection(worstItems: List<com.barath.common.dto.ItemPerformanceDTO>) {
    val criticalItems = worstItems.filter { it.avgRating < 3.0 }

    if (criticalItems.isNotEmpty()) {
        ExpressiveCard(
            onClick = {},
            containerColor = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "ATTENTION REQUIRED",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(12.dp))
                criticalItems.take(3).forEach { item ->

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Text(
                            text = parseMenuText(item.itemName),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = "Rating: ${String.format("%.1f", item.avgRating)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,

                            modifier = Modifier.padding(start = 12.dp, top = 2.dp)
                        )
                    }
                }
            }

        }
    } else {
        ExpressiveCard(
            onClick = {},
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    "All items performing well",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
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
    val best = bestItems.maxByOrNull { it.avgRating }
    val worst = worstItems.minByOrNull { it.avgRating }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (best != null) {
            QuickStatCard(
                title = "BEST",
                item = best,
                color = getRatingColor(best.avgRating),
                modifier = Modifier.weight(1f)
            )
        }
        if (worst != null) {
            QuickStatCard(
                title = "WORST",
                item = worst,
                color = getRatingColor(worst.avgRating),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun QuickStatCard(title: String, item: com.barath.common.dto.ItemPerformanceDTO, color: Color, modifier: Modifier) {
    ExpressiveCard(
        onClick = {},
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column {
            Text(title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color)
            Spacer(Modifier.height(4.dp))
            Text(
                parseMenuText(item.itemName),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                String.format("%.1f ★", item.avgRating),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun TrendGraphSection(dailyTrend: List<com.barath.common.dto.DailyRating>) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("TREND (Last 7 Days)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            if (dailyTrend.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No trend data available", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                val primaryColor = MaterialTheme.colorScheme.primary
                val errorColor = MaterialTheme.colorScheme.error
                val neutralColor = MaterialTheme.colorScheme.onSurfaceVariant
                val pathColor = MaterialTheme.colorScheme.outlineVariant

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val points = dailyTrend.map { it.avgRating.toFloat() }
                    val max = 5f
                    val min = 1f
                    val width = size.width
                    val height = size.height
                    val stepX = width / (points.size - 1).coerceAtLeast(1)

                    val path = Path()
                    points.forEachIndexed { index, rating ->
                        val x = index * stepX
                        val y = height - ((rating - min) / (max - min) * height)
                        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)

                        drawCircle(
                            color = if (rating >= 4.0) primaryColor else if (rating < 3.0) errorColor else neutralColor,
                            radius = 4.dp.toPx(),
                            center = androidx.compose.ui.geometry.Offset(x, y)
                        )
                    }

                    drawPath(
                        path = path,
                        color = pathColor,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
fun ItemPerformanceRow(item: com.barath.common.dto.ItemPerformanceDTO) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(parseMenuText(item.itemName), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
                color = getRatingColor(item.avgRating)
            )
            Icon(
                imageVector = when (item.trend) {
                    com.barath.common.dto.TrendDirection.UP -> Icons.AutoMirrored.Filled.TrendingUp
                    com.barath.common.dto.TrendDirection.DOWN -> Icons.AutoMirrored.Filled.TrendingDown
                    else -> Icons.Default.Remove
                },
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ParticipationInsight(rate: Double) {
    val (color, container) = when {
        rate >= 70 -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
        rate >= 40 -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.error to MaterialTheme.colorScheme.errorContainer
    }

    ExpressiveCard(
        onClick = {},
        containerColor = container,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.People, contentDescription = null, tint = color)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    "Particpation Alert",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
                Text(
                    "Only ${rate.toInt()}% of students voted",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
