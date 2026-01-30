package com.barath.gceshostel.ui.screen.menu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.WeeklyMenuDto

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

    Scaffold(
        floatingActionButton = {
            if (uiState.canEdit) {
                FloatingActionButton(onClick = { isEditing = !isEditing }) {
                    Icon(
                        imageVector = if (isEditing) Icons.Default.Close else Icons.Default.Edit,
                        contentDescription = if (isEditing) "Cancel Editing" else "Edit Menu"
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            if (uiState.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (isEditing) {
                MenuEditContent(weeklyMenu = uiState.weeklyMenu, onSave = {
                    onUpdateWeekly(it)
                    isEditing = false
                })
            } else {
                MenuDisplayContent(weeklyMenu = uiState.weeklyMenu)
            }
        }
    }
}

@Composable
fun MenuDisplayContent(weeklyMenu: List<WeeklyMenuDto>) {
    // Days of Week
    val days = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
    // Map simplified keys to full keys if needed, or just allow index mapping needed for data
    val dayKeys = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

    // Default to current day (0-6, Mon-Sun)
    val calendar = java.util.Calendar.getInstance()
// Calendar.DAY_OF_WEEK returns: Sun=1, Mon=2, ... Sat=7
// Formula to convert to (Mon=0 .. Sun=6): (day + 5) % 7
    val todayIndex = (calendar.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7
    var selectedDayIndex by remember { mutableIntStateOf(if (todayIndex in 0..6) todayIndex else 0) }

    Column {
        ScrollableTabRow(selectedTabIndex = selectedDayIndex, edgePadding = 0.dp) {
            days.forEachIndexed { index, title ->
                Tab(
                    selected = selectedDayIndex == index,
                    onClick = { selectedDayIndex = index },
                    text = { Text(title) }
                )
            }
        }

        // Pivot Data for Selected Day
        val selectedKey = dayKeys[selectedDayIndex]
        val breakfast =
            weeklyMenu.find { it.mealType == "BREAKFAST" }?.let { getDayValue(it, selectedKey) } ?: "Not Set"
        val lunch = weeklyMenu.find { it.mealType == "LUNCH" }?.let { getDayValue(it, selectedKey) } ?: "Not Set"
        val dinner = weeklyMenu.find { it.mealType == "DINNER" }?.let { getDayValue(it, selectedKey) } ?: "Not Set"

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item { MenuCard("Breakfast", breakfast) }
            item { MenuCard("Lunch", lunch) }
            item { MenuCard("Dinner", dinner) }
        }
    }
}

// Helper to extract property by key string without reflection (simple when)
fun getDayValue(dto: WeeklyMenuDto, key: String): String {
    return when (key) {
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
fun MenuCard(title: String, content: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(content, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
fun MenuEditContent(
    weeklyMenu: List<WeeklyMenuDto>,
    onSave: (List<WeeklyMenuDto>) -> Unit
) {
    // Days of Week
    val days = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
    val dayKeys = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

    val calendar = java.util.Calendar.getInstance()
// Calendar.DAY_OF_WEEK returns: Sun=1, Mon=2, ... Sat=7
// Formula to convert to (Mon=0 .. Sun=6): (day + 5) % 7
    val todayIndex = (calendar.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7
    var selectedDayIndex by remember { mutableIntStateOf(if (todayIndex in 0..6) todayIndex else 0) }

    // State holder for edits
    val editState = remember(weeklyMenu) {
        val derived = weeklyMenu.associate { dto ->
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

    fun updateItem(type: String, dayKey: String, value: String) {
        editState[type]?.put(dayKey, value)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 80.dp)
        ) {
            ScrollableTabRow(selectedTabIndex = selectedDayIndex, edgePadding = 0.dp) {
                days.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedDayIndex == index,
                        onClick = { selectedDayIndex = index },
                        text = { Text(title) }
                    )
                }
            }

            val selectedKey = dayKeys[selectedDayIndex]

            LazyColumn(contentPadding = PaddingValues(16.dp)) {
                item {
                    EditableMenuCard("Breakfast", "BREAKFAST", selectedKey, editState) {
                        updateItem(
                            "BREAKFAST",
                            selectedKey,
                            it
                        )
                    }
                }
                item {
                    EditableMenuCard("Lunch", "LUNCH", selectedKey, editState) { updateItem("LUNCH", selectedKey, it) }
                }
                item {
                    EditableMenuCard("Dinner", "DINNER", selectedKey, editState) {
                        updateItem(
                            "DINNER",
                            selectedKey,
                            it
                        )
                    }
                }
            }
        }

        // Internal Save Button for Edit Mode
        FloatingActionButton(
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
                onSave(newDtos)
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(Icons.Default.Save, contentDescription = "Save Changes")
        }
    }
}

@Composable
fun EditableMenuCard(
    title: String,
    typeKey: String,
    dayKey: String,
    editState: MutableMap<String, MutableMap<String, String>>,
    onValueChange: (String) -> Unit
) {
    // Force recomposition when dayKey changes by using it as a key for remember
    // We read directly from the mutable map for initial value
    val initialValue = editState[typeKey]?.get(dayKey) ?: ""
    var text by remember(dayKey) { mutableStateOf(initialValue) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface) // Lighter for edit
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    onValueChange(it)
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Enter items...") }
            )
        }
    }
}
