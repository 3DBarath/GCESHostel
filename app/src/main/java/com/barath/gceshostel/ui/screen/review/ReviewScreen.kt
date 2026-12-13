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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.ReviewSummary
import com.barath.gceshostel.R
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.HostelIllustration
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
        onTag = viewModel::toggleTag,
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
    onTag: (String) -> Unit = {},
    onSubmit: () -> Unit,
    windowSizeClass: WindowSizeClass
) {
    val tokens = LocalHostelTokens.current
    val isExpanded = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
    val formattedMealTime = remember(mealTime) {
        mealTime.lowercase(java.util.Locale.getDefault())
            .replaceFirstChar { it.titlecase(java.util.Locale.getDefault()) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg)
    ) {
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
                if (isExpanded && uiState.hasReviewed) {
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
                            if (uiState.hasReviewed) CommunityRatingCard(uiState = uiState, tokens = tokens)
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
                                    onCommentChanged = onCommentChanged, onTag = onTag,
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
                        if (uiState.hasReviewed) CommunityRatingCard(uiState = uiState, tokens = tokens)

                        when {
                            uiState.isCheckingEligibility -> ReviewEligibilityLoadingCard(tokens = tokens)
                            !uiState.isEligible -> ReviewIneligibleCard(uiState = uiState)
                            !uiState.isTimeValid -> ReviewLockedCard(uiState = uiState)
                            else -> ReviewInputCard(
                                uiState = uiState,
                                onRatingChanged = onRatingChanged,
                                onCommentChanged = onCommentChanged, onTag = onTag,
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 12.dp),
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

            Spacer(modifier = Modifier.height(2.dp))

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

                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(tokens.committeeGoldBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "Rating star",
                        tint = RatingStarGold,
                        modifier = Modifier.size(26.dp)
                    )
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

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = tokens.dividerHairline)
    }
}

@Composable
fun ReviewEligibilityLoadingCard(
    tokens: HostelPaletteTokens = LocalHostelTokens.current
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = BentoCardShape,
        color = tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.52f else 0.72f)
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
        color = tokens.warningBg.copy(alpha = if (tokens.isDark) 0.45f else 0.72f)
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
        color = tokens.warningBg.copy(alpha = if (tokens.isDark) 0.45f else 0.72f)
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
    onTag: (String) -> Unit = {},
    onSubmit: () -> Unit,
    tokens: HostelPaletteTokens = LocalHostelTokens.current
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = BentoCardShape,
        color = tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.52f else 0.72f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            if (uiState.submitSuccess) HostelIllustration(R.drawable.success_review, 96.dp)
            Text(
                text = if (uiState.hasReviewed) "Review submitted ✓" else "How was your meal?",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = tokens.subtitleInk
            )

            if (!uiState.hasReviewed) RatingExpression(uiState.rating)
            val ratingView = androidx.compose.ui.platform.LocalView.current
            val rate = androidx.compose.runtime.rememberUpdatedState(onRatingChanged)
            if (!uiState.hasReviewed || uiState.rating > 0) Row(
                modifier = Modifier.widthIn(max = 280.dp).fillMaxWidth()
                    .pointerInput(uiState.hasReviewed, uiState.isLoading) {
                        if (uiState.hasReviewed || uiState.isLoading) return@pointerInput
                        var last = 0
                        detectHorizontalDragGestures(onDragStart = { last = 0 }) { change, _ ->
                            val star = (change.position.x * 5 / size.width).toInt().coerceIn(0, 4) + 1
                            if (last != star) {
                                last = star
                                com.barath.gceshostel.ui.theme.Haptics.clockTick(ratingView)
                                rate.value(star)
                            }
                        }
                    },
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
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .graphicsLayer {
                                val s = starScaleState.value
                                scaleX = s
                                scaleY = s
                            }
                            .clip(CircleShape)
                            .testTag("review_star_$i")
                            .clickable(enabled = !uiState.hasReviewed && !uiState.isLoading) {
                                com.barath.gceshostel.ui.theme.Haptics.clockTick(ratingView)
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
                    shape = PillChipShape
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
                        text = when (uiState.rating) {
                            1, 2 -> "What could improve?"
                            3 -> "How could it be better?"
                            else -> "What did you like?"
                        },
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
                            val isSelected = chipText in uiState.tags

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
                                    com.barath.gceshostel.ui.theme.Haptics.clockTick(view)
                                    onTag(chipText)
                                },
                                shape = PillChipShape,
                                color = pillBgColor,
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
                        color = tokens.tonalWellFill.copy(alpha = 0.65f),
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
                        text = "${uiState.feedback().length} / 150",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.feedback().length >= 150) tokens.warningInk else tokens.subtitleInk
                    )
                }
            } else if (uiState.comment.isNotBlank()) {
                Surface(
                    shape = TonalInputShape,
                    color = tokens.tonalWellFill.copy(alpha = 0.65f),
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

@Composable
private fun RatingExpression(rating: Int) {
    val colors = LocalHostelTokens.current
    val smile by animateFloatAsState(
        targetValue = if (rating == 0) 0f else (rating - 3) / 2f,
        animationSpec = if (com.barath.gceshostel.ui.theme.rememberReducedMotion())
            androidx.compose.animation.core.snap() else spring(stiffness = Spring.StiffnessMedium),
        label = "Review expression"
    )
    androidx.compose.foundation.Canvas(Modifier.size(68.dp)) {
        val r = size.minDimension / 2f
        val ink = colors.onBrandContainerActive
        drawCircle(colors.brandContainerActive)
        for (side in listOf(-1, 1)) {
            drawCircle(ink, r * .085f, center + Offset(side * r * .33f, -r * .2f))
        }
        val mouth = androidx.compose.ui.graphics.Path().apply {
            moveTo(r * .61f, r * 1.32f - smile * r * .14f)
            quadraticBezierTo(r, r * 1.32f + smile * r * .42f, r * 1.39f, r * 1.32f - smile * r * .14f)
        }
        drawPath(mouth, ink, style = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
    }
}
