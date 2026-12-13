package com.barath.gceshostel.ui.screen.daily_count

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill

private val SheetTopShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val MealPillShape = RoundedCornerShape(12.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyPlanDialog(
    initialPlan: WeeklyDietPlanRequest?,
    isLoading: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: (WeeklyDietPlanRequest) -> Unit
) {
    val tokens = LocalHostelTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var monBf by remember(initialPlan) { mutableStateOf(initialPlan?.mon_bf ?: false) }
    var monLn by remember(initialPlan) { mutableStateOf(initialPlan?.mon_ln ?: false) }
    var monDn by remember(initialPlan) { mutableStateOf(initialPlan?.mon_dn ?: false) }

    var tueBf by remember(initialPlan) { mutableStateOf(initialPlan?.tue_bf ?: false) }
    var tueLn by remember(initialPlan) { mutableStateOf(initialPlan?.tue_ln ?: false) }
    var tueDn by remember(initialPlan) { mutableStateOf(initialPlan?.tue_dn ?: false) }

    var wedBf by remember(initialPlan) { mutableStateOf(initialPlan?.wed_bf ?: false) }
    var wedLn by remember(initialPlan) { mutableStateOf(initialPlan?.wed_ln ?: false) }
    var wedDn by remember(initialPlan) { mutableStateOf(initialPlan?.wed_dn ?: false) }

    var thuBf by remember(initialPlan) { mutableStateOf(initialPlan?.thu_bf ?: false) }
    var thuLn by remember(initialPlan) { mutableStateOf(initialPlan?.thu_ln ?: false) }
    var thuDn by remember(initialPlan) { mutableStateOf(initialPlan?.thu_dn ?: false) }

    var friBf by remember(initialPlan) { mutableStateOf(initialPlan?.fri_bf ?: false) }
    var friLn by remember(initialPlan) { mutableStateOf(initialPlan?.fri_ln ?: false) }
    var friDn by remember(initialPlan) { mutableStateOf(initialPlan?.fri_dn ?: false) }

    var satBf by remember(initialPlan) { mutableStateOf(initialPlan?.sat_bf ?: false) }
    var satLn by remember(initialPlan) { mutableStateOf(initialPlan?.sat_ln ?: false) }
    var satDn by remember(initialPlan) { mutableStateOf(initialPlan?.sat_dn ?: false) }

    var sunBf by remember(initialPlan) { mutableStateOf(initialPlan?.sun_bf ?: false) }
    var sunLn by remember(initialPlan) { mutableStateOf(initialPlan?.sun_ln ?: false) }
    var sunDn by remember(initialPlan) { mutableStateOf(initialPlan?.sun_dn ?: false) }

    val activeMealCount = remember(
        monBf, monLn, monDn,
        tueBf, tueLn, tueDn,
        wedBf, wedLn, wedDn,
        thuBf, thuLn, thuDn,
        friBf, friLn, friDn,
        satBf, satLn, satDn,
        sunBf, sunLn, sunDn
    ) {
        listOf(
            monBf, monLn, monDn,
            tueBf, tueLn, tueDn,
            wedBf, wedLn, wedDn,
            thuBf, thuLn, thuDn,
            friBf, friLn, friDn,
            satBf, satLn, satDn,
            sunBf, sunLn, sunDn
        ).count { it }
    }

    val isChanged = remember(
        initialPlan,
        monBf, monLn, monDn,
        tueBf, tueLn, tueDn,
        wedBf, wedLn, wedDn,
        thuBf, thuLn, thuDn,
        friBf, friLn, friDn,
        satBf, satLn, satDn,
        sunBf, sunLn, sunDn
    ) {
        initialPlan == null ||
                monBf != initialPlan.mon_bf || monLn != initialPlan.mon_ln || monDn != initialPlan.mon_dn ||
                tueBf != initialPlan.tue_bf || tueLn != initialPlan.tue_ln || tueDn != initialPlan.tue_dn ||
                wedBf != initialPlan.wed_bf || wedLn != initialPlan.wed_ln || wedDn != initialPlan.wed_dn ||
                thuBf != initialPlan.thu_bf || thuLn != initialPlan.thu_ln || thuDn != initialPlan.thu_dn ||
                friBf != initialPlan.fri_bf || friLn != initialPlan.fri_ln || friDn != initialPlan.fri_dn ||
                satBf != initialPlan.sat_bf || satLn != initialPlan.sat_ln || satDn != initialPlan.sat_dn ||
                sunBf != initialPlan.sun_bf || sunLn != initialPlan.sun_ln || sunDn != initialPlan.sun_dn
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = SheetTopShape,
        containerColor = tokens.cardSurface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = tokens.subtitleInk.copy(alpha = 0.35f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(ShapeInnerSlot)
                        .background(tokens.tonalWellFill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.RestaurantMenu,
                        contentDescription = null,
                        tint = tokens.brandPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Weekly Diet Routine",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk
                    )
                    Text(
                        text = "Configure your recurring meal defaults",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                }

                Surface(
                    shape = ShapePill,
                    color = tokens.tonalWellFill,
                    border = BorderStroke(1.dp, tokens.cardBorder)
                ) {
                    Text(
                        text = "$activeMealCount/21",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.brandPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = ShapePill,
                    color = tokens.brandContainerActive,
                    border = BorderStroke(1.dp, tokens.brandPrimary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(ShapePill)
                        .testTag("weekly_plan_opt_in_all")
                        .clickable(role = Role.Button) {
                            monBf = true; monLn = true; monDn = true
                            tueBf = true; tueLn = true; tueDn = true
                            wedBf = true; wedLn = true; wedDn = true
                            thuBf = true; thuLn = true; thuDn = true
                            friBf = true; friLn = true; friDn = true
                            satBf = true; satLn = true; satDn = true
                            sunBf = true; sunLn = true; sunDn = true
                        }
                ) {
                    Text(
                        text = "Opt In All",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.onBrandContainerActive,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }

                Surface(
                    shape = ShapePill,
                    color = tokens.tonalWellFill,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(ShapePill)
                        .testTag("weekly_plan_clear_all")
                        .clickable(role = Role.Button) {
                            monBf = false; monLn = false; monDn = false
                            tueBf = false; tueLn = false; tueDn = false
                            wedBf = false; wedLn = false; wedDn = false
                            thuBf = false; thuLn = false; thuDn = false
                            friBf = false; friLn = false; friDn = false
                            satBf = false; satLn = false; satDn = false
                            sunBf = false; sunLn = false; sunDn = false
                        }
                ) {
                    Text(
                        text = "Clear All",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.subtitleInk,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DAY",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.subtitleInk,
                    modifier = Modifier.weight(1f),
                    letterSpacing = 0.8.sp
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("BF", "LN", "DN").forEach { meal ->
                        Text(
                            text = meal,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.subtitleInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(54.dp),
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    DayRow("Monday", "MON", monBf, monLn, monDn) { b, l, d ->
                        monBf = b; monLn = l; monDn = d
                    }
                }
                item {
                    DayRow("Tuesday", "TUE", tueBf, tueLn, tueDn) { b, l, d ->
                        tueBf = b; tueLn = l; tueDn = d
                    }
                }
                item {
                    DayRow("Wednesday", "WED", wedBf, wedLn, wedDn) { b, l, d ->
                        wedBf = b; wedLn = l; wedDn = d
                    }
                }
                item {
                    DayRow("Thursday", "THU", thuBf, thuLn, thuDn) { b, l, d ->
                        thuBf = b; thuLn = l; thuDn = d
                    }
                }
                item {
                    DayRow("Friday", "FRI", friBf, friLn, friDn) { b, l, d ->
                        friBf = b; friLn = l; friDn = d
                    }
                }
                item {
                    DayRow("Saturday", "SAT", satBf, satLn, satDn) { b, l, d ->
                        satBf = b; satLn = l; satDn = d
                    }
                }
                item {
                    DayRow("Sunday", "SUN", sunBf, sunLn, sunDn) { b, l, d ->
                        sunBf = b; sunLn = l; sunDn = d
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isLoading,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("weekly_plan_cancel_button"),
                    shape = ShapePill,
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = tokens.tonalWellFill,
                        contentColor = tokens.subtitleInk
                    )
                ) {
                    Text("Cancel", fontWeight = FontWeight.SemiBold)
                }

                LoadingButton(
                    onClick = {
                        onSubmit(
                            WeeklyDietPlanRequest(
                                userId = initialPlan?.userId ?: "",
                                mon_bf = monBf, mon_ln = monLn, mon_dn = monDn,
                                tue_bf = tueBf, tue_ln = tueLn, tue_dn = tueDn,
                                wed_bf = wedBf, wed_ln = wedLn, wed_dn = wedDn,
                                thu_bf = thuBf, thu_ln = thuLn, thu_dn = thuDn,
                                fri_bf = friBf, fri_ln = friLn, fri_dn = friDn,
                                sat_bf = satBf, sat_ln = satLn, sat_dn = satDn,
                                sun_bf = sunBf, sun_ln = sunLn, sun_dn = sunDn
                            )
                        )
                    },
                    loading = isLoading,
                    enabled = isChanged,
                    modifier = Modifier
                        .weight(1.5f)
                        .height(48.dp)
                        .testTag("weekly_plan_save_button"),
                    shape = ShapePill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.brandPrimary,
                        contentColor = tokens.onBrandPrimary
                    )
                ) {
                    Text("Save Routine", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun DayRow(
    dayName: String,
    dayCode: String,
    bf: Boolean,
    ln: Boolean,
    dn: Boolean,
    onChange: (Boolean, Boolean, Boolean) -> Unit
) {
    val tokens = LocalHostelTokens.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeInnerSlot,
        color = tokens.canvasBg,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
                Text(
                    text = dayCode,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.subtitleInk,
                    letterSpacing = 0.8.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TactileMealPill(
                    label = "BF",
                    isActive = bf,
                    tag = "pill_${dayCode.lowercase()}_bf",
                    onClick = { onChange(!bf, ln, dn) }
                )
                TactileMealPill(
                    label = "LN",
                    isActive = ln,
                    tag = "pill_${dayCode.lowercase()}_ln",
                    onClick = { onChange(bf, !ln, dn) }
                )
                TactileMealPill(
                    label = "DN",
                    isActive = dn,
                    tag = "pill_${dayCode.lowercase()}_dn",
                    onClick = { onChange(bf, ln, !dn) }
                )
            }
        }
    }
}

@Composable
private fun TactileMealPill(
    label: String,
    isActive: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val tokens = LocalHostelTokens.current

    val pillBgColor by animateColorAsState(
        targetValue = if (isActive) tokens.brandContainerActive else tokens.tonalWellFill,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pillBgColor"
    )

    val pillInkColor by animateColorAsState(
        targetValue = if (isActive) tokens.onBrandContainerActive else tokens.subtitleInk,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pillInkColor"
    )

    val view = androidx.compose.ui.platform.LocalView.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .width(54.dp)
            .defaultMinSize(minHeight = 48.dp)
            .clip(MealPillShape)
            .background(pillBgColor)
            .testTag(tag)
            .semantics {
                val mealName = when (label) {
                    "BF" -> "Breakfast"
                    "LN" -> "Lunch"
                    else -> "Dinner"
                }
                contentDescription = tag.substringAfter("pill_").substringBefore("_") + " " + mealName
                stateDescription = if (isActive) "Selected" else "Not selected"
            }
            .clickable(role = Role.Checkbox, onClick = {
                com.barath.gceshostel.ui.theme.Haptics.toggle(view, !isActive)
                onClick()
            }),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (isActive) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = pillInkColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                color = pillInkColor
            )
        }
    }
}

@Preview(name = "Weekly Routine Day Row Light", showBackground = true)
@Preview(
    name = "Weekly Routine Day Row Dark", showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun DayRowPreview() {
    GCESHostelTheme {
        Box(
            modifier = Modifier
                .background(LocalHostelTokens.current.cardSurface)
                .padding(16.dp)
        ) {
            DayRow(
                dayName = "Monday",
                dayCode = "MON",
                bf = true,
                ln = true,
                dn = false,
                onChange = { _, _, _ -> }
            )
        }
    }
}
