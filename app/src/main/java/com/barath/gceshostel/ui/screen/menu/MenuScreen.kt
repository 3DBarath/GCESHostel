package com.barath.gceshostel.ui.screen.menu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.WeeklyMenuDto
import com.barath.gceshostel.ui.components.ExpressiveScaffold
import com.barath.gceshostel.ui.components.StaggeredItem
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar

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

    ExpressiveScaffold(
        floatingActionButton = {
            if (uiState.canEdit && !isEditing) {
                FloatingActionButton(onClick = { isEditing = true }) {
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
                BottomAppBar(
                    actions = {
                        OutlinedButton(
                            onClick = { isEditing = false },
                            modifier = Modifier.padding(start = 16.dp)
                        ) {
                            Text("Cancel")
                        }
                        Spacer(Modifier.weight(1f))
                        com.barath.gceshostel.ui.components.LoadingButton(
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
                            modifier = Modifier.padding(end = 16.dp)
                        ) {
                            Text("Save Changes")
                        }
                    }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            if (uiState.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (isEditing) {

                MenuEditContent(
                    editState = editState
                )
            } else {
                MenuDisplayContent(weeklyMenu = uiState.weeklyMenu)
            }
        }
    }
}

@Composable
fun MenuDisplayContent(weeklyMenu: List<WeeklyMenuDto>) {

    var selectedDayIndex by remember { mutableIntStateOf(getTodayDayIndex().coerceIn(0..6)) }

    Column {
        DaySelector(
            selectedDayIndex = selectedDayIndex,
            onDaySelected = { selectedDayIndex = it }
        )

        val dayName = DAYS_OF_WEEK[selectedDayIndex].lowercase().replaceFirstChar { it.titlecase() }
        val isToday = selectedDayIndex == getTodayDayIndex()
        val headerText = if (isToday) "$dayName's Menu (Today)" else "$dayName's Menu"

        Text(
            text = headerText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        val selectedKey = DAY_KEYS[selectedDayIndex]


        val getValue = remember(weeklyMenu, selectedKey) {
            { type: String -> getMenuValueForDay(weeklyMenu.find { it.mealType == type }, selectedKey) }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
    var selectedDayIndex by remember { mutableIntStateOf(getTodayDayIndex().coerceIn(0..6)) }

    val updateItem = remember(editState) {
        { type: String, dayKey: String, value: String -> 
            editState[type]?.put(dayKey, value)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 80.dp)
        ) {
            DaySelector(
                selectedDayIndex = selectedDayIndex,
                onDaySelected = { selectedDayIndex = it }
            )

            val dayName = DAYS_OF_WEEK[selectedDayIndex].lowercase().replaceFirstChar { it.titlecase() }
            val isToday = selectedDayIndex == getTodayDayIndex()
            val headerText = if (isToday) "Editing $dayName's Menu (Today)" else "Editing $dayName's Menu"

            Text(
                text = headerText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            val selectedKey = DAY_KEYS[selectedDayIndex]











             LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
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
