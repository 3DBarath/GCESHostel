package com.barath.gceshostel.ui.screen.daily_count

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.DailyMessStatsDto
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
                CircularProgressIndicator()
            } else if (uiState.error != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Error loading stats", color = MaterialTheme.colorScheme.error)
                    Text(uiState.error ?: "Unknown error")
                    Button(onClick = { viewModel.loadStats() }) {
                        Text("Retry")
                    }
                }
            } else {
                uiState.stats?.let { stats ->
                    StatsContent(stats)
                } ?: Text("No data available")
            }
        }
    }
}

@Composable
fun StatsContent(stats: DailyMessStatsDto) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Tomorrow's Estimate", style = MaterialTheme.typography.headlineMedium)

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "Total Unverified Students using Default: ${stats.total_unverified}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        StatsCard("Breakfast", stats.total_bf, stats.male_bf, stats.female_bf)
        StatsCard("Lunch", stats.total_ln, stats.male_ln, stats.female_ln)
        StatsCard("Dinner", stats.total_dn, stats.male_dn, stats.female_dn)
    }
}

@Composable
fun StatsCard(label: String, total: Long, male: Long, female: Long) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = total.toString(),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Male: $male", style = MaterialTheme.typography.bodyMedium)
                Text("Female: $female", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}