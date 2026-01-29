package com.barath.gceshostel.ui.screen.menu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.barath.common.dto.MealType
import com.barath.common.dto.MenuResponse
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar
import java.time.LocalDate

@Composable
fun MenuRoute(
    viewModel: MenuViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // Simple state for switching between View and Create
    var isCreating by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            NavBackTopBar(
                title = if (isCreating) "Create Menu" else "Hostel Menu",
                onNavBack = if (isCreating) {
                    { isCreating = false }
                } else LocalOnBack.current
            )
        },
        floatingActionButton = {
            if (uiState.canEdit && !isCreating) {
                FloatingActionButton(onClick = { isCreating = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Add Menu")
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier
            .padding(padding)
            .fillMaxSize()) {
            if (uiState.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else if (uiState.error != null) {
                Text(
                    text = "Error: ${uiState.error}",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                if (isCreating) {
                    MenuCreationScreen(
                        onSubmit = { date, type, items, specials ->
                            viewModel.createMenu(date, type, items, specials)
                            isCreating = false
                        }
                    )
                } else {
                    MenuViewingScreen(uiState.menus)
                }
            }
        }
    }
}

@Composable
fun MenuViewingScreen(menus: List<MenuResponse>) {
    if (menus.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No menu available for this date.")
        }
    } else {
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
            items(menus) { menu ->
                MenuCard(menu)
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun MenuCard(menu: MenuResponse) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = menu.mealType.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))

            Text("Items:", style = MaterialTheme.typography.labelLarge)
            FlowRow(modifier = Modifier.padding(vertical = 4.dp)) {
                menu.items.forEach { item ->
                    SuggestionChip(
                        onClick = {},
                        label = { Text(item) },
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
            }

            if (menu.specialItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Specials:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                FlowRow(modifier = Modifier.padding(vertical = 4.dp)) {
                    menu.specialItems.forEach { item ->
                        AssistChip(
                            onClick = {},
                            label = { Text(item) },
                            modifier = Modifier.padding(end = 4.dp),
                            colors = AssistChipDefaults.assistChipColors(leadingIconContentColor = MaterialTheme.colorScheme.secondary)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MenuCreationScreen(
    onSubmit: (LocalDate, MealType, List<String>, List<String>) -> Unit
) {
    var dateStr by remember { mutableStateOf(LocalDate.now().toString()) }
    var selectedMealType by remember { mutableStateOf(MealType.BREAKFAST) }
    var itemsStr by remember { mutableStateOf("") }
    var specialItemsStr by remember { mutableStateOf("") }

    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Date Input (Simplified)
        OutlinedTextField(
            value = dateStr,
            onValueChange = { dateStr = it },
            label = { Text("Date (YYYY-MM-DD)") },
            modifier = Modifier.fillMaxWidth()
        )

        // Meal Type Dropdown
        Box(modifier = Modifier.fillMaxWidth()) {
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded }
            ) {
                OutlinedTextField(
                    value = selectedMealType.name,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Meal Type") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    MealType.values().forEach { type ->
                        DropdownMenuItem(
                            text = { Text(type.name) },
                            onClick = {
                                selectedMealType = type
                                expanded = false
                            }
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = itemsStr,
            onValueChange = { itemsStr = it },
            label = { Text("Items (comma separated)") },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = specialItemsStr,
            onValueChange = { specialItemsStr = it },
            label = { Text("Special Items (comma separated)") },
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                val date = try {
                    LocalDate.parse(dateStr)
                } catch (e: Exception) {
                    LocalDate.now()
                } // Fallback/Error handling
                val items = itemsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val specials = specialItemsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                onSubmit(date, selectedMealType, items, specials)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Publish Menu")
        }
    }
}
