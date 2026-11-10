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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.ReviewSummary
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens

// =========================================================================
// 1. GEOMETRY & SEMANTIC DESIGN TOKENS
// =========================================================================

/**
 * Reusable pre-allocated shape instances avoiding per-composition allocation.
 * - BentoCardShape: 28dp sculpted Bento container shape.
 * - TonalInputShape: 18dp borderless tonal well input shape.
 * - PillChipShape: 100dp pill capsule for chips and buttons.
 * - MedallionShape: 20dp smooth squircle for status icon halos.
 */
private val BentoCardShape = RoundedCornerShape(28.dp)
private val TonalInputShape = RoundedCornerShape(18.dp)
private val PillChipShape = RoundedCornerShape(100.dp)
private val MedallionShape = RoundedCornerShape(20.dp)
private val DecorativeSquircleShape = RoundedCornerShape(28.dp)

// Rating and Warm Advisory Semantic Color Tokens
private val RatingStarGold = Color(0xFFF59E0B)
private val RatingStarGoldHalo = Color(0xFFFEF3C7)
private val LockedBg = Color(0xFFFEF3C7)
private val LockedInk = Color(0xFFB45309)
private val LockedHalo = Color(0xFFFDE68A)

/**
 * 12-lobed M3 scalloped cookie polygon definition.
 * Pre-constructed with 12 vertices and 0.82f inner radius for soft organic curves.
 */
private val ScallopedCookiePolygon = RoundedPolygon.star(
    numVerticesPerRadius = 12,
    innerRadius = 0.82f,
    rounding = CornerRounding(radius = 0.45f)
)

// =========================================================================
// 2. ENTRY POINT / ROUTE
// =========================================================================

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

// Preset contextual quick comment pills for each rating tier
private val presetComments = mapOf(
    1 to listOf("Terrible", "Salty", "Bad Quality", "Inedible", "Too Spicy", "Undercooked"),
    2 to listOf("Below Average", "Needs Improvement", "Not Fresh", "Bland", "Could Be Better", "Disappointing"),
    3 to listOf("Average", "Okay", "Acceptable", "Decent", "Fine", "Nothing Special"),
    4 to listOf("Good", "Tasty", "Well Prepared", "Satisfying", "Nice", "Enjoyable"),
    5 to listOf("Excellent", "Delicious", "Perfect", "Amazing", "Best Ever", "Outstanding")
)

// =========================================================================
// 3. MAIN SCREEN COMPOSABLE
// =========================================================================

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
    // Exact theme hook: Access centralized palette tokens
    val tokens = LocalHostelTokens.current
    val isExpanded = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

    Scaffold(
        topBar = NavBackTopBar("Review $mealTime", onNavBack = LocalOnBack.current),
        containerColor = tokens.canvasBg
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Taste Anchor 1: Google Material 3 Expressive Daylight organic backdrop halos
            ExpressiveDaylightBackdrop(
                tokens = tokens,
                modifier = Modifier.fillMaxSize()
            )

            if (isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        CommunityRatingCard(uiState = uiState, tokens = tokens)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1.2f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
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

// =========================================================================
// 4. DAYLIGHT BACKDROP COMPONENT
// =========================================================================

/**
 * Expressive Daylight Backdrop.
 * Caches the 12-lobed M3 scalloped cookie path across recompositions so text entry
 * or animated chip toggling never recomputes vector geometry.
 */
@Composable
private fun ExpressiveDaylightBackdrop(
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    val rawPolygonPath = remember { ScallopedCookiePolygon.toPath().asComposePath() }

    Box(modifier = modifier) {
        // Scalloped cookie on top-left in BlobPrimary
        Canvas(
            modifier = Modifier
                .size(260.dp)
                .offset(x = (-50).dp, y = (-30).dp)
                .graphicsLayer { clip = false }
        ) {
            val sizePx = size.minDimension * 1.25f
            val left = size.width / 2f - sizePx / 2f
            val top = size.height / 2f - sizePx / 2f

            val matrix = Matrix().apply {
                translate(left, top)
                scale(sizePx, sizePx)
            }
            val finalPath = Path().apply {
                addPath(rawPolygonPath)
                transform(matrix)
            }
            drawPath(path = finalPath, color = tokens.blobAccentPrimary.copy(alpha = 0.9f), style = Fill)
        }

        // Tilted squircle on top-right in BlobSecondary
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 42.dp, y = 28.dp)
                .size(170.dp)
                .rotate(-14f)
                .clip(DecorativeSquircleShape)
                .background(tokens.blobAccentSecondary.copy(alpha = 0.8f))
        )
    }
}

// =========================================================================
// 5. BENTO SCORECARD & ADVISORY CARDS
// =========================================================================

/**
 * Community Rating Bento Scorecard:
 * - 28dp Bento card with pure white surface and soft ambient shadow (zero 1dp wireframe borders).
 * - Saturated RatingStarGold iconography with subtle gold halo.
 */
@Composable
fun CommunityRatingCard(
    uiState: ReviewUiState,
    tokens: HostelPaletteTokens = LocalHostelTokens.current
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = BentoCardShape,
                ambientColor = tokens.headingInk.copy(alpha = 0.05f),
                spotColor = tokens.headingInk.copy(alpha = 0.08f)
            ),
        shape = BentoCardShape,
        color = tokens.cardSurface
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
                    text = "COMMUNITY RATING",
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    color = tokens.subtitleInk
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = String.format("%.1f", uiState.stats.averageRating),
                        style = TextStyle(
                            fontSize = 44.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 48.sp
                        ),
                        color = tokens.headingInk
                    )

                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(RatingStarGoldHalo),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Rating star",
                            tint = RatingStarGold,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Text(
                    text = "${uiState.stats.totalReviews} student reviews logged",
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = tokens.subtitleInk.copy(alpha = 0.85f)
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
                    text = "No ratings recorded yet.\nBe the first to rate!",
                    style = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 20.sp
                    ),
                    textAlign = TextAlign.Center,
                    color = tokens.subtitleInk
                )
            }
        }
    }
}

/**
 * Review Eligibility Loading Card in soft tonal surface.
 */
@Composable
fun ReviewEligibilityLoadingCard(
    tokens: HostelPaletteTokens = LocalHostelTokens.current
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 4.dp, shape = BentoCardShape, ambientColor = tokens.headingInk.copy(alpha = 0.04f)),
        shape = BentoCardShape,
        color = tokens.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(36.dp),
                color = tokens.brandPrimary,
                strokeWidth = 3.dp
            )
            Text(
                text = "Verifying review window & eligibility...",
                style = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = tokens.subtitleInk
            )
        }
    }
}

/**
 * Soft Advisory Card: Review Locked (Constraint: Zero harsh red errorContainer).
 * Uses warm sunset pastel tokens (LockedBg, LockedInk, LockedHalo) with 20dp soft lock medallion.
 */
@Composable
fun ReviewLockedCard(uiState: ReviewUiState) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = BentoCardShape, ambientColor = LockedInk.copy(alpha = 0.06f)),
        shape = BentoCardShape,
        color = LockedBg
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
                    .background(LockedHalo),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Review Window Locked",
                    tint = LockedInk,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = "Review Window Closed",
                style = TextStyle(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = LockedInk
            )

            Text(
                text = uiState.timeError ?: "Meal review window opens only during scheduled dining hours.",
                style = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 20.sp
                ),
                textAlign = TextAlign.Center,
                color = LockedInk.copy(alpha = 0.85f)
            )
        }
    }
}

/**
 * Soft Advisory Card: Review Ineligible (Student did not opt for this meal).
 */
@Composable
fun ReviewIneligibleCard(uiState: ReviewUiState) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = BentoCardShape, ambientColor = LockedInk.copy(alpha = 0.06f)),
        shape = BentoCardShape,
        color = LockedBg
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
                    .background(LockedHalo),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Restricted",
                    tint = LockedInk,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = "Review Restricted",
                style = TextStyle(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = LockedInk
            )

            Text(
                text = uiState.eligibilityError ?: "You haven't opted for this meal today.",
                style = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 20.sp
                ),
                textAlign = TextAlign.Center,
                color = LockedInk.copy(alpha = 0.85f)
            )
        }
    }
}

// =========================================================================
// 6. UNIFIED REVIEW BENTO SANCTUARY (Input & Interaction)
// =========================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviewInputCard(
    uiState: ReviewUiState,
    onRatingChanged: (Int) -> Unit,
    onCommentChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    tokens: HostelPaletteTokens = LocalHostelTokens.current
) {
    // Taste Anchor 2 & 3: Unified 28dp Bento card with pure white surface & zero wireframe borders
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = BentoCardShape,
                ambientColor = tokens.headingInk.copy(alpha = 0.05f),
                spotColor = tokens.headingInk.copy(alpha = 0.08f)
            ),
        shape = BentoCardShape,
        color = tokens.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header Title
            Text(
                text = if (uiState.hasReviewed) "YOUR SUBMITTED RATING" else "RATE THIS MEAL",
                style = TextStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                ),
                color = tokens.subtitleInk
            )

            // Tactile Star Rating Stage: 1–5 stars with spring scale physics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 1..5) {
                    val isSelected = i <= uiState.rating

                    // Spring physics parameters: DampingRatioMediumBouncy and StiffnessLow for tactile pop
                    val starScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.14f else 1.0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "star_scale_$i"
                    )

                    val starTint by animateColorAsState(
                        targetValue = if (isSelected) RatingStarGold else tokens.subtitleInk.copy(alpha = 0.22f),
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "star_tint_$i"
                    )

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .graphicsLayer {
                                // Phase-deferred rendering: read animated float inside graphicsLayer to skip layout
                                scaleX = starScale
                                scaleY = starScale
                            }
                            .clip(CircleShape)
                            .clickable(
                                enabled = !uiState.hasReviewed,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                onRatingChanged(i)
                            }
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Star $i",
                            tint = starTint,
                            modifier = Modifier.size(46.dp)
                        )
                    }
                }
            }

            // Inline Verbal Rating Indicator Pill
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
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = tokens.brandPrimary,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                    )
                }
            }

            // Spring-Loaded Quick Comment Pills (Only when rating is chosen & unreviewed)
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
                        text = "QUICK FEEDBACK",
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.0.sp
                        ),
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
                                targetValue = if (isSelected) tokens.brandPrimary else tokens.headingInk,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "pill_text_$chipText"
                            )

                            // 100dp borderless capsule chip
                            Box(
                                modifier = Modifier
                                    .clip(PillChipShape)
                                    .background(pillBgColor)
                                    .clickable {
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
                                        onCommentChanged(newComment)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = chipText,
                                    style = TextStyle(
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = pillTextColor
                                )
                            }
                        }
                    }
                }
            }

            // Borderless Tonal Comment Well (Zero 1dp wireframe borders, 18dp rounded TonalSurface)
            if (!uiState.hasReviewed && uiState.isTimeValid) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(TonalInputShape)
                            .background(tokens.tonalWellFill)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        if (uiState.comment.isEmpty()) {
                            Text(
                                text = "Share optional remarks (e.g., taste, hygiene)...",
                                style = TextStyle(
                                    fontSize = 14.sp,
                                    color = tokens.subtitleInk.copy(alpha = 0.6f)
                                )
                            )
                        }

                        BasicTextField(
                            value = uiState.comment,
                            onValueChange = {
                                if (it.length <= 150) {
                                    onCommentChanged(it)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3,
                            maxLines = 5,
                            textStyle = TextStyle(
                                fontSize = 14.sp,
                                color = tokens.headingInk,
                                lineHeight = 20.sp
                            ),
                            cursorBrush = SolidColor(tokens.brandPrimary)
                        )
                    }

                    Text(
                        text = "${uiState.comment.length} / 150",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = if (uiState.comment.length >= 150) LockedInk else tokens.subtitleInk.copy(alpha = 0.7f)
                    )
                }
            } else if (uiState.comment.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(TonalInputShape)
                        .background(tokens.tonalWellFill)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = uiState.comment,
                        style = TextStyle(
                            fontSize = 14.sp,
                            color = tokens.headingInk,
                            lineHeight = 20.sp
                        )
                    )
                }
            }

            // Saturated Primary CTA: 56dp height 100dp pill button with spring press-scale
            if (!uiState.hasReviewed && uiState.isTimeValid) {
                val isButtonEnabled = uiState.rating > 0 && !uiState.isLoading
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()

                val buttonPressScale by animateFloatAsState(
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
                    shape = PillChipShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.brandPrimary,
                        contentColor = Color.White,
                        disabledContainerColor = tokens.brandPrimary.copy(alpha = 0.35f),
                        disabledContentColor = Color.White.copy(alpha = 0.6f)
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .graphicsLayer {
                            scaleX = buttonPressScale
                            scaleY = buttonPressScale
                        }
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = if (uiState.rating > 0) "Submit Review" else "Select Rating to Submit",
                            style = TextStyle(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================
// 7. PREVIEW COMPOSABLES
// =========================================================================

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

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Preview(name = "Review - Blossom Palette (Girls)", showBackground = true)
@Composable
private fun ReviewScreenGirlsPreview() {
    GCESHostelTheme(darkTheme = false, isFemale = true) {
        ReviewScreen(
            mealTime = "DINNER",
            uiState = ReviewUiState(
                isCheckingEligibility = false,
                isEligible = true,
                isTimeValid = true,
                rating = 5,
                comment = "Delicious, Outstanding",
                stats = ReviewSummary(averageRating = 4.7, totalReviews = 94)
            ),
            onRatingChanged = {},
            onCommentChanged = {},
            onSubmit = {},
            windowSizeClass = WindowSizeClass.calculateFromSize(androidx.compose.ui.unit.DpSize(390.dp, 844.dp))
        )
    }
}
