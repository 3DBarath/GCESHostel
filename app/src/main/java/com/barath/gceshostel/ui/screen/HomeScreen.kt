package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.AndroidUiModes.UI_MODE_NIGHT_YES
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.domain.data.Staff
import com.barath.gceshostel.domain.data.Student
import com.barath.gceshostel.domain.data.User
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.viewmodel.HomeViewModel

@Composable
fun HomeRoute(viewModel: HomeViewModel = hiltViewModel()) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    user?.let { HomeScreen(user = it) }
}

@Composable
fun HomeScreen(user: User) {
    Scaffold(
        Modifier.background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            Modifier.padding(it)
        ) {
            AddReviewCard()

            Text("Name:" + user.name)
            when (user) {
                is Staff -> {
                    Text("A staff")
                }

                is Student -> {
                    Text("Gender" + user.gender)
                }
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
inline fun Review(value: Float) {
    Row {
        repeat(value.toInt()) {
            Icon(
                Icons.Default.Star, contentDescription = "", tint = androidx.compose.ui.graphics.Color(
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
                Icons.Default.Star, contentDescription = "", tint = androidx.compose.ui.graphics.Color(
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
@Preview
fun Prev() {
    GCESHostelTheme(darkTheme = true) {

        HomeScreen(Staff("1", "Mani"))
    }
}