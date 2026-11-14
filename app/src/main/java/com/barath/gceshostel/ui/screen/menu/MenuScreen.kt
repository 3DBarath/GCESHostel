package com.barath.gceshostel.ui.screen.menu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.WeeklyMenuDto
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.StaggeredItem
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeInnerSlot

@Composable
fun MenuRoute(onShowToast: (String) -> Unit) {
    val viewModel: MenuViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    MenuScreen(
        uiState = uiState,
        onUpdateWeekly = { dtos -> viewModel.updateWeeklyMenu(dtos) { onShowToast(it) } }
    )
}

@Composable
fun MenuScreen(
    uiState: MenuUiState,
    onUpdateWeekly: (List<WeeklyMenuDto>) -> Unit
) {
    val tokens = LocalHostelTokens.current
    var isEditing by remember { mutableStateOf(false) }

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

    Box(modifier = Modifier.fillMaxSize()) {
        HostelAmbientBackdrop(tokens = tokens)

        Scaffold(
            containerColor = Color.Transparent,
            floatingActionButton = {
                if (uiState.canEdit && !isEditing) {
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
            topBar = NavBackTopBar("Menu", onNavBack = LocalOnBack.current),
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
                    if (uiState.isLoading) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = tokens.brandPrimary,
                            trackColor = tokens.tonalWellFill
                        )
                    }

                    if (isEditing) {
                        MenuEditContent(editState = editState)
                    } else {
                        MenuDisplayContent(weeklyMenu = uiState.weeklyMenu)
                    }
                }
            }
        }
    }
}

@Composable
fun MenuDisplayContent(weeklyMenu: List<WeeklyMenuDto>) {
    val tokens = LocalHostelTokens.current
    var selectedDayIndex by remember { mutableIntStateOf(getTodayDayIndex().coerceIn(0..6)) }

    Column(modifier = Modifier.fillMaxSize()) {
        DaySelector(
            selectedDayIndex = selectedDayIndex,
            onDaySelected = { selectedDayIndex = it }
        )

        val dayName = DAYS_OF_WEEK[selectedDayIndex].lowercase().replaceFirstChar { it.titlecase() }
        val isToday = selectedDayIndex == getTodayDayIndex()
        val headerText = if (isToday) "$dayName · Today" else dayName

        Text(
            text = headerText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = tokens.brandPrimary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )

        val selectedKey = DAY_KEYS[selectedDayIndex]

        val getValue = remember(weeklyMenu, selectedKey) {
            { type: String -> getMenuValueForDay(weeklyMenu.find { it.mealType == type }, selectedKey) }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StaggeredItem(index = 0) {
                    GenericMenuCard("Breakfast", getValue("BREAKFAST"))
                }
            }
            item {
                StaggeredItem(index = 1) {
                    GenericMenuCard("Lunch", getValue("LUNCH"))
                }
            }
            val snacksValue = getValue("SNACKS")
            if (snacksValue.isNotBlank() && snacksValue != "Not Set" && snacksValue != "Not set yet") {
                item {
                    StaggeredItem(index = 2) {
                        GenericMenuCard("Snacks", snacksValue)
                    }
                }
            }
            item {
                StaggeredItem(index = 3) {
                    GenericMenuCard("Dinner", getValue("DINNER"))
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
    var selectedDayIndex by remember { mutableIntStateOf(getTodayDayIndex().coerceIn(0..6)) }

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
        val isToday = selectedDayIndex == getTodayDayIndex()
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
            item {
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
            item {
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
            item {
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
            item {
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
