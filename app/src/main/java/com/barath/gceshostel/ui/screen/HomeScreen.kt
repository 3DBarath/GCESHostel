package com.barath.gceshostel.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.*
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.viewmodel.HomeViewModel

data class DashboardItem(
    val label: String,
    val icon: ImageVector,
    val route: String
)

@Composable
fun HomeRoute(innerPadding: PaddingValues, onNav: (String) -> Unit, viewModel: HomeViewModel = hiltViewModel()) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    user?.let { HomeScreen(user = it, innerPadding = innerPadding, onNav = onNav) }
}

@Composable
fun HomeScreen(user: User, innerPadding: PaddingValues, onNav: (String) -> Unit) {
    val menuItems = remember(user) { getDashBoardItems(user = user) }
    Column(
        Modifier.padding(innerPadding)
    ) {
        AddReviewCard()

        LazyVerticalGrid(GridCells.Fixed(2)) {
            items(menuItems) {
                DashboardCard(it, onNav = onNav)
            }
        }

    }
}

@Composable
fun AddReviewCard() {
    val listReview = mapOf(
        Pair("Breakfast", 3.5f),
        Pair("Lunch", 1f),
        Pair("Dinner", 4.6f)

    )
    Card(
        modifier = Modifier
            .fillMaxHeight(0.25f)
            .fillMaxWidth()
            .padding(8.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(8.dp)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 16.dp),
            Arrangement.SpaceAround,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Today's Average Food Review", style = MaterialTheme.typography.titleMedium)
                Text("Add review", style = MaterialTheme.typography.labelMedium)
            }
            for (i in listReview) {
                Row(
                    Modifier.fillMaxWidth(),
                    Arrangement.SpaceBetween
                ) {
                    Text(i.key)
                    Review(i.value)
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

    if (user.permission.attendanceCap.canPost || user.permission.attendanceCap.viewLevel != AttendanceLevel.NONE) items.add(
        DashboardItem(
            "Attendance",
            Icons.Default.HistoryToggleOff,
            Screen.Attendance.route
        )
    )

    if (user.permission.complaintCapabilities.sendLevel != ComplaintType.NONE || user.permission.complaintCapabilities.receiveLevel.isNotEmpty()) items.add(
        DashboardItem("Complaint", Icons.Default.Build, Screen.Complaint.route)
    )
    if (user.permission.announcementCapabilities.canSend || user.permission.announcementCapabilities.canReceive) items.add(
        DashboardItem("Announcement", Icons.Default.RecordVoiceOver, Screen.Announcement.route)
    )
    if (user.permission.tokenCap.canPost || user.permission.tokenCap.canView) items.add(
        DashboardItem(
            "Token",
            Icons.Default.Egg,
            Screen.Token.route
        )
    )
    items.add(DashboardItem("Menu", Icons.Default.RestaurantMenu, Screen.Menu.route))
    return items
}

@Composable
fun DashboardCard(menuItem: DashboardItem, onNav: (String) -> Unit) {

    val scale = remember { Animatable(1f) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .aspectRatio(1f)
            .graphicsLayer(scaleX = scale.value, scaleY = scale.value)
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
            defaultElevation = 16.dp
        )
    ) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(menuItem.icon, menuItem.label, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.tertiary)
            Text(
                text = menuItem.label,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
@Preview
fun Prev() {
    GCESHostelTheme(darkTheme = true) {
        Scaffold {
            HomeScreen(
                Student(
                    "1", "Mani",
                    dept = "CSE",
                    year = 3,
                    gender = Gender.MALE,
                    attendance = true
                ), it, {}
            )
        }
    }
}

@Composable
@Preview
fun Prev2() {
    GCESHostelTheme(darkTheme = false) {
        Scaffold {
            HomeScreen(
                Staff(
                    "1", "Mani"
                ), it, {}
            )
        }
    }
}