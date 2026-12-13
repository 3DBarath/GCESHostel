package com.barath.gceshostel.ui.screen.menu

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.WeeklyMenuDto
import com.barath.gceshostel.R
import com.barath.gceshostel.ui.components.HostelIllustration
import com.barath.gceshostel.ui.components.HostelSegmentedTabBar
import com.barath.gceshostel.ui.components.HostelSegmentedTabItem
import com.barath.gceshostel.ui.components.HostelSubScreenScaffold
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.MealIllustration
import com.barath.gceshostel.ui.components.StaggeredItem
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import kotlinx.coroutines.launch

private const val CIRCULAR_MENU_PAGE_COUNT = 7_000

@Composable
fun MenuRoute(onShowToast: (String) -> Unit) {
    val viewModel: MenuViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    MenuScreen(
        uiState = uiState,
        onRetry = viewModel::fetchWeeklyMenu,
        onUpdateWeekly = { dtos -> viewModel.updateWeeklyMenu(dtos) { onShowToast(it) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuScreen(
    uiState: MenuUiState,
    onRetry: () -> Unit = {},
    onUpdateWeekly: (List<WeeklyMenuDto>) -> Unit
) {
    val tokens = LocalHostelTokens.current
    var isEditing by remember { mutableStateOf(false) }
    val menuState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    var selectedModeIndex by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) } // 0 = Day View, 1 = Week

    val editState = remember(uiState.weeklyMenu, isEditing) {
        val mapped = uiState.weeklyMenu.associate { dto ->
            dto.mealType to mutableStateMapOf(
                "mon" to dto.mon, "tue" to dto.tue, "wed" to dto.wed,
                "thu" to dto.thu, "fri" to dto.fri, "sat" to dto.sat, "sun" to dto.sun
            )
        }
        mutableStateMapOf<String, MutableMap<String, String>>().apply {
            putAll(mapped)
            if (!containsKey("BREAKFAST")) put("BREAKFAST", mutableStateMapOf())
            if (!containsKey("LUNCH")) put("LUNCH", mutableStateMapOf())
            if (!containsKey("SNACKS")) put("SNACKS", mutableStateMapOf())
            if (!containsKey("DINNER")) put("DINNER", mutableStateMapOf())
        }
    }

    HostelSubScreenScaffold(
        title = "Menu",
        onNavBack = LocalOnBack.current,
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        ),
        headerExtension = if (!isEditing) {
            {
                HostelSegmentedTabBar(
                    tabs = listOf(
                        HostelSegmentedTabItem(label = "Day View", testTag = "menu_tab_day"),
                        HostelSegmentedTabItem(label = "Week", testTag = "menu_tab_week")
                    ),
                    selectedIndex = selectedModeIndex,
                    onTabSelected = { selectedModeIndex = it },
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    height = 44.dp
                )
            }
        } else null,
        floatingActionButton = {
            if (uiState.canEdit && !isEditing && !uiState.loadingWeek && uiState.weekFailure == null) {
                FloatingActionButton(
                    onClick = { isEditing = true },
                    containerColor = tokens.brandPrimary,
                    contentColor = tokens.onBrandPrimary,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("menu_edit_fab")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Menu"
                    )
                }
            }
        },
        bottomBar = {
            if (isEditing) {
                Surface(
                    color = tokens.cardSurface,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    shadowElevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { isEditing = false },
                            shape = ShapeInnerSlot,
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("menu_cancel_button")
                        ) {
                            Text(
                                "Cancel",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.headingInk
                            )
                        }
                        LoadingButton(
                            onClick = {
                                val newDtos = editState.map { (type, days) ->
                                    WeeklyMenuDto(
                                        mealType = type,
                                        mon = days["mon"] ?: "", tue = days["tue"] ?: "",
                                        wed = days["wed"] ?: "", thu = days["thu"] ?: "",
                                        fri = days["fri"] ?: "", sat = days["sat"] ?: "",
                                        sun = days["sun"] ?: ""
                                    )
                                }
                                onUpdateWeekly(newDtos)
                                isEditing = false
                            },
                            loading = uiState.isLoading,
                            shape = ShapeInnerSlot,
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("menu_save_button")
                        ) {
                            Text("Save Changes", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
            ) {
                if (uiState.isLoading || uiState.loadingWeek) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = tokens.brandPrimary,
                        trackColor = tokens.tonalWellFill
                    )
                }

                when {
                    isEditing -> MenuEditContent(editState = editState)
                    uiState.weeklyMenu.isEmpty() -> {
                        if (!uiState.loadingWeek) {
                            val failed = uiState.weekFailure != null
                            val offline = uiState.weekFailure == WeekFailure.CONNECTION
                            Column(
                                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                HostelIllustration(if (offline) R.drawable.error_offline else R.drawable.empty_menu, 136.dp)
                                Text(
                                    when {
                                        offline -> "Check your internet connection"
                                        failed -> "Couldn’t load this week’s menu"
                                        else -> "This week’s menu hasn’t been published yet"
                                    },
                                    color = tokens.headingInk, style = MaterialTheme.typography.titleMedium
                                )
                                TextButton(onClick = onRetry) { Text(if (failed) "Retry" else "Refresh") }
                            }
                        }
                    }
                    selectedModeIndex == 0 -> menuState.SaveableStateProvider("day") {
                        MenuTimelineDayPager(weeklyMenu = uiState.weeklyMenu)
                    }
                    else -> menuState.SaveableStateProvider("week") {
                        MenuWeekOverview(weeklyMenu = uiState.weeklyMenu)
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuTimelineDayPager(weeklyMenu: List<WeeklyMenuDto>) {
    val tokens = LocalHostelTokens.current
    val todayIndex = remember { getTodayDayIndex().coerceIn(0, 6) }
    val initialPage = remember(todayIndex) {
        val midAligned = (CIRCULAR_MENU_PAGE_COUNT / 2) - ((CIRCULAR_MENU_PAGE_COUNT / 2) % 7)
        midAligned + todayIndex
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { CIRCULAR_MENU_PAGE_COUNT }
    )
    val scope = rememberCoroutineScope()
    val menuByType = remember(weeklyMenu) { weeklyMenu.associateBy { it.mealType } }

    val currentDayIndex = Math.floorMod(pagerState.currentPage, 7)

    Column(modifier = Modifier.fillMaxSize()) {
        // Single-row Capsule Day Selector synced circularly with HorizontalPager
        DaySelector(
            selectedDayIndex = currentDayIndex,
            onDaySelected = { index ->
                var delta = index - currentDayIndex
                if (delta > 3) delta -= 7
                if (delta < -3) delta += 7
                if (delta != 0) {
                    scope.launch {
                        pagerState.animateScrollToPage(pagerState.currentPage + delta)
                    }
                }
            }
        )

        val dayName = FULL_DAYS_OF_WEEK[currentDayIndex]
        val isTodayPage = currentDayIndex == todayIndex
        val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(48.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (isTodayPage) "$dayName · Today" else dayName,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = tokens.headingInk
            )
            if (!isTodayPage) {
                androidx.compose.material3.TextButton(onClick = {
                    scope.launch {
                        val delta = Math.floorMod(todayIndex - currentDayIndex + 3, 7) - 3
                        pagerState.animateScrollToPage(pagerState.currentPage + delta)
                    }
                }) { Text("Back to today") }
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            pageSpacing = 8.dp,
            beyondViewportPageCount = 1
        ) { page ->
            val dayIndex = Math.floorMod(page, 7)
            val dayKey = DAY_KEYS[dayIndex]
            val snacksRaw = getMenuValueForDay(menuByType["SNACKS"], dayKey)
            val hasSnacks = snacksRaw.isNotBlank() && snacksRaw != "Not Set" && snacksRaw != "Not set yet"
            val upcomingKey = remember(dayIndex, hasSnacks) {
                if (dayIndex == todayIndex) getCurrentUpcomingMealKey(hasSnacks) else null
            }

            // Always preserve natural chronological meal order (Breakfast -> Lunch -> Snacks -> Dinner)
            val meals = remember(hasSnacks) {
                buildList {
                    add("BREAKFAST" to "Breakfast")
                    add("LUNCH" to "Lunch")
                    if (hasSnacks) add("SNACKS" to "Snacks")
                    add("DINNER" to "Dinner")
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(
                    start = 4.dp,
                    end = 4.dp,
                    top = 6.dp,
                    bottom = navBottomPadding + 28.dp
                ),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(
                    items = meals,
                    key = { _, (mealKey, _) -> "${page}_$mealKey" }
                ) { index, (mealKey, mealTitle) ->
                    val raw = getMenuValueForDay(menuByType[mealKey], dayKey)
                    val dishes = remember(raw) { parseDishEntries(raw) }
                    val isSpotlight = mealKey == upcomingKey

                    TimelineSpotlightMealRow(
                        mealKey = mealKey,
                        title = mealTitle,
                        dishes = dishes,
                        isSpotlight = isSpotlight,
                        showConnectorBelow = index < meals.lastIndex
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineSpotlightMealRow(
    mealKey: String,
    title: String,
    dishes: List<DishEntry>,
    isSpotlight: Boolean,
    showConnectorBelow: Boolean
) {
    val tokens = LocalHostelTokens.current
    val specialCount = remember(dishes) { dishes.count { it.isSpecial } }
    val railColor = if (isSpotlight) tokens.brandPrimary.copy(alpha = 0.55f) else tokens.cardBorder

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(68.dp)
        ) {
            MealIllustration(mealKey, 68.dp)
            if (showConnectorBelow) {
                Canvas(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .padding(vertical = 4.dp)
                ) {
                    drawLine(
                        color = railColor,
                        start = Offset(size.width / 2f, 0f),
                        end = Offset(size.width / 2f, size.height),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Right Meal Content Surface with In-Place Spotlight Accent
        Surface(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (showConnectorBelow) 14.dp else 0.dp),
            shape = ShapeBentoTile,
            color = if (isSpotlight) {
                tokens.brandContainerActive.copy(alpha = if (tokens.isDark) 0.38f else 0.48f)
            } else {
                tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.52f else 0.72f)
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.headingInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (specialCount > 0) {
                            Surface(
                                shape = ShapePill,
                                color = tokens.committeeGoldBg
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = tokens.committeeGoldInk,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "Special",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = tokens.committeeGoldInk
                                    )
                                }
                            }
                        }
                        if (isSpotlight) {
                            Surface(
                                shape = ShapePill,
                                color = tokens.brandContainerActive
                            ) {
                                Text(
                                    text = "Up Next",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.onBrandContainerActive,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                DishChipGrid(dishes = dishes)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuWeekOverview(weeklyMenu: List<WeeklyMenuDto>) {
    val tokens = LocalHostelTokens.current
    val todayIndex = remember { getTodayDayIndex().coerceIn(0, 6) }
    val mealOptions = remember {
        listOf(
            "BREAKFAST" to "Breakfast",
            "LUNCH" to "Lunch",
            "SNACKS" to "Snacks",
            "DINNER" to "Dinner"
        )
    }
    var selectedMealKey by remember { mutableStateOf("LUNCH") }
    val menuByType = remember(weeklyMenu) { weeklyMenu.associateBy { it.mealType } }
    val selectedDto = menuByType[selectedMealKey]

    Column(modifier = Modifier.fillMaxSize()) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            mealOptions.forEach { (key, label) ->
                val selected = key == selectedMealKey
                FilterChip(
                    selected = selected,
                    onClick = { selectedMealKey = key },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.brandPrimary,
                        selectedLabelColor = tokens.onBrandPrimary,
                        containerColor = tokens.cardSurface,
                        labelColor = tokens.headingInk
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = tokens.cardBorder,
                        selectedBorderColor = tokens.brandPrimary
                    ),
                    modifier = Modifier.testTag("menu_week_filter_${key.lowercase()}")
                )
            }
        }

        val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = navBottomPadding + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(
                items = DAY_KEYS,
                key = { _, dayKey -> "${selectedMealKey}_$dayKey" }
            ) { index, dayKey ->
                val isToday = index == todayIndex
                val dishes = remember(selectedDto, dayKey) {
                    parseDishEntries(getMenuValueForDay(selectedDto, dayKey))
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeBentoTile,
                    color = if (isToday) {
                        tokens.brandContainerActive.copy(alpha = if (tokens.isDark) 0.38f else 0.48f)
                    } else {
                        tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.52f else 0.72f)
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = FULL_DAYS_OF_WEEK[index],
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isToday) tokens.brandPrimary else tokens.headingInk
                            )
                            if (isToday) {
                                Surface(
                                    shape = ShapePill,
                                    color = tokens.brandContainerActive
                                ) {
                                    Text(
                                        text = "Today",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = tokens.onBrandContainerActive,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        DishChipGrid(dishes = dishes)
                    }
                }
            }
        }
    }
}

@Composable
fun MenuEditContent(
    editState: MutableMap<String, MutableMap<String, String>>
) {
    val tokens = LocalHostelTokens.current
    val todayIndex = remember { getTodayDayIndex() }
    var selectedDayIndex by remember { mutableIntStateOf(todayIndex.coerceIn(0..6)) }

    val updateItem = remember(editState) {
        { type: String, dayKey: String, value: String ->
            editState[type]?.put(dayKey, value)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        DaySelector(
            selectedDayIndex = selectedDayIndex,
            onDaySelected = { selectedDayIndex = it }
        )

        val dayName = DAYS_OF_WEEK[selectedDayIndex].lowercase().replaceFirstChar { it.titlecase() }
        val isToday = selectedDayIndex == todayIndex
        val headerText = if (isToday) "Edit · $dayName · Today" else "Edit · $dayName"

        Text(
            text = headerText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = tokens.brandPrimary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )

        val selectedKey = DAY_KEYS[selectedDayIndex]

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "EDIT_BREAKFAST", contentType = "menu_edit_card") {
                val type = "BREAKFAST"
                StaggeredItem(index = 0) {
                    StatefulEditableCard(
                        title = "Breakfast",
                        value = editState[type]?.get(selectedKey) ?: "",
                        onValueChange = { updateItem(type, selectedKey, it) },
                        key = selectedKey
                    )
                }
            }
            item(key = "EDIT_LUNCH", contentType = "menu_edit_card") {
                val type = "LUNCH"
                StaggeredItem(index = 1) {
                    StatefulEditableCard(
                        title = "Lunch",
                        value = editState[type]?.get(selectedKey) ?: "",
                        onValueChange = { updateItem(type, selectedKey, it) },
                        key = selectedKey
                    )
                }
            }
            item(key = "EDIT_SNACKS", contentType = "menu_edit_card") {
                val type = "SNACKS"
                StaggeredItem(index = 2) {
                    StatefulEditableCard(
                        title = "Snacks",
                        value = editState[type]?.get(selectedKey) ?: "",
                        onValueChange = { updateItem(type, selectedKey, it) },
                        key = selectedKey
                    )
                }
            }
            item(key = "EDIT_DINNER", contentType = "menu_edit_card") {
                val type = "DINNER"
                StaggeredItem(index = 3) {
                    StatefulEditableCard(
                        title = "Dinner",
                        value = editState[type]?.get(selectedKey) ?: "",
                        onValueChange = { updateItem(type, selectedKey, it) },
                        key = selectedKey
                    )
                }
            }
        }
    }
}

@Composable
private fun StatefulEditableCard(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    key: Any
) {
    var text by remember(key) { mutableStateOf(value) }

    GenericMenuCard(
        title = title,
        content = text,
        isEditable = true,
        onValueChange = {
            text = it
            onValueChange(it)
        }
    )
}

private val previewWeeklyMenu = listOf(
    WeeklyMenuDto(
        mealType = "BREAKFAST",
        mon = "Idli, Sambar, Coconut Chutney, \$Filter Coffee\$",
        tue = "Pongal, Vada, Sambar",
        wed = "Dosa, Tomato Chutney",
        thu = "Poori, Potato Masala",
        fri = "Upma, Banana",
        sat = "Rava Dosa, Chutney",
        sun = "\$Chole Bhature\$, Tea"
    ),
    WeeklyMenuDto(
        mealType = "LUNCH",
        mon = "Steamed Rice, Dal Tadka, Aloo Gobi, Curd",
        tue = "Veg Biryani, Raita, \$Paneer Butter Masala\$",
        wed = "Rice, Rasam, Poriyal, Papad",
        thu = "Chapati, Rajma, Jeera Rice",
        fri = "Rice, Sambar, Aviyal, Curd",
        sat = "Tomato Rice, Potato Fry",
        sun = "\$Special Meals\$, Payasam"
    ),
    WeeklyMenuDto(
        mealType = "SNACKS",
        mon = "Samosa, Tea",
        tue = "Biscuits, Coffee",
        wed = "Bajji, Tea",
        thu = "Vada, Coffee",
        fri = "Cake, Tea",
        sat = "Puffs, Coffee",
        sun = "Bondas, Tea"
    ),
    WeeklyMenuDto(
        mealType = "DINNER",
        mon = "Chapati, Mixed Veg Curry, Rice",
        tue = "Dosa, Sambar, Chutney",
        wed = "Parotta, Veg Kurma",
        thu = "Chapati, Dal Fry, Curd Rice",
        fri = "Idiyappam, Coconut Milk",
        sat = "Fried Rice, Gobi Manchurian",
        sun = "Chapati, \$Paneer Curry\$, Milk"
    )
)

@Preview(name = "Menu - Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MenuScreenPreviewLight() {
    GCESHostelTheme(darkTheme = false, isFemale = false) {
        MenuScreen(
            uiState = MenuUiState(
                isLoading = false,
                weeklyMenu = previewWeeklyMenu,
                canEdit = true
            ),
            onUpdateWeekly = {}
        )
    }
}

@Preview(name = "Menu - Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun MenuScreenPreviewDark() {
    GCESHostelTheme(darkTheme = true, isFemale = false) {
        MenuScreen(
            uiState = MenuUiState(
                isLoading = false,
                weeklyMenu = previewWeeklyMenu,
                canEdit = false
            ),
            onUpdateWeekly = {}
        )
    }
}
