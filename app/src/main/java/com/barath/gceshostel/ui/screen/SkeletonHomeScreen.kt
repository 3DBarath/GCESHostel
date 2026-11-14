package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
                start = 20.dp,
                end = 20.dp,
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ShimmerBox(modifier = Modifier.width(110.dp), height = 16.dp, cornerRadius = 6.dp)
                            ShimmerBox(modifier = Modifier.width(170.dp), height = 32.dp, cornerRadius = 8.dp)
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .shimmerBackground()
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShimmerBox(modifier = Modifier.width(90.dp), height = 28.dp, cornerRadius = 14.dp)
                        ShimmerBox(modifier = Modifier.width(100.dp), height = 28.dp, cornerRadius = 14.dp)
                    }
                }
            }

            // Hero Meal Card Skeleton
            item(span = { GridItemSpan(2) }) {
                Surface(
                    shape = ShapeHeroCard,
                    color = tokens.cardSurface,
                    tonalElevation = 1.dp,
                    shadowElevation = if (tokens.isDark) 0.dp else 3.dp,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ShimmerBox(modifier = Modifier.size(40.dp), height = 40.dp, cornerRadius = 12.dp)
                                ShimmerBox(modifier = Modifier.width(126.dp), height = 22.dp)
                            }
                            ShimmerBox(modifier = Modifier.width(86.dp), height = 34.dp, cornerRadius = 17.dp)
                        }

                        Surface(
                            shape = ShapeInnerSlot,
                            color = tokens.tonalWellFill,
                            border = BorderStroke(1.dp, tokens.dividerHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                repeat(3) { idx ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ShimmerBox(modifier = Modifier.width(96.dp), height = 16.dp)
                                        ShimmerBox(modifier = Modifier.width(56.dp), height = 24.dp, cornerRadius = 12.dp)
                                    }
                                    if (idx < 2) {
                                        HorizontalDivider(
                                            color = tokens.dividerHairline,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick Action Skeleton Tiles
            items(6) {
                Surface(
                    shape = ShapeBentoTile,
                    color = tokens.cardSurface,
                    tonalElevation = 1.dp,
                    shadowElevation = if (tokens.isDark) 0.dp else 2.dp,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ShimmerBox(modifier = Modifier.size(40.dp), height = 40.dp, cornerRadius = 12.dp)
                        ShimmerBox(modifier = Modifier.fillMaxWidth(0.65f), height = 16.dp)
                    }
                }
            }
        }
        }
    }
}