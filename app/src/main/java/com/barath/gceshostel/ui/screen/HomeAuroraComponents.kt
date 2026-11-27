package com.barath.gceshostel.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.DinnerDining
import androidx.compose.material.icons.filled.FreeBreakfast
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LunchDining
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.barath.common.data.Student
import com.barath.common.data.User
import com.barath.common.dto.DailyReviewStats
import com.barath.gceshostel.R
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.theme.DisplayFontFamily
import com.barath.gceshostel.ui.theme.Haptics
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.MotionTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.theme.rememberReducedMotion
import java.util.Calendar
import java.util.TimeZone

private data class HomeMealAccordionItem(
    val title: String,
    val key: String,
    val timeWindow: String,
    val openMinute: Int,
    val icon: ImageVector,
    val rating: Float
)

@Composable
internal fun rememberAuroraRimBrush(
    tokens: HostelPaletteTokens,
    leadAccent: Color = tokens.brandPrimary
): Brush = remember(tokens, leadAccent) {
    Brush.linearGradient(
        colors = listOf(
            leadAccent.copy(alpha = if (tokens.isDark) 0.65f else 0.44f),
            tokens.cardBorder.copy(alpha = if (tokens.isDark) 0.34f else 0.52f),
            tokens.committeeGoldBorder.copy(alpha = if (tokens.isDark) 0.42f else 0.36f)
        )
    )
}

@Composable
fun AuroraAccordionMenuHeroCard(
    user: User,
    stats: DailyReviewStats?,
    isLoading: Boolean,
    onNav: (List<String>) -> Unit,
    onShowToast: (String) -> Unit,
    mealEligibility: Map<String, Boolean>,
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier,
    todayDishes: Map<String, String> = emptyMap(),
    statsError: String? = null,
    onRetryStats: () -> Unit = {}
) {
    val view = LocalView.current
    val breakfastRating = stats?.breakfastStats?.averageRating?.toFloat() ?: 0f
    val lunchRating = stats?.lunchStats?.averageRating?.toFloat() ?: 0f
    val dinnerRating = stats?.dinnerStats?.averageRating?.toFloat() ?: 0f

    val meals = remember(breakfastRating, lunchRating, dinnerRating) {
        listOf(
            HomeMealAccordionItem(
                title = "Breakfast",
                key = "BREAKFAST",
                timeWindow = "7:30 – 9:00 AM",
                openMinute = 7 * 60 + 30,
                icon = Icons.Default.FreeBreakfast,
                rating = breakfastRating
            ),
            HomeMealAccordionItem(
                title = "Lunch",
                key = "LUNCH",
                timeWindow = "12:30 – 2:00 PM",
                openMinute = 12 * 60 + 30,
                icon = Icons.Default.LunchDining,
                rating = lunchRating
            ),
            HomeMealAccordionItem(
                title = "Dinner",
                key = "DINNER",
                timeWindow = "7:30 – 9:00 PM",
                openMinute = 19 * 60 + 30,
                icon = Icons.Default.DinnerDining,
                rating = dinnerRating
            )
        )
    }

    val currentMinutes = remember {
        Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
            .let { cal -> cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE) }
    }
    val activeMealKey = remember(currentMinutes) {
        when {
            currentMinutes < 9 * 60 + 30 -> "BREAKFAST"
            currentMinutes < 14 * 60 + 30 -> "LUNCH"
            else -> "DINNER"
        }
    }

    val isUserAtHome = user is Student && !user.attendance
    val hasReviewPermission = user.permission.reviewCap.canPost
    val canViewMenu = user.permission.menuPermission.canView
    val auroraBorder = rememberAuroraRimBrush(tokens = tokens)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(ShapeHeroCard)
            .background(tokens.cardSurface)
            .border(1.dp, auroraBorder, ShapeHeroCard)
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.todays_meals),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = tokens.headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = tokens.brandPrimary
                        )
                    } else if (statsError != null) {
                        Surface(
                            onClick = {
                                Haptics.clockTick(view)
                                onRetryStats()
                            },
                            shape = ShapePill,
                            color = tokens.errorSoftBg,
                            modifier = Modifier.testTag("home_stats_retry_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Retry ratings",
                                    tint = tokens.errorSoftInk,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Retry",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = tokens.errorSoftInk,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (canViewMenu) {
                        Text(
                            text = stringResource(R.string.full_menu_arrow),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = tokens.brandPrimary,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(ShapePill)
                                .clickable(role = Role.Button) {
                                    Haptics.clockTick(view)
                                    onNav(listOf(Screen.Menu.route))
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("home_full_menu_button")
                        )
                    }
                }
            }

            meals.forEachIndexed { idx, meal ->
                val isTimeOpen = currentMinutes >= meal.openMinute
                val isEnrolled = mealEligibility[meal.key] ?: true
                val isOpen = isTimeOpen && hasReviewPermission && !isUserAtHome && isEnrolled
                val isActiveSlot = meal.key == activeMealKey
                val isNow = currentMinutes in meal.openMinute until (meal.openMinute + 120)
                val isUpcoming = currentMinutes < meal.openMinute
                val timingBadge = when {
                    isNow -> "Now"
                    isUpcoming -> "Next"
                    else -> null
                }

                val (mealBadgeBg, mealBadgeInk) = when (meal.key) {
                    "BREAKFAST" -> tokens.committeeGoldBg to tokens.committeeGoldInk
                    "LUNCH" -> tokens.successBg to tokens.successInk
                    else -> tokens.brandContainerActive to tokens.onBrandContainerActive
                }

                val formattedRating = remember(meal.rating) {
                    if (meal.rating > 0f) "%.1f ★".format(meal.rating) else ""
                }
                val dishPreview = todayDishes[meal.key]?.takeIf { it.isNotBlank() } ?: meal.timeWindow

                val onRateClick = remember(
                    meal.key,
                    isOpen,
                    isTimeOpen,
                    isUserAtHome,
                    isEnrolled,
                    onNav,
                    onShowToast
                ) {
                    {
                        if (isOpen) {
                            Haptics.clockTick(view)
                            onNav(listOf(Screen.AddReview.createRoute(meal.key)))
                        } else {
                            Haptics.reject(view)
                            val reason = when {
                                !isTimeOpen -> "${meal.title} review opens later today"
                                isUserAtHome -> "You are not registered for mess food today"
                                !isEnrolled -> "Not enrolled for ${meal.title}"
                                else -> "Review is currently unavailable"
                            }
                            onShowToast(reason)
                        }
                    }
                }

                if (isActiveSlot) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ShapeInnerSlot)
                            .background(tokens.tonalWellFill.copy(alpha = if (tokens.isDark) 0.55f else 0.45f))
                            .border(1.dp, mealBadgeInk.copy(alpha = 0.20f), ShapeInnerSlot)
                            .clickable(onClick = onRateClick)
                            .padding(12.dp)
                            .testTag("home_review_${meal.title.lowercase()}"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(mealBadgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = meal.icon,
                                    contentDescription = meal.title,
                                    tint = mealBadgeInk,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Text(
                                text = meal.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isEnrolled) tokens.headingInk else tokens.subtitleInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (timingBadge != null) {
                                Text(
                                    text = timingBadge,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = mealBadgeInk,
                                    modifier = Modifier
                                        .clip(ShapePill)
                                        .background(mealBadgeBg)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            if (isLoading) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 44.dp, height = 22.dp)
                                        .clip(ShapePill)
                                        .background(tokens.cardBorder)
                                )
                            } else if (formattedRating.isNotEmpty()) {
                                Text(
                                    text = formattedRating,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.committeeGoldInk,
                                    modifier = Modifier
                                        .clip(ShapePill)
                                        .background(tokens.committeeGoldBg)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = dishPreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.bodyInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isOpen) {
                                Surface(
                                    onClick = onRateClick,
                                    shape = ShapePill,
                                    color = tokens.brandPrimary.copy(alpha = 0.12f),
                                    contentColor = tokens.brandPrimary,
                                    modifier = Modifier.testTag("home_rate_${meal.title.lowercase()}")
                                ) {
                                    Text(
                                        text = stringResource(R.string.rate_action),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            } else {
                                val lockedLabel = when {
                                    isUserAtHome -> "Away"
                                    !isEnrolled -> "Not enrolled"
                                    else -> null
                                }
                                if (lockedLabel != null) {
                                    Text(
                                        text = lockedLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = tokens.lockedChipInk,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clip(ShapePill)
                                            .background(tokens.lockedChipBg)
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ShapeInnerSlot)
                            .clickable(onClick = onRateClick)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("home_review_${meal.title.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(mealBadgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = meal.icon,
                                contentDescription = meal.title,
                                tint = mealBadgeInk,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = meal.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isEnrolled) tokens.headingInk else tokens.subtitleInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = dishPreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.subtitleInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isLoading) {
                            Box(
                                modifier = Modifier
                                    .size(width = 44.dp, height = 22.dp)
                                    .clip(ShapePill)
                                    .background(tokens.cardBorder)
                            )
                        } else if (formattedRating.isNotEmpty()) {
                            Text(
                                text = formattedRating,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = tokens.committeeGoldInk,
                                modifier = Modifier
                                    .clip(ShapePill)
                                    .background(tokens.committeeGoldBg)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (isOpen) {
                            Surface(
                                onClick = onRateClick,
                                shape = ShapePill,
                                color = tokens.brandPrimary.copy(alpha = 0.12f),
                                contentColor = tokens.brandPrimary,
                                modifier = Modifier.testTag("home_rate_${meal.title.lowercase()}")
                            ) {
                                Text(
                                    text = stringResource(R.string.rate_action),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                if (idx < meals.lastIndex && !isActiveSlot && meals[idx + 1].key != activeMealKey) {
                    HorizontalDivider(
                        color = tokens.dividerHairline.copy(alpha = 0.45f),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ChromaticAuroraBentoTile(
    item: DashboardItem,
    tokens: HostelPaletteTokens,
    onClick: () -> Unit,
    isFullWidth: Boolean = false,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = rememberReducedMotion()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.97f else 1f,
        animationSpec = if (reducedMotion) snap() else MotionTokens.springStiff(),
        label = "ChromaticTileScale"
    )

    val tileTag = remember(item.label) {
        "home_action_${item.label.lowercase().replace(' ', '_')}"
    }

    val resolvedHaloBg = item.containerColor().let {
        if (it != Color.Unspecified) it else tokens.tonalWellFill
    }
    val resolvedIconTint = item.iconTint().let {
        if (it != Color.Unspecified) it else tokens.brandPrimary
    }
    val resolvedRimAccent = item.rimAccent().let {
        if (it != Color.Unspecified) it else resolvedIconTint
    }
    val borderBrush = rememberAuroraRimBrush(tokens = tokens, leadAccent = resolvedRimAccent)
    val surfaceColor = tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.88f else 0.97f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (isFullWidth) 68.dp else 96.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(ShapeBentoTile)
            .background(surfaceColor)
            .border(1.dp, borderBrush, ShapeBentoTile)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick
            )
            .testTag(tileTag)
    ) {
        if (item.icon != null) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = resolvedIconTint.copy(alpha = if (tokens.isDark) 0.06f else 0.11f),
                modifier = Modifier
                    .size(if (isFullWidth) 56.dp else 68.dp)
                    .align(if (isFullWidth) Alignment.CenterEnd else Alignment.BottomEnd)
                    .offset(
                        x = if (isFullWidth) (-40).dp else 12.dp,
                        y = if (isFullWidth) 4.dp else 12.dp
                    )
                    .rotate(-14f)
            )
        }

        if (isFullWidth) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 68.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(ShapeInnerSlot)
                        .background(resolvedHaloBg),
                    contentAlignment = Alignment.Center
                ) {
                    if (item.icon != null) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = resolvedIconTint,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Text(
                    text = item.label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = tokens.headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = tokens.subtitleInk.copy(alpha = 0.8f),
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 96.dp)
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(ShapeInnerSlot)
                            .background(resolvedHaloBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (item.icon != null) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = resolvedIconTint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = tokens.subtitleInk.copy(alpha = 0.75f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = item.label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = tokens.headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
