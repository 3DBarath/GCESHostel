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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.components.ExpressiveHeroCard
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.StaggeredItem
import com.barath.gceshostel.ui.theme.LocalHostelTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiScreen(
    title: String = "Multi Screen",
    ids: List<String>,
    isColumn: Boolean? = null,
    onNav: (List<String>) -> Unit
) {
    val tokens = LocalHostelTokens.current
    val screens = ids.map { id ->
        Screen.getById(id) ?: Screen.Error
    }

    val useListLayout = isColumn == true || (isColumn == null && screens.size <= 2)
    val columns = if (useListLayout) GridCells.Fixed(1) else GridCells.Fixed(2)

    Box(modifier = Modifier.fillMaxSize()) {
        HostelAmbientBackdrop(tokens = tokens)

        Scaffold(
            containerColor = Color.Transparent,
            topBar = NavBackTopBar(title = title, onNavBack = LocalOnBack.current)
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyVerticalGrid(
                    columns = columns,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 16.dp,
                        bottom = 32.dp
                    ),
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
                    ) { index, screen ->
                        StaggeredItem(index = index) {
                            ExpressiveHeroCard(
                                title = screen.title,
                                subtitle = screenSubtitle(screen),
                                icon = screen.icon?.let {
                                    {
                                        Icon(
                                            imageVector = it,
                                            contentDescription = screen.title,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                },
                                onClick = { onNav(listOf(screen.route)) },
                                modifier = Modifier
                                    .height(if (useListLayout) 136.dp else 160.dp)
                                    .testTag("multi_card_${screen.route}")
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun screenSubtitle(screen: Screen): String? = when (screen) {
    Screen.VersionControl -> "Publish minimum app version & rollout controls"
    Screen.ServerEnvironment -> "Inspect node health, failover & DB sync status"
    Screen.DeveloperMetrics -> "Live latency telemetry, endpoint & operations hub"
    Screen.StudentList -> "Browse, filter & manage student records"
    Screen.AddStudent -> "Enroll single student or contiguous roll range"
    Screen.PromotionScreen -> "Promote academic batches or close graduating year"
    Screen.BulkDisable -> "Bulk enable/disable classes & global lock"
    Screen.PassAdminAccess -> "Transfer HEAD privileges securely"
    else -> null
}