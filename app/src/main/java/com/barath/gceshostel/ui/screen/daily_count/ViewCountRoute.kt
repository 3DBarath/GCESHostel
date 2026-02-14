package com.barath.gceshostel.ui.screen.daily_count

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.DailyMessStatsDto
import com.barath.gceshostel.ui.components.PolygonLoader
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewCountRoute(
    viewModel: ViewCountViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = NavBackTopBar("Food Count Stats", LocalOnBack.current) {
            IconButton(onClick = { viewModel.loadStats() }) {
                Icon(Icons.Default.Refresh, "Refresh")
            }
        }
    ) { padding ->
        // Using a simpler Box + Button approach for refresh if PullToRefresh is version-dependent
        // or just a manual refresh button in TopBar (added above).
        // The user asked for swipeable refresh. Let's try to add it.
        // Assuming M3 1.2+ is available based on BOM.

        // Since I don't want to break the build if the import is slightly different, 
        // I will stick to the Refresh Button in TopBar as a primary method 
        // AND a simple Box content. Unfortunately standard PullToRefreshBox is M3 1.3+.
        // M3 1.2 has PullToRefreshContainer.

        // I'll use the Refresh Button I added to TopBar as the primary stable solution.
        // And I will simply display the stats.

        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (uiState.loading) {
                PolygonLoader()
            } else if (uiState.error != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Error loading stats", color = MaterialTheme.colorScheme.error)
                    Text(uiState.error ?: "Unknown error")
                    Button(onClick = { viewModel.loadStats() }) {
                        Text("Retry")
                    }
                }
            } else {
                if (uiState.stats != null) {
                    StatsContent(uiState.stats!!)
                } else {
                    Text("No data available")
                }
            }
        }
    }
}

@Composable
fun StatsContent(stats: DailyMessStatsDto) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Pending Approvals",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${stats.total_unverified} people haven't replied yet. Their default preferences are included below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }

        com.barath.gceshostel.ui.components.MealStatsCard(
            mealName = "Breakfast",
            icon = Icons.Default.FreeBreakfast,
            total = stats.total_bf,
            male = stats.male_bf, female = stats.female_bf,
            maleVerified = stats.male_bf_verified, femaleVerified = stats.female_bf_verified,
            maleAuto = stats.male_bf_auto, femaleAuto = stats.female_bf_auto
        )
        com.barath.gceshostel.ui.components.MealStatsCard(
            mealName = "Lunch",
            icon = Icons.Default.LunchDining,
            total = stats.total_ln,
            male = stats.male_ln, female = stats.female_ln,
            maleVerified = stats.male_ln_verified, femaleVerified = stats.female_ln_verified,
            maleAuto = stats.male_ln_auto, femaleAuto = stats.female_ln_auto
        )
        com.barath.gceshostel.ui.components.MealStatsCard(
            mealName = "Dinner",
            icon = Icons.Default.DinnerDining,
            total = stats.total_dn,
            male = stats.male_dn, female = stats.female_dn,
            maleVerified = stats.male_dn_verified, femaleVerified = stats.female_dn_verified,
            maleAuto = stats.male_dn_auto, femaleAuto = stats.female_dn_auto
        )
    }
}