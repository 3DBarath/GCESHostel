package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CatchingPokemon
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.domain.data.Staff
import com.barath.gceshostel.domain.data.User
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.viewmodel.HomeViewModel

data class DashboardItem(
    val label: String,
    val icon: ImageVector,
    val route: String
)

@Composable
fun HomeRoute(innerPadding: PaddingValues, viewModel: HomeViewModel = hiltViewModel()) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    user?.let { HomeScreen(user = it, innerPadding = innerPadding) }
}

@Composable
fun HomeScreen(user: User, innerPadding: PaddingValues) {
    Column(
        Modifier.padding(innerPadding)
    ) {
        AddReviewCard()

        LazyVerticalGrid(GridCells.Fixed(2)) {
            items(4) {
                DashboardCard()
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
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 8.dp, pressedElevation = (-8).dp)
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

@Composable
fun GetDashBoardItems(user: User): List<DashboardItem> {
    val items = mutableListOf<DashboardItem>()



    return items
}

@Composable
fun DashboardCard() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .padding(24.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 16.dp)
    ) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.CatchingPokemon, "Pokemon", Modifier.size(64.dp), tint = Color.Green)
            Text(
                "Label",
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
            HomeScreen(Staff("1", "Mani"), it)
        }
    }
}