package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiScreen(ids: List<String>, onNav: (List<String>) -> Unit) {
    val screens = ids.map { id ->
        Screen.getById(id) ?: Screen.Error
    }
    Scaffold(
        topBar = NavBackTopBar("Multi Screen", onNavBack = LocalOnBack.current)
    ) { paddingValues ->
        LazyColumn(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
                .padding(top = 64.dp)
        ) {
            items(screens) { screen ->

                DashboardCard(
                    menuItem = DashboardItem(label = screen.title, icon = screen.icon, route = listOf(screen.route)),
                    onNav = onNav, aspecRatio = 1.5f,
                    modifier = Modifier.padding(start = 32.dp, end = 32.dp)
                )
                Spacer(Modifier.height(32.dp))
            }
        }
    }

}
