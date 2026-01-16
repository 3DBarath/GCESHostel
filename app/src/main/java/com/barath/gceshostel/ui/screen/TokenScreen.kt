package com.barath.gceshostel.ui.screen

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Egg
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.Student
import com.barath.gceshostel.ui.util.CircularProgressIndicatorX
import com.barath.gceshostel.ui.viewmodel.TokenUiState
import com.barath.gceshostel.ui.viewmodel.TokenViewModel

@Composable
fun TokenRoute(innerPadding: PaddingValues, onShowToast: (String) -> Unit) {
    val viewModel: TokenViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    if (uiState.user != null) {
        TokenScreen(
            innerPadding = innerPadding,
            uiState,
            onEggUpdate = { isEgg, isAlwaysEgg ->
                viewModel.onEggUpdate(isEgg, isAlwaysEgg) { message ->
                    onShowToast(message)
                }
            },
            onChickenUpdate = { isToken, isAlwaysToken ->
                viewModel.onChickenUpdate(isToken, isAlwaysToken) { message ->
                    onShowToast(message)
                }
            }
        )
    }
}

@Composable
fun TokenScreen(
    innerPadding: PaddingValues,
    uiState: TokenUiState,
    onEggUpdate: (isEgg: Boolean, isAlwaysEgg: Boolean) -> Unit,
    onChickenUpdate: (isChicken: Boolean, isAlwaysChicken: Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(innerPadding)
            .padding(16.dp)
    ) {
        Text(
            "Food Tokens",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        Column(
            Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (val student = uiState.user) {
                is Student -> {
                    FoodTile(
                        isTaken = student.is_egg,
                        modifier = Modifier.weight(1f),
                        isAlways = student.is_always_egg,
                        primaryColor = MaterialTheme.colorScheme.tertiary,
                        icon = Icons.Default.Egg,
                        label = "Egg",
                        isLoading = uiState.loadingIds.contains("egg"),
                        isAlwaysLoading = uiState.loadingIds.contains("eggAlways"),
                        onToggleTaken = { onEggUpdate(it, student.is_always_egg) },
                        onToggleAlways = { onEggUpdate(student.is_egg, it) }
                    )
                    FoodTile(
                        isTaken = student.is_chicken,
                        isAlways = student.is_always_chicken,
                        primaryColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Fastfood,
                        label = "Chicken",
                        onToggleTaken = { onChickenUpdate(it, student.is_always_chicken) },
                        onToggleAlways = { onChickenUpdate(student.is_chicken, it) },
                        isLoading = uiState.loadingIds.contains("chicken"),
                        isAlwaysLoading = uiState.loadingIds.contains("chickenAlways"),
                    )
                }

                else -> {}
            }
        }
    }
}

@Composable
fun FoodTile(
    isTaken: Boolean,
    isAlways: Boolean,
    primaryColor: Color,
    modifier: Modifier,
    icon: ImageVector,
    label: String,
    onToggleTaken: (Boolean) -> Unit,
    onToggleAlways: (Boolean) -> Unit,
    isLoading: Boolean,
    isAlwaysLoading: Boolean
) {
    val containerColor by animateColorAsState(
        if (isTaken) primaryColor.copy(0.15f) else MaterialTheme.colorScheme.surfaceContainerHigh
    )
    val contentColor by animateColorAsState(
        if (isTaken) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant
    )
    val borderColor by animateColorAsState(
        if (isTaken) primaryColor.copy(0.5f) else Color.Transparent
    )
    Card(
        modifier = modifier
            .aspectRatio(0.85f)
            .clip(RoundedCornerShape(24.dp))
            .border(2.dp, color = borderColor, shape = RoundedCornerShape(24.dp))
            .clickable(
                onClick = { onToggleTaken(!isTaken) },
                enabled = !isLoading
            ),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Box(Modifier.fillMaxSize()) {
            SubscriptionBadge(
                isAlways = isAlways,
                activeColor = primaryColor,
                modifier = Modifier
                    .align(alignment = Alignment.TopEnd)
                    .padding(12.dp),
                onToggleAlways = onToggleAlways,
                isLoading = isAlwaysLoading
            )
            Column(
                modifier = Modifier.align(alignment = Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isLoading) {
                    CircularProgressIndicatorX()
                } else {

                    Icon(
                        imageVector = icon,
                        contentDescription = "Food",
                        modifier = Modifier.size(48.dp),
                        tint = contentColor
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
                Text(
                    text = if (isTaken) "COUNTED" else "NO TOKEN",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor.copy(0.6f),
                    letterSpacing = 1.sp
                )
            }
        }
    }

}

@Composable
fun SubscriptionBadge(
    isAlways: Boolean,
    activeColor: Color,
    modifier: Modifier,
    onToggleAlways: (Boolean) -> Unit,
    isLoading: Boolean
) {
    val iconColor by animateColorAsState(
        if (isAlways) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(
            0.4f
        )
    )
    val bgColor by animateColorAsState(if (isAlways) activeColor else MaterialTheme.colorScheme.surface.copy(0.5f))

    Surface(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = !isLoading, onClick = { onToggleAlways(!isAlways) }),
        color = bgColor,
        shape = CircleShape
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isLoading) {
                CircularProgressIndicatorX()
            } else {

                Icon(Icons.Default.AllInclusive, contentDescription = "Sub", Modifier.size(32.dp), tint = iconColor)
            }
        }
    }
}

//@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
//@Preview
//@Composable
//fun prevew() {
////    SubscriptionBadge(isActive = true,Color.Blue,{})
//    Scaffold {
//        TokenScreen(
//            it,
//            uiState = TokenUiState(
//                user = Student(
//                    id = "1",
//                    name = "barath",
//                    dept = "TODO()",
//                    gender = Gender.MALE,
//                    year = 3,
//                    attendance = true,
//                    is_egg = true,
//                    is_always_egg = true,
//                    is_chicken = true,
//                    is_always_chicken = true,
//                    admin_level = AdminLevel.HEAD
//                )
//            ),
//            onEggUpdate = { isEgg, isAlwaysEgg -> },
//        ) { isChicken, isAlwaysChicken -> }
//    }
//}