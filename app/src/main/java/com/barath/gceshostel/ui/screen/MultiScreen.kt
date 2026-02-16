package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.components.ExpressiveHeroCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiScreen(
    title: String = "Multi Screen",
    ids: List<String>,
    isColumn: Boolean? = null,
    onNav: (List<String>) -> Unit
) {
    val screens = ids.map { id ->
        Screen.getById(id) ?: Screen.Error
    }


    val useListLayout = isColumn == true || (isColumn == null && screens.size <= 2)
    val columns = if (useListLayout) GridCells.Fixed(1) else GridCells.Fixed(2)

    Scaffold(
        topBar = NavBackTopBar(title = title, onNavBack = LocalOnBack.current)
    ) { paddingValues ->
        LazyVerticalGrid(
            columns = columns,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            itemsIndexed(
                items = screens,
                span = { index, _ ->
                    val isLastItem = index == screens.lastIndex
                    val isOddCount = screens.size % 2 != 0





                    if (useListLayout || (isColumn == null && isLastItem && isOddCount)) {
                        GridItemSpan(maxLineSpan)
                    } else {
                        GridItemSpan(1)
                    }
                }
            ) { _, screen ->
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
                        .height(160.dp)
                )
            }


            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}