package com.barath.gceshostel.ui.screen.review

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar

@Composable
fun ReviewRoute(
    mealTime: String,
    onShowToast: (String) -> Unit
) {
    val viewModel: ReviewViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(mealTime) {
        viewModel.fetchStats(mealTime)
    }

    ReviewScreen(
        mealTime = mealTime,
        uiState = uiState,
        onRatingChanged = viewModel::updateRating,
        onCommentChanged = viewModel::updateComment,
        onSubmit = {
            if (uiState.rating > 0) {
                viewModel.submitReview(mealTime) { onShowToast(it) }
            } else {
                onShowToast("Please select a rating")
            }
        }
    )
}

@Composable
fun ReviewScreen(
    mealTime: String,
    uiState: ReviewUiState,
    onRatingChanged: (Int) -> Unit,
    onCommentChanged: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Scaffold(
        topBar = NavBackTopBar("Place your Review", onNavBack = LocalOnBack.current)
    ) { innerPadding ->


        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Rate Today's $mealTime",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Live Stats Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (uiState.stats != null) {
                        Text("Community Rating", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = String.format("%.1f ★", uiState.stats.averageRating),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFC107)
                        )
                        Text("${uiState.stats.totalReviews} votes", style = MaterialTheme.typography.bodyMedium)
                    } else if (uiState.isLoading) {
                        CircularProgressIndicator()
                    } else {
                        Text("No ratings yet. Be the first!", style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Rating Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                for (i in 1..5) {
                    Icon(
                        imageVector = if (i <= uiState.rating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Star $i",
                        tint = if (i <= uiState.rating) Color(0xFFFFC107) else Color.Gray,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { onRatingChanged(i) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = uiState.comment,
                onValueChange = onCommentChanged,
                label = { Text("Comment (Optional)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onSubmit,
                enabled = !uiState.isLoading && uiState.rating > 0,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White)
                } else {
                    Text("Submit Review")
                }
            }
        }
    }

}
