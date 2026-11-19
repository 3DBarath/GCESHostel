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
                            ShimmerBox(modifier = Modifier.width(96.dp), height = 28.dp, cornerRadius = 14.dp)
                            ShimmerBox(modifier = Modifier.width(104.dp), height = 28.dp, cornerRadius = 14.dp)
                        }
                    }
                }

                // Single Aurora Accordion Hero Card Skeleton (no nested inner surface)
                item(span = { GridItemSpan(2) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ShapeHeroCard)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        tokens.cardSurface,
                                        tokens.brandContainerActive.copy(alpha = if (tokens.isDark) 0.24f else 0.36f)
                                    )
                                )
                            )
                            .border(1.2.dp, auroraBorder, ShapeHeroCard)
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ShimmerBox(modifier = Modifier.width(136.dp), height = 22.dp, cornerRadius = 8.dp)
                                ShimmerBox(modifier = Modifier.width(84.dp), height = 20.dp, cornerRadius = 10.dp)
                            }

                            // Expanded meal slot skeleton
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ShapeInnerSlot)
                                    .background(tokens.tonalWellFill.copy(alpha = if (tokens.isDark) 0.72f else 0.65f))
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .shimmerBackground()
                                        )
                                        ShimmerBox(modifier = Modifier.width(86.dp), height = 16.dp)
                                    }
                                    ShimmerBox(modifier = Modifier.width(56.dp), height = 22.dp, cornerRadius = 11.dp)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.65f), height = 14.dp)
                                    ShimmerBox(modifier = Modifier.width(68.dp), height = 34.dp, cornerRadius = 17.dp)
                                }
                            }

                            // Two collapsed meal row skeletons
                            repeat(2) { idx ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .shimmerBackground()
                                        )
                                        ShimmerBox(modifier = Modifier.width(78.dp), height = 16.dp)
                                    }
                                    ShimmerBox(modifier = Modifier.width(88.dp), height = 14.dp)
                                }
                                if (idx == 0) {
                                    HorizontalDivider(
                                        color = tokens.dividerHairline.copy(alpha = 0.45f),
                                        thickness = 0.5.dp,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Chromatic Bento Action Skeleton Tiles
                items(4) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                            .clip(ShapeBentoTile)
                            .background(tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.88f else 0.97f))
                            .border(1.dp, auroraBorder, ShapeBentoTile)
                            .padding(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            ShimmerBox(modifier = Modifier.size(44.dp), height = 44.dp, cornerRadius = 12.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ShimmerBox(modifier = Modifier.fillMaxWidth(0.65f), height = 16.dp)
                                ShimmerBox(modifier = Modifier.fillMaxWidth(0.45f), height = 12.dp)
                            }
                        }
                    }
                }

                // Trailing Full-Width Skeleton Row (Complaints)
                item(span = { GridItemSpan(2) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .clip(ShapeBentoTile)
                            .background(tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.88f else 0.97f))
                            .border(1.dp, auroraBorder, ShapeBentoTile)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ShimmerBox(modifier = Modifier.size(42.dp), height = 42.dp, cornerRadius = 12.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ShimmerBox(modifier = Modifier.width(108.dp), height = 16.dp)
                                ShimmerBox(modifier = Modifier.width(180.dp), height = 12.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}