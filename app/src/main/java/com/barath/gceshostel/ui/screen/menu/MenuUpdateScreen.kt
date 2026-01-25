package com.barath.gceshostel.ui.screen.menu


import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun MenuUpdateRoute() {
    val viewModel: MenuUpdateViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    MenuUpdateScreen(
        menuList = uiState.menuList,
        availableTokens = uiState.availableTokens,
        onCellChange = viewModel::onMenuCellChange,
        onSave = viewModel::saveChanges
    )
}

@Composable
fun MenuUpdateScreen(
    menuList: List<com.barath.common.data.Menu>,
    availableTokens: List<String>,
    onCellChange: (Int, String, String) -> Unit,
    onSave: () -> Unit
) {
    val days = listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = onSave) { Text("Save") }
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            Row(Modifier.background(MaterialTheme.colorScheme.primaryContainer)) {
                Box(
                    Modifier
                        .width(80.dp)
                        .padding(8.dp)
                ) { Text("Meal") }
                days.forEach { day ->
                    Box(
                        Modifier
                            .width(150.dp)
                            .padding(8.dp)
                            .border(1.dp, Color.Gray)
                    ) {
                        Text(day.take(3), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            LazyColumn {
                itemsIndexed(menuList) { index, menu ->
                    Row(Modifier.fillMaxWidth()) {
                        Box(
                            Modifier
                                .width(80.dp)
                                .height(60.dp)
                                .padding(8.dp),
                            contentAlignment = androidx.compose.ui.Alignment.CenterStart
                        ) {
                            Text(menu.mealTime, style = MaterialTheme.typography.bodySmall)
                        }

                        days.forEach { day ->
                            val content = when (day) {
                                "MONDAY" -> menu.monday
                                "TUESDAY" -> menu.tuesday
                                "WEDNESDAY" -> menu.wednesday
                                "THURSDAY" -> menu.thursday
                                "FRIDAY" -> menu.friday
                                "SATURDAY" -> menu.saturday
                                else -> menu.sunday
                            }

                            MenuCell(
                                value = content,
                                allTokens = availableTokens,
                                onValueChange = { onCellChange(index, day, it) },
                                modifier = Modifier
                                    .width(150.dp)
                                    .height(60.dp)
                            )
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun MenuCell(
    value: String,
    allTokens: List<String>,
    onValueChange: (String) -> Unit,
    modifier: Modifier
) {
    var textFieldValue by remember(value) { mutableStateOf(TextFieldValue(value)) }
    var showDropdown by remember { mutableStateOf(false) }

    val tokenQuery = remember(textFieldValue.text) {
        val text = textFieldValue.text
        if (text.endsWith("$")) return@remember ""
        val lastDollar = text.lastIndexOf('$')
        if (lastDollar != -1 && lastDollar == text.length - 1) ""
        else if (lastDollar != -1 && text.indexOf(' ', lastDollar) == -1) {
            text.substring(lastDollar + 1)
        } else null
    }

    LaunchedEffect(tokenQuery) {
        showDropdown = tokenQuery != null
    }

    Box(modifier.border(0.5.dp, Color.LightGray)) {
        BasicTextField(
            value = textFieldValue,
            onValueChange = {
                textFieldValue = it
                onValueChange(it.text)
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
                .background(MaterialTheme.colorScheme.onBackground)
        )

        DropdownMenu(
            expanded = showDropdown && tokenQuery != null,
            onDismissRequest = { showDropdown = false },
            properties = PopupProperties(focusable = false)
        ) {
            val filtered = allTokens.filter { it.startsWith(tokenQuery ?: "", ignoreCase = true) }

            filtered.forEach { token ->
                DropdownMenuItem(
                    text = { Text(token) },
                    onClick = {
                        val text = textFieldValue.text
                        val lastDollar = text.lastIndexOf('$')
                        val newText = text.take(lastDollar) + "\$$token$ "
                        onValueChange(newText)
                        showDropdown = false
                    }
                )
            }
            if (filtered.isEmpty()) {
                DropdownMenuItem(text = { Text("New: $tokenQuery") }, onClick = {})
            }
        }
    }
}