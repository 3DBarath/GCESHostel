package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.ProvideSharedShimmer
import com.barath.gceshostel.ui.components.ShimmerBox
import com.barath.gceshostel.ui.components.shimmerBackground
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot

@Composable
fun SkeletonHomeScreen() {
    val tokens = LocalHostelTokens.current
    val innerPadding = LocalInnerPadding.current
    val bottomPadding = innerPadding.calculateBottomPadding() + 16.dp
    val auroraBorder = rememberAuroraRimBrush(tokens)

    ProvideSharedShimmer {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.canvasBg),
            contentAlignment = Alignment.TopCenter
        ) {
            HostelAmbientBackdrop(tokens = tokens)

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 14.dp,
                    bottom = bottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                // Greeting Header Skeleton
                item(span = { GridItemSpan(2) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ShimmerBox(modifier = Modifier.width(110.dp), height = 16.dp, cornerRadius = 6.dp)
                            ShimmerBox(modifier = Modifier.width(170.dp), height = 32.dp, cornerRadius = 8.dp)
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .shimmerBackground()
                        )
                    }
                }

                item(span = { GridItemSpan(2) }) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        ShimmerBox(Modifier.width(88.dp), height = 16.dp)
                        ShimmerBox(Modifier.width(176.dp), height = 42.dp)
                        ShimmerBox(Modifier.fillMaxWidth(.7f), height = 18.dp)
                        ShimmerBox(Modifier.fillMaxWidth(.54f), height = 18.dp)
                        ShimmerBox(Modifier.width(112.dp), height = 38.dp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            repeat(3) { ShimmerBox(Modifier.width(72.dp), height = 20.dp) }
                        }
                        ShimmerBox(Modifier.width(102.dp), height = 22.dp)
                    }
                }

                // Chromatic Bento Action Skeleton Tiles
                items(4) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(96.dp)
                            .clip(ShapeBentoTile)
                            .background(tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.88f else 0.97f))
                            .border(1.dp, auroraBorder, ShapeBentoTile)
                            .padding(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            ShimmerBox(modifier = Modifier.size(42.dp), height = 42.dp, cornerRadius = 12.dp)
                            ShimmerBox(modifier = Modifier.fillMaxWidth(0.65f), height = 16.dp)
                        }
                    }
                }
            }
        }
    }
}