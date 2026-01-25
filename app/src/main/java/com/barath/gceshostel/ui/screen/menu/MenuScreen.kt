package com.barath.gceshostel.ui.screen.menu

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.barath.common.data.Menu
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar

@Composable
fun MenuRoute() {
    val viewModel: MenuViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = NavBackTopBar("Hostel Menu", onNavBack = LocalOnBack.current)
    ) { padding ->
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            MenuScreen(uiState.weeklyMenu, Modifier.padding(padding))
        }
    }
}

@Composable
fun MenuScreen(weeklyMenu: List<Menu>, modifier: Modifier = Modifier) {
    val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    weeklyMenu.forEach { menu ->
        Log.d("Menu", menu.mealTime)
        Log.d("Menu", menu.monday)
        Log.d("Menu", menu.tuesday)
        Log.d("Menu", menu.wednesday)
        Log.d("Menu", menu.thursday)
        Log.d("Menu", menu.friday)
        Log.d("Menu", menu.saturday)
        Log.d("Menu", menu.sunday)
    }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        items(weeklyMenu) { meal ->
            Text(
                text = meal.mealTime,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            days.forEach { day ->
                val menuString = when (day) {
                    "Monday" -> meal.monday
                    "Tuesday" -> meal.tuesday
                    "Wednesday" -> meal.wednesday
                    "Thursday" -> meal.thursday
                    "Friday" -> meal.friday
                    "Saturday" -> meal.saturday
                    else -> meal.sunday
                }
                MenuRow(day, menuString)
            }
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
        }
    }
}

@Composable
fun MenuRow(day: String, menuContent: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(day, modifier = Modifier.width(100.dp), fontWeight = FontWeight.Bold)
        val parts = menuContent.split(";")
        Column {
            parts.filter { it.isNotBlank() }.forEach { item ->
                val isToken = item.startsWith("$") && item.endsWith("$")
                val cleanItem = item.replace("$", "")

                Surface(
                    color = if (isToken) MaterialTheme.colorScheme.tertiaryContainer else Color.Transparent,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = cleanItem,
                        modifier = Modifier.padding(horizontal = 4.dp),
                        color = if (isToken) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}