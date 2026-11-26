package com.barath.gceshostel.ui.screen.daily_count

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.FreeBreakfast
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.DailyMessStatsDto
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.components.HostelCircleIconButton
import com.barath.gceshostel.ui.components.HostelEmblemMedallion
import com.barath.gceshostel.ui.components.HostelSubScreenScaffold
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.MealStatsCard
import com.barath.gceshostel.ui.components.PolygonLoader
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapePill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewCountRoute(
    viewModel: ViewCountViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HostelSubScreenScaffold(
        title = "Food Count Stats",
        onNavBack = LocalOnBack.current,
        actions = {
            HostelCircleIconButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Refresh",
                onClick = { viewModel.loadStats() },
                modifier = Modifier
                    .padding(end = 4.dp)
                    .testTag("view_count_refresh_button")
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
                when (val state = uiState) {
                    is UiState.Loading -> {
                        PolygonLoader(color = tokens.brandPrimary)
                    }
                    is UiState.Error -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 440.dp)
                                .padding(24.dp),
                            shape = ShapeBentoTile,
                            color = tokens.cardSurface,
                            border = BorderStroke(1.dp, tokens.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HostelEmblemMedallion(
                                    backgroundColor = tokens.scoreCoralBg,
                                    iconTint = tokens.scoreCoralInk,
                                    icon = Icons.Rounded.CloudOff,
                                    size = 76.dp,
                                    iconSize = 32.dp
                                )
                                Text(
                                    "Unable to Load Food Stats",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.headingInk
                                )
                                Text(
                                    state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.subtitleInk,
                                    textAlign = TextAlign.Center
                                )
                                LoadingButton(
                                    onClick = { viewModel.loadStats() },
                                    loading = false,
                                    shape = ShapePill,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("view_count_retry_button")
                                ) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                    is UiState.Success -> {
                        StatsContent(state.data)
                    }
                    is UiState.Idle -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            HostelEmblemMedallion(
                                backgroundColor = tokens.tonalWellFill,
                                iconTint = tokens.brandPrimary,
                                icon = Icons.Rounded.Inbox,
                                size = 76.dp,
                                iconSize = 32.dp
                            )
                            Text(
                                "No food count data available",
                                style = MaterialTheme.typography.bodyLarge,
                                color = tokens.subtitleInk
                            )
                            LoadingButton(
                                onClick = { viewModel.loadStats() },
                                loading = false,
                                shape = ShapePill,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("view_count_load_button")
                            ) {
                                Text("Load stats")
                            }
                        }
                    }
                }
            }
        }
    }

@Composable
fun StatsContent(stats: DailyMessStatsDto) {
    val tokens = LocalHostelTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = tokens.warningBg,
                shape = ShapeBentoTile,
                border = BorderStroke(1.dp, tokens.warningInk.copy(alpha = 0.28f))
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = tokens.warningInk,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Pending Approvals",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = tokens.warningInk
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${stats.total_unverified} students haven't replied yet. Their default preferences are included below.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.headingInk
                    )
                }
            }

            MealStatsCard(
                mealName = "Breakfast",
                icon = Icons.Rounded.FreeBreakfast,
                total = stats.total_bf,
                male = stats.male_bf,
                female = stats.female_bf,
                maleVerified = stats.male_bf_verified,
                femaleVerified = stats.female_bf_verified,
                maleAuto = stats.male_bf_auto,
                femaleAuto = stats.female_bf_auto
            )
            MealStatsCard(
                mealName = "Lunch",
                icon = Icons.Rounded.LunchDining,
                total = stats.total_ln,
                male = stats.male_ln,
                female = stats.female_ln,
                maleVerified = stats.male_ln_verified,
                femaleVerified = stats.female_ln_verified,
                maleAuto = stats.male_ln_auto,
                femaleAuto = stats.female_ln_auto
            )
            MealStatsCard(
                mealName = "Dinner",
                icon = Icons.Rounded.DinnerDining,
                total = stats.total_dn,
                male = stats.male_dn,
                female = stats.female_dn,
                maleVerified = stats.male_dn_verified,
                femaleVerified = stats.female_dn_verified,
                maleAuto = stats.male_dn_auto,
                femaleAuto = stats.female_dn_auto
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}