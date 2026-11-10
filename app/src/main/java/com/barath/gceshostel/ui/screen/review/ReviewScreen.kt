package com.barath.gceshostel.ui.screen.review

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import com.barath.gceshostel.ui.components.LoadingButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar
import com.barath.gceshostel.ui.theme.AppShapes
import com.barath.gceshostel.ui.theme.LocalHostelTokens

@Composable
fun ReviewRoute(
    mealTime: String,
    onShowToast: (String) -> Unit,
    windowSizeClass: WindowSizeClass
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
        },
        windowSizeClass = windowSizeClass
    )
}

private val presetComments = mapOf(
    1 to listOf("Terrible", "Salty", "Bad Quality", "Inedible", "Too Spicy", "Undercooked"),
    2 to listOf("Below Average", "Needs Improvement", "Not Fresh", "Bland", "Could Be Better", "Disappointing"),
    3 to listOf("Average", "Okay", "Acceptable", "Decent", "Fine", "Nothing Special"),
    4 to listOf("Good", "Tasty", "Well Prepared", "Satisfying", "Nice", "Enjoyable"),
    5 to listOf("Excellent", "Delicious", "Perfect", "Amazing", "Best Ever", "Outstanding")
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    mealTime: String,
    uiState: ReviewUiState,
    onRatingChanged: (Int) -> Unit,
    onCommentChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    windowSizeClass: WindowSizeClass
) {
    val tokens = LocalHostelTokens.current
    val isExpanded = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

    Scaffold(
        topBar = NavBackTopBar("Review $mealTime", onNavBack = LocalOnBack.current),
        containerColor = tokens.canvasBg
    ) { innerPadding ->
        if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    CommunityRatingCard(uiState)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    if (uiState.isCheckingEligibility) {
                        ReviewEligibilityLoadingCard()
                    } else if (!uiState.isEligible) {
                        ReviewIneligibleCard(uiState)
                    } else if (!uiState.isTimeValid) {
                        ReviewLockedCard(uiState)
                    } else {
                        ReviewInputCard(uiState, onRatingChanged, onCommentChanged, onSubmit)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                CommunityRatingCard(uiState)
                if (uiState.isCheckingEligibility) {
                    ReviewEligibilityLoadingCard()
                } else if (!uiState.isEligible) {
                    ReviewIneligibleCard(uiState)
                } else if (!uiState.isTimeValid) {
                    ReviewLockedCard(uiState)
                } else {
                    ReviewInputCard(uiState, onRatingChanged, onCommentChanged, onSubmit)
                }
            }
        }
    }
}

@Composable
fun CommunityRatingCard(uiState: ReviewUiState) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = AppShapes.extraLarge,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (uiState.stats != null) {
                Text(
                    "Community Rating",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = String.format("%.1f", uiState.stats.averageRating),
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(48.dp)
                    )
                }
                Text(
                    "${uiState.stats.totalReviews} reviews",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                )
            } else if (uiState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Text(
                    "No ratings yet.\nBe the first!",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}


@Composable
fun ReviewEligibilityLoadingCard() {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        shape = AppShapes.extraLarge,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(40.dp),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Checking eligibility...",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ReviewLockedCard(uiState: ReviewUiState) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        ),
        shape = AppShapes.extraLarge,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Locked",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = "Review Locked",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = uiState.timeError ?: "Review not yet open",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
fun ReviewIneligibleCard(uiState: ReviewUiState) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = AppShapes.extraLarge,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Restricted",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = "Review Restricted",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = uiState.eligibilityError ?: "You haven't opted for this meal.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ReviewInputCard(
    uiState: ReviewUiState,
    onRatingChanged: (Int) -> Unit,
    onCommentChanged: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        shape = AppShapes.extraLarge,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                if (uiState.hasReviewed) "You Rated" else "Your Rating",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!uiState.hasReviewed) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 1..5) {
                        val isSelected = i <= uiState.rating
                        val scale by animateFloatAsState(
                            targetValue = if (isSelected) 1.1f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessLow
                            ),
                            label = "star_scale_$i"
                        )

                        val color by animateColorAsState(
                            targetValue = if (isSelected)
                                MaterialTheme.colorScheme.tertiary
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                            label = "star_color_$i"
                        )

                        Icon(
                            imageVector = if (isSelected) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Star $i",
                            tint = color,
                            modifier = Modifier
                                .size(56.dp)
                                .scale(scale)
                                .clickable(enabled = !uiState.hasReviewed) { onRatingChanged(i) }
                                .padding(4.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = uiState.rating > 0,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val ratingText = when (uiState.rating) {
                    1 -> "Poor"
                    2 -> "Fair"
                    3 -> "Average"
                    4 -> "Good"
                    5 -> "Excellent"
                    else -> ""
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = ratingText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    AnimatedVisibility(
        visible = uiState.rating > 0 && !uiState.hasReviewed && uiState.isTimeValid,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            shape = AppShapes.extraLarge,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Quick Comments",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )


                val chips = presetComments[uiState.rating] ?: emptyList()
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    chips.forEach { chipText ->
                        val isSelected = uiState.comment.contains(chipText)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                val chipWithComma = "$chipText, "
                                val newComment = if (isSelected) {
                                    var temp = uiState.comment.replace(chipWithComma, "")
                                    if (temp == uiState.comment) {
                                        temp = uiState.comment.replace(chipText, "")
                                    }
                                    temp.replace("  ", " ").trim()
                                } else {
                                    if (uiState.comment.isBlank()) "$chipWithComma"
                                    else {
                                        val prefix = if (uiState.comment.endsWith(" ")) "" else " "
                                        "${uiState.comment}$prefix$chipWithComma"
                                    }
                                }
                                onCommentChanged(newComment)
                            },
                            label = {
                                Text(
                                    chipText,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }
        }
    }


    if (!uiState.hasReviewed && uiState.isTimeValid) {
        OutlinedTextField(
            value = uiState.comment,
            onValueChange = {
                if (it.length <= 150) {
                    onCommentChanged(it)
                }
            },
            label = { Text("Additional Comments (Optional)") },
            placeholder = { Text("Share more details about your experience...") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            maxLines = 5,
            shape = AppShapes.large,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                focusedLabelColor = MaterialTheme.colorScheme.primary,
                cursorColor = MaterialTheme.colorScheme.primary
            ),
            supportingText = {
                Text(
                    text = "${uiState.comment.length} / 150",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (uiState.comment.length >= 150)
                        MaterialTheme.colorScheme.error
                    else
                        MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
    } else if (uiState.comment.isNotBlank()) {
        OutlinedTextField(
            value = uiState.comment,
            onValueChange = {},
            label = { Text("Your Comment") },
            readOnly = true,
            enabled = false,
            modifier = Modifier.fillMaxWidth(),
            shape = AppShapes.large,
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = MaterialTheme.colorScheme.outline,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }

    Spacer(Modifier.height(8.dp))
    if (!uiState.hasReviewed && uiState.isTimeValid) {
        LoadingButton(
            onClick = onSubmit,
            loading = uiState.isLoading,
            enabled = uiState.rating > 0 && !uiState.hasReviewed,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = AppShapes.large,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (uiState.rating > 0)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (uiState.rating > 0)
                    MaterialTheme.colorScheme.onPrimary
                else
                    MaterialTheme.colorScheme.onSurfaceVariant
            )
        ) {
            Text(
                if (uiState.hasReviewed) "Review Submitted" else "Submit Review",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
    Spacer(Modifier.height(16.dp))
}
