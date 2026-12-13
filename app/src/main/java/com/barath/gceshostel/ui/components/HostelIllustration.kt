package com.barath.gceshostel.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.R

// Adjacent text carries the meal name or state for TalkBack.
@Composable
internal fun HostelIllustration(@DrawableRes artwork: Int, size: Dp = 112.dp) {
    Image(painterResource(artwork), contentDescription = null, modifier = Modifier.size(size))
}

@Composable
internal fun MealIllustration(key: String, size: Dp) {
    val artwork = when (key.uppercase()) {
        "BREAKFAST" -> R.drawable.meal_breakfast
        "LUNCH" -> R.drawable.meal_lunch
        "DINNER" -> R.drawable.meal_dinner
        "SNACKS" -> R.drawable.meal_snacks
        else -> return
    }
    HostelIllustration(artwork, size)
}
