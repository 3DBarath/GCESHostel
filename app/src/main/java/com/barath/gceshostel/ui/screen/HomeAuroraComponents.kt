package com.barath.gceshostel.ui.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.barath.gceshostel.ui.components.MealIllustration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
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
import com.barath.gceshostel.ui.screen.menu.parseMenuText
import com.barath.gceshostel.ui.theme.Haptics
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.MotionTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.theme.rememberReducedMotion

internal fun defaultMealIndex(currentMinutes: Int): Int = when {
    currentMinutes < 9 * 60 + 30 -> 0
    currentMinutes < 14 * 60 + 30 -> 1
    else -> 2
}

private data class HomeMeal(
    val title: String,
    val key: String,
    val timeWindow: String,
    val openMinute: Int,
    val rating: Float
)

@Composable
internal fun ScenicMealHeader(
    showServices: Boolean,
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
            HomeMeal(
                title = "Breakfast",
                key = "BREAKFAST",
                timeWindow = "7:30 – 9:00 AM",
                openMinute = 7 * 60 + 30,
                rating = breakfastRating
            ),
            HomeMeal(
                title = "Lunch",
                key = "LUNCH",
                timeWindow = "12:30 – 2:00 PM",
                openMinute = 12 * 60 + 30,
                rating = lunchRating
            ),
            HomeMeal(
                title = "Dinner",
                key = "DINNER",
                timeWindow = "7:30 – 9:00 PM",
                openMinute = 19 * 60 + 30,
                rating = dinnerRating
            )
        )
    }

    val currentMinutes = rememberCampusMinute()
    val activeIndex = defaultMealIndex(currentMinutes)
    var selected by rememberSaveable(activeIndex) { mutableIntStateOf(activeIndex) }
    val meal = meals[selected]
    val isUserAtHome = user is Student && !user.attendance
    val canViewMenu = user.permission.menuPermission.canView
    val isTimeOpen = currentMinutes >= meal.openMinute
    val isEnrolled = mealEligibility[meal.key] ?: true
    val isOpen = isTimeOpen && user.permission.reviewCap.canPost && !isUserAtHome && isEnrolled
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

    Column(modifier.fillMaxWidth()) {
        Box {
            HomeSky(currentMinutes, tokens, Modifier.matchParentSize())
            Column(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                HomeExpressiveHeader(
                    hour = currentMinutes / 60,
                    user = user,
                    tokens = tokens,
                    onProfileClick = {
                        Haptics.clockTick(view)
                        onNav(listOf(Screen.Profile.route))
                    }
                )
                Spacer(Modifier.height(94.dp))
            }
        }
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    if (tokens.isDark) lerp(tokens.cardSurface, tokens.brandPrimary, .10f)
                    else tokens.cardSurface
                )
                .padding(vertical = 6.dp)
        ) {
            Row(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 4.dp)) {
                meals.forEachIndexed { index, option ->
                    val chosen = index == selected
                    Column(
                        Modifier.weight(1f)
                            .clip(ShapePill)
                            .background(if (chosen) tokens.brandPrimary else Color.Transparent)
                            .selectable(chosen, role = Role.Tab) {
                                if (!chosen) Haptics.clockTick(view)
                                selected = index
                            }.defaultMinSize(minHeight = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            option.title, modifier = Modifier.padding(vertical = 12.dp),
                            color = if (chosen) tokens.onBrandPrimary else tokens.subtitleInk,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().clickable(onClick = onRateClick)
                    .testTag("home_review_${meal.title.lowercase()}")
            ) {
                Row(
                    Modifier.fillMaxWidth().height(148.dp).padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val dishes = todayDishes[meal.key]?.takeIf { it.isNotBlank() }
                    Column(
                        Modifier.weight(1f).padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            parseMenuText(dishes ?: "Menu unavailable"),
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.headingInk,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (meal.rating > 0f && !isLoading) {
                            Text(
                                "★ %.1f".format(meal.rating),
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.headingInk,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            meal.timeWindow,
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.subtitleInk,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        if (dishes != null && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.15f) {
                            MealIllustration(meal.key, 76.dp)
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    if (isOpen) {
                        androidx.compose.material3.Button(
                            onClick = onRateClick,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("home_rate_${meal.title.lowercase()}")
                        ) { Text("Rate ${meal.title.lowercase()}") }
                    } else if (isUserAtHome || !isEnrolled) {
                        Text(if (isUserAtHome) "Away" else "Not enrolled", color = tokens.subtitleInk)
                    } else if (!isTimeOpen && user.permission.reviewCap.canPost) {
                        val opening = listOf("7:30 AM", "12:30 PM", "7:30 PM")[selected]
                        Text("Reviews open at $opening", color = tokens.subtitleInk)
                    }
                }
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
                            .clip(ShapePill)
                            .clickable(role = Role.Button) {
                                Haptics.clockTick(view)
                                onNav(listOf(Screen.Menu.route))
                            }
                            .padding(horizontal = 10.dp, vertical = 16.dp)
                            .testTag("home_full_menu_button")
                    )
                }
            }
        }
        if (showServices) {
            Text("Services", color = tokens.headingInk, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 20.dp, top = 8.dp))
        }
    }
}

@Composable
fun HomeServiceTile(
    item: DashboardItem,
    tokens: HostelPaletteTokens,
    onClick: () -> Unit,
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
    val surfaceColor = tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.88f else 0.97f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 80.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(ShapeBentoTile)
            .background(surfaceColor)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick
            )
            .testTag(tileTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item.icon?.let { icon ->
                Box(
                    Modifier.size(36.dp).clip(ShapeInnerSlot).background(resolvedHaloBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = resolvedIconTint, modifier = Modifier.size(20.dp))
                }
            }
            Text(item.label, style = MaterialTheme.typography.titleMedium, color = tokens.headingInk)
        }
    }
}
