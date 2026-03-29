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


        val selectedKey = DAY_KEYS[selectedDayIndex]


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

private val DAY_KEYS = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

private fun getTodayDayIndex(): Int {
    val calendar = java.util.Calendar.getInstance()
    val dayOfWeek = calendar.get(java.util.Calendar.DAY_OF_WEEK)
    return when (dayOfWeek) {
        java.util.Calendar.MONDAY -> 0
        java.util.Calendar.TUESDAY -> 1
        java.util.Calendar.WEDNESDAY -> 2
        java.util.Calendar.THURSDAY -> 3
        java.util.Calendar.FRIDAY -> 4
        java.util.Calendar.SATURDAY -> 5
        java.util.Calendar.SUNDAY -> 6
        else -> 0
    }
}

private fun getMenuValueForDay(dto: WeeklyMenuDto?, dayKey: String): String {
    if (dto == null) return ""
    return when (dayKey) {
        "mon" -> dto.mon
        "tue" -> dto.tue
        "wed" -> dto.wed
        "thu" -> dto.thu
        "fri" -> dto.fri
        "sat" -> dto.sat
        "sun" -> dto.sun
        else -> ""
    }
}

@Composable
private fun GenericMenuCard(
    title: String,
    content: String,
    isEditable: Boolean = false,
    onValueChange: (String) -> Unit = {}
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            if (isEditable) {
                OutlinedTextField(
                    value = content,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(text = content, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun DaySelector(
    selectedDayIndex: Int,
    onDaySelected: (Int) -> Unit
) {
    val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        days.forEachIndexed { index, day ->
            FilterChip(
                selected = selectedDayIndex == index,
                onClick = { onDaySelected(index) },
                label = { Text(day) }
            )
        }
    }
}
