package com.barath.gceshostel.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HistoryToggleOff
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AttendanceLevel
import com.barath.common.data.User
import com.barath.common.dto.DailyReviewStats
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.viewmodel.HomeViewModel

data class DashboardItem(
    val label: String,
    val icon: ImageVector?,
    val route: List<String>
)

@Composable
fun HomeRoute(
    onShowToast: (String) -> Unit,
    onNav: (routes: List<String>) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val stats by viewModel.reviewStats.collectAsStateWithLifecycle()
    user?.let { user -> HomeScreen(user = user, stats = stats, onNav = { onNav(it) }) }
}

@Composable
fun HomeScreen(user: User, stats: DailyReviewStats?, onNav: (List<String>) -> Unit) {
    val menuItems = remember(user) { getDashBoardItems(user = user) }
    LazyVerticalGrid(
        GridCells.Fixed(2),
        contentPadding = PaddingValues(
            top = 16.dp,
            bottom = 32.dp,
            start = 8.dp,
            end = 8.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(
                top = LocalInnerPadding.current.calculateTopPadding()
            )
    ) {
        item(span = { GridItemSpan(2) }) {
            AddReviewCard(stats, onNav)
        }
        itemsIndexed(menuItems) { index, item ->
            Box(
                modifier = Modifier.padding(
                    start = if (index % 2 == 0) 32.dp else 8.dp,
                    end = if (index % 2 == 0) 8.dp else 32.dp
                )
            ) {
                DashboardCard(item, onNav = onNav)
            }
        }
    }

}

@Composable
fun AddReviewCard(stats: DailyReviewStats?, onNav: (List<String>) -> Unit) {
    // If stats is null, default to 0.0 or show "No Data" (Here defaulting to 0.0 for cleaner UI startup)
    val breakfastRating = stats?.breakfastStats?.averageRating?.toFloat() ?: 0f
    val lunchRating = stats?.lunchStats?.averageRating?.toFloat() ?: 0f
    val dinnerRating = stats?.dinnerStats?.averageRating?.toFloat() ?: 0f

    val listReview = mapOf(
        Pair("Breakfast", breakfastRating),
        Pair("Lunch", lunchRating),
        Pair("Dinner", dinnerRating)
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(24.dp),
                clip = true,
                ambientColor = MaterialTheme.colorScheme.onBackground,
                spotColor = MaterialTheme.colorScheme.onBackground
            ),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.elevatedCardElevation(8.dp),
        border = BorderStroke(1.dp, color = MaterialTheme.colorScheme.tertiary)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(20.dp),
            Arrangement.SpaceAround,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Today's Average Food Review",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            for (i in listReview) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        i.key,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace
                    )
                    Review(i.value)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf("Breakfast", "Lunch", "Dinner").forEach { meal ->
                    OutlinedButton(
                        onClick = {
                            onNav(listOf(Screen.AddReview.createRoute(meal.uppercase())))
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary)
                    ) {
                        Text(
                            meal,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Review(value: Float) {
    Row {
        repeat(value.toInt()) {
            Icon(
                Icons.Default.Star, contentDescription = "", tint = Color(
                    red = 255,
                    green = 193,
                    blue = 7,
                    alpha = 255
                )
            )
        }
        var valu = value.toInt()
        while (valu < 5) {
            Icon(
                Icons.Default.Star, contentDescription = "", tint = Color(
                    red = 154,
                    green = 154,
                    blue = 151,
                    alpha = 255
                )
            )
            valu += 1
        }
    }
}


fun getDashBoardItems(user: User): List<DashboardItem> {
    val items = mutableListOf<DashboardItem>()

    if (user.permission.attendanceCap.canPost && user.permission.attendanceCap.viewLevel == AttendanceLevel.NONE) items.add(
        DashboardItem(
            "Attendance",
            Screen.Attendance.icon,
            listOf(Screen.Attendance.route)
        )
    ) else if (user.permission.attendanceCap.canPost && user.permission.attendanceCap.viewLevel == AttendanceLevel.FULL) {
        items.add(
            DashboardItem(
                "Attendance",
                Icons.Default.HistoryToggleOff,
                listOf(Screen.Attendance.route, Screen.ViewAttendance.route)
            )
        )
    }
    if (user.permission.countPermission.canEnter) {
        if (user.permission.countPermission.canView) {
            items.add(
                DashboardItem(
                    "DailyCount",
                    Icons.Default.Timeline,
                    listOf(Screen.Count.route, Screen.ViewCount.route)
                )
            )
        } else {
            items.add(DashboardItem("DailyCount", Icons.Default.Timeline, listOf(Screen.Count.route)))
        }
    }

    if (user.permission.menuPermission.canView) {
        if (user.permission.menuPermission.canEdit) {
            items.add(
                DashboardItem(
                    "Menu",
                    Icons.Default.RestaurantMenu,
                    listOf(Screen.Menu.route)
                )
            )
        } else {
            items.add(DashboardItem("Menu", Icons.Default.RestaurantMenu, listOf(Screen.Menu.route)))
        }
    }
    // TODO FUTURE RELEASE
//    if (user.permission.complaintCapabilities.sendLevel != ComplaintType.NONE || user.permission.complaintCapabilities.receiveLevel.isNotEmpty()) items.add(
//        DashboardItem("Complaint", Icons.Filled.Build, listOf(Screen.Complaint.route))
//    )
//    if (user.permission.announcementCapabilities.canSend || user.permission.announcementCapabilities.canReceive) items.add(
//        DashboardItem("Announcement", Icons.Default.RecordVoiceOver, listOf(Screen.Announcement.route))
//    )
//    if (user.permission.tokenCap.canPost) {
//        val routes = mutableListOf(Screen.Token.route)
//        if (user.permission.tokenCap.canView) {
//            routes.add(Screen.ViewToken.route)
//        }
//        items.add(
//            DashboardItem(
//                "Token",
//                Icons.Default.Egg,
//                routes.toList()
//            )
//        )
//
//    }
    return items
}

@Composable
fun DashboardCard(
    menuItem: DashboardItem,
    modifier: Modifier = Modifier,
    aspecRatio: Float = 1f,
    onNav: (List<String>) -> Unit
) {

    val scale = remember { Animatable(1f) }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspecRatio)
            .graphicsLayer(scaleX = scale.value, scaleY = scale.value)
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(24.dp),
                clip = true,
                ambientColor = MaterialTheme.colorScheme.onBackground,
                spotColor = MaterialTheme.colorScheme.onBackground
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        try {
                            scale.animateTo(0.8f, animationSpec = tween(100))
//                            awaitRelease()
                        } finally {
                            scale.animateTo(
                                1f, animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow
                                )
                            )
                        }
                    },
                    onTap = {
                        onNav(menuItem.route)
                    }
                )
            },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 8.dp
        ),
        border = BorderStroke(1.dp, color = MaterialTheme.colorScheme.tertiary)
    ) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            menuItem.icon?.let {
                Icon(
                    it,
                    menuItem.label,
                    Modifier.size(52.dp),
                    tint = MaterialTheme.colorScheme.tertiary
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = menuItem.label,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}
