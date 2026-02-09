package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.components.ExpressiveHeroCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiScreen(title: String = "Multi Screen", ids: List<String>, onNav: (List<String>) -> Unit) {
    val screens = ids.map { id ->
        Screen.getById(id) ?: Screen.Error
    }
    Scaffold(
        topBar = NavBackTopBar(title = title, onNavBack = LocalOnBack.current)
    ) { paddingValues ->
        LazyColumn(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
                .padding(top = 64.dp)
        ) {
            items(screens) { screen ->
                ExpressiveHeroCard(
                    title = screen.title,
                    icon = screen.icon?.let {
                        {
                            Icon(
                                it,
                                contentDescription = null,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    },
                    onClick = { onNav(listOf(screen.route)) },
                    modifier = Modifier
                        .padding(start = 32.dp, end = 32.dp)
                        .height(160.dp) // Fixed height to replace aspect ratio
                )
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}
