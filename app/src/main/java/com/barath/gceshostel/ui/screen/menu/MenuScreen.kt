package com.barath.gceshostel.ui.screen.menu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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

    // Hoist the edit, keyed by isEditing so it resets on cancel/save
    val editState = remember(uiState.weeklyMenu, isEditing) {
        val derived = uiState.weeklyMenu.associate { dto ->
            dto.mealType to mutableMapOf(
                "mon" to dto.mon, "tue" to dto.tue, "wed" to dto.wed,
                "thu" to dto.thu, "fri" to dto.fri, "sat" to dto.sat, "sun" to dto.sun
            )
        }.toMutableMap()

        if (!derived.containsKey("BREAKFAST")) derived["BREAKFAST"] = mutableMapOf()
        if (!derived.containsKey("LUNCH")) derived["LUNCH"] = mutableMapOf()
        if (!derived.containsKey("DINNER")) derived["DINNER"] = mutableMapOf()

        derived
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
                        Button(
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
                // Pass the hoisted state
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
    // Default to current day
    var selectedDayIndex by remember { mutableIntStateOf(getTodayDayIndex().coerceIn(0..6)) }

    Column {
        DaySelector(
            selectedDayIndex = selectedDayIndex,
            onDaySelected = { selectedDayIndex = it }
        )

        // Pivot Data for Selected Day
        val selectedKey = DAY_KEYS[selectedDayIndex]

        // Helper to find DTO and get value
        fun getValue(type: String): String {
            return getMenuValueForDay(weeklyMenu.find { it.mealType == type }, selectedKey)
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
            item {
                StaggeredItem(index = 2) {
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

    fun updateItem(type: String, dayKey: String, value: String) {
        editState[type]?.put(dayKey, value)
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

            val selectedKey = DAY_KEYS[selectedDayIndex]

            // We need to check if the dayKey changed to force recomposition of the text field's internal state
            // if we were using a stateful component. 
            // GenericMenuCard (if stateless) should just take the value.
            // But `GenericMenuCard` uses `OutlinedTextField` which is stateless if we pass value/onValueChange.
            // However, in EditableMenuCard previously, we had `var text by remember(dayKey)`.
            // Let's replicate that behavior by hoisting or keying.

            // Actually, GenericMenuCard as defined in MenuComponents.kt takes `content` and `onValueChange`. 
            // It does NOT have internal state for the text. So the parent must supply the correct current value.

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
                            key = selectedKey // Pass key to reset state on day change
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
                    val type = "DINNER"
                    StaggeredItem(index = 2) {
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
    // Local state to prevent typing lag and ensure update
    // Reset when 'key' (day) changes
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
