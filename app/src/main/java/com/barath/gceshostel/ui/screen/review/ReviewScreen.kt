package com.barath.gceshostel.ui.screen.review

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.ReviewSummary
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill

private val BentoCardShape = ShapeHeroCard
private val TonalInputShape = RoundedCornerShape(18.dp)
private val PillChipShape = ShapePill
private val MedallionShape = RoundedCornerShape(20.dp)
private val RatingStarGold = Color(0xFFF59E0B)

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

@OptIn(ExperimentalMaterial3Api::class)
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
    val formattedMealTime = remember(mealTime) {
        mealTime.lowercase(java.util.Locale.getDefault())
            .replaceFirstChar { it.titlecase(java.util.Locale.getDefault()) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HostelAmbientBackdrop(tokens = tokens)

        Scaffold(
            topBar = NavBackTopBar("Review $formattedMealTime", onNavBack = LocalOnBack.current),
            containerColor = Color.Transparent
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                if (isExpanded) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 980.dp)
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            CommunityRatingCard(uiState = uiState, tokens = tokens)
                        }

                        Column(
                            modifier = Modifier
                                .weight(1.2f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            when {
                                uiState.isCheckingEligibility -> ReviewEligibilityLoadingCard(tokens = tokens)
                                !uiState.isEligible -> ReviewIneligibleCard(uiState = uiState)
                                !uiState.isTimeValid -> ReviewLockedCard(uiState = uiState)
                                else -> ReviewInputCard(
                                    uiState = uiState,
                                    onRatingChanged = onRatingChanged,
                                    onCommentChanged = onCommentChanged,
                                    onSubmit = onSubmit,
                                    tokens = tokens
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        CommunityRatingCard(uiState = uiState, tokens = tokens)

                        when {
                            uiState.isCheckingEligibility -> ReviewEligibilityLoadingCard(tokens = tokens)
                            !uiState.isEligible -> ReviewIneligibleCard(uiState = uiState)
                            !uiState.isTimeValid -> ReviewLockedCard(uiState = uiState)
                            else -> ReviewInputCard(
                                uiState = uiState,
                                onRatingChanged = onRatingChanged,
                                onCommentChanged = onCommentChanged,
                                onSubmit = onSubmit,
                                tokens = tokens
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CommunityRatingCard(
    uiState: ReviewUiState,
    tokens: HostelPaletteTokens = LocalHostelTokens.current
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = BentoCardShape,
        color = tokens.cardSurface,
        tonalElevation = 1.dp,
        shadowElevation = if (tokens.isDark) 0.dp else 3.dp,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (uiState.stats != null) {
                Text(
                    text = "Community Rating",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.subtitleInk
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = String.format("%.1f", uiState.stats.averageRating),
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 44.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = tokens.headingInk
                    )

                    Surface(
                        modifier = Modifier.size(46.dp),
                        shape = CircleShape,
                        color = tokens.committeeGoldBg,
                        border = BorderStroke(1.dp, tokens.committeeGoldBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Rating star",
                                tint = RatingStarGold,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "${uiState.stats.totalReviews} student reviews logged",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = tokens.subtitleInk
                )
            } else if (uiState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(36.dp)
                        .padding(4.dp),
                    color = tokens.brandPrimary,
                    strokeWidth = 3.dp
                )
            } else {
                Text(
                    text = "No ratings yet",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = tokens.subtitleInk
                )
            }
        }
    }
}

@Composable
fun ReviewEligibilityLoadingCard(
    tokens: HostelPaletteTokens = LocalHostelTokens.current
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = BentoCardShape,
        color = tokens.cardSurface,
        tonalElevation = 1.dp,
        shadowElevation = if (tokens.isDark) 0.dp else 2.dp,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(36.dp),
                color = tokens.brandPrimary,
                strokeWidth = 3.dp
            )
        }
    }
}

@Composable
fun ReviewLockedCard(uiState: ReviewUiState) {
    val tokens = LocalHostelTokens.current
    val onNavBack = LocalOnBack.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = BentoCardShape,
        color = tokens.warningBg,
        border = BorderStroke(1.dp, tokens.warningInk.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(MedallionShape)
                    .background(tokens.cardSurface.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Review Window Locked",
                    tint = tokens.warningInk,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = "Review Window Closed",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = tokens.warningInk
            )

            Text(
                text = uiState.timeError ?: "Meal review window opens only during scheduled dining hours.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = tokens.warningInk.copy(alpha = 0.9f)
            )

            OutlinedButton(
                onClick = onNavBack,
                shape = PillChipShape,
                border = BorderStroke(1.dp, tokens.warningInk.copy(alpha = 0.35f)),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Back to home", style = MaterialTheme.typography.labelLarge, color = tokens.warningInk)
            }
        }
    }
}

@Composable
fun ReviewIneligibleCard(uiState: ReviewUiState) {
    val tokens = LocalHostelTokens.current
    val onNavBack = LocalOnBack.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = BentoCardShape,
        color = tokens.warningBg,
        border = BorderStroke(1.dp, tokens.warningInk.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(MedallionShape)
                    .background(tokens.cardSurface.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Restricted",
                    tint = tokens.warningInk,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = "Review Restricted",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = tokens.warningInk
            )

            Text(
                text = uiState.eligibilityError ?: "You haven't opted for this meal today.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = tokens.warningInk.copy(alpha = 0.9f)
            )

            OutlinedButton(
                onClick = onNavBack,
                shape = PillChipShape,
                border = BorderStroke(1.dp, tokens.warningInk.copy(alpha = 0.35f)),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Back to home", style = MaterialTheme.typography.labelLarge, color = tokens.warningInk)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviewInputCard(
    uiState: ReviewUiState,
    onRatingChanged: (Int) -> Unit,
    onCommentChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    tokens: HostelPaletteTokens = LocalHostelTokens.current
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = BentoCardShape,
        color = tokens.cardSurface,
        tonalElevation = 1.dp,
        shadowElevation = if (tokens.isDark) 0.dp else 3.dp,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                text = if (uiState.hasReviewed) "Your Rating" else "Rate This Meal",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = tokens.subtitleInk
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 1..5) {
                    val isSelected = i <= uiState.rating

                    val starScaleState = animateFloatAsState(
                        targetValue = if (isSelected) 1.14f else 1.0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "star_scale_$i"
                    )

                    val starTint by animateColorAsState(
                        targetValue = if (isSelected) RatingStarGold else tokens.subtitleInk.copy(alpha = 0.28f),
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "star_tint_$i"
                    )

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .graphicsLayer {
                                val s = starScaleState.value
                                scaleX = s
                                scaleY = s
                            }
                            .clip(CircleShape)
                            .testTag("review_star_$i")
                            .clickable(enabled = !uiState.hasReviewed) {
                                onRatingChanged(i)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Rate $i stars",
                            tint = starTint,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = uiState.rating > 0,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val ratingLabel = when (uiState.rating) {
                    1 -> "Poor"
                    2 -> "Fair"
                    3 -> "Average"
                    4 -> "Good"
                    5 -> "Excellent"
                    else -> ""
                }

                Surface(
                    color = tokens.tonalWellFill,
                    shape = PillChipShape,
                    border = BorderStroke(1.dp, tokens.cardBorder)
                ) {
                    Text(
                        text = ratingLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.brandPrimary,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = uiState.rating > 0 && !uiState.hasReviewed && uiState.isTimeValid,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Quick Feedback",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.subtitleInk
                    )

                    val chips = presetComments[uiState.rating] ?: emptyList()
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        chips.forEach { chipText ->
                            val isSelected = uiState.comment.contains(chipText)

                            val pillBgColor by animateColorAsState(
                                targetValue = if (isSelected) tokens.brandContainerActive else tokens.tonalWellFill,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "pill_bg_$chipText"
                            )

                            val pillTextColor by animateColorAsState(
                                targetValue = if (isSelected) tokens.onBrandContainerActive else tokens.headingInk,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "pill_text_$chipText"
                            )

                            val view = androidx.compose.ui.platform.LocalView.current
                            Surface(
                                onClick = {
                                    val chipWithComma = "$chipText, "
                                    val newComment = if (isSelected) {
                                        var temp = uiState.comment.replace(chipWithComma, "")
                                        if (temp == uiState.comment) {
                                            temp = uiState.comment.replace(chipText, "")
                                        }
                                        temp.replace("  ", " ").trim()
                                    } else {
                                        if (uiState.comment.isBlank()) {
                                            chipWithComma
                                        } else {
                                            val prefix = if (uiState.comment.endsWith(" ")) "" else " "
                                            "${uiState.comment}$prefix$chipWithComma"
                                        }
                                    }
                                    com.barath.gceshostel.ui.theme.Haptics.clockTick(view)
                                    onCommentChanged(newComment)
                                },
                                shape = PillChipShape,
                                color = pillBgColor,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) tokens.brandPrimary else tokens.cardBorder
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("review_chip_${chipText.lowercase().replace(" ", "_")}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = chipText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = pillTextColor
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!uiState.hasReviewed && uiState.isTimeValid) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = TonalInputShape,
                        color = tokens.tonalWellFill,
                        border = BorderStroke(1.dp, tokens.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            if (uiState.comment.isEmpty()) {
                                Text(
                                    text = "Share optional remarks (e.g., taste, hygiene)...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.subtitleInk.copy(alpha = 0.7f)
                                )
                            }

                            BasicTextField(
                                value = uiState.comment,
                                onValueChange = {
                                    if (it.length <= 150) {
                                        onCommentChanged(it)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("review_comment_input"),
                                minLines = 3,
                                maxLines = 5,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = tokens.headingInk
                                ),
                                cursorBrush = SolidColor(tokens.brandPrimary)
                            )
                        }
                    }

                    Text(
                        text = "${uiState.comment.length} / 150",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.comment.length >= 150) tokens.warningInk else tokens.subtitleInk
                    )
                }
            } else if (uiState.comment.isNotBlank()) {
                Surface(
                    shape = TonalInputShape,
                    color = tokens.tonalWellFill,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.comment,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.bodyInk,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            }

            if (!uiState.hasReviewed && uiState.isTimeValid) {
                val isButtonEnabled = uiState.rating > 0 && !uiState.isLoading
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()

                val buttonPressScaleState = animateFloatAsState(
                    targetValue = if (isPressed && isButtonEnabled) 0.97f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "review_btn_scale"
                )

                Button(
                    onClick = onSubmit,
                    enabled = isButtonEnabled,
                    interactionSource = interactionSource,
                    shape = ShapeInnerSlot,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.brandPrimary,
                        contentColor = tokens.onBrandPrimary,
                        disabledContainerColor = tokens.brandPrimary.copy(alpha = 0.35f),
                        disabledContentColor = tokens.onBrandPrimary.copy(alpha = 0.6f)
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("review_submit_button")
                        .graphicsLayer {
                            val s = buttonPressScaleState.value
                            scaleX = s
                            scaleY = s
                        }
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = tokens.onBrandPrimary,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = if (uiState.rating > 0) "Submit Review" else "Select Rating to Submit",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Preview(name = "Review - Eligible Daylight", showBackground = true)
@Composable
private fun ReviewScreenEligiblePreview() {
    GCESHostelTheme(darkTheme = false, isFemale = false) {
        ReviewScreen(
            mealTime = "BREAKFAST",
            uiState = ReviewUiState(
                isCheckingEligibility = false,
                isEligible = true,
                isTimeValid = true,
                rating = 4,
                comment = "Tasty, Well Prepared, ",
                stats = ReviewSummary(averageRating = 4.2, totalReviews = 38)
            ),
            onRatingChanged = {},
            onCommentChanged = {},
            onSubmit = {},
            windowSizeClass = WindowSizeClass.calculateFromSize(androidx.compose.ui.unit.DpSize(390.dp, 844.dp))
        )
    }
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Preview(name = "Review - Locked Daylight", showBackground = true)
@Composable
private fun ReviewScreenLockedPreview() {
    GCESHostelTheme(darkTheme = false, isFemale = false) {
        ReviewScreen(
            mealTime = "LUNCH",
            uiState = ReviewUiState(
                isCheckingEligibility = false,
                isEligible = true,
                isTimeValid = false,
                timeError = "Lunch review window opens between 12:30 PM and 2:30 PM.",
                stats = ReviewSummary(averageRating = 3.8, totalReviews = 62)
            ),
            onRatingChanged = {},
            onCommentChanged = {},
            onSubmit = {},
            windowSizeClass = WindowSizeClass.calculateFromSize(androidx.compose.ui.unit.DpSize(390.dp, 844.dp))
        )
    }
}
