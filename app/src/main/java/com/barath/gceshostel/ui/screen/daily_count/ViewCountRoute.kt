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
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.components.PolygonLoader
import com.barath.gceshostel.ui.components.LoadingButton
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


        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            when (uiState) {
                is UiState.Loading -> {
                    PolygonLoader()
                }
                is UiState.Error -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Error loading stats", color = MaterialTheme.colorScheme.error)
                        Text((uiState as UiState.Error).message)
                        LoadingButton(
                            onClick = { viewModel.loadStats() },
                            loading = false
                        ) {
                            Text("Retry")
                        }
                    }
                }
                is UiState.Success -> {
                    StatsContent((uiState as UiState.Success).data)
                }
                is UiState.Idle -> {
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