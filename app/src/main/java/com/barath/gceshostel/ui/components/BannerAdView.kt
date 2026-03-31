package com.barath.gceshostel.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdView

@Composable
fun BannerAdView(adView: AdView, modifier: Modifier = Modifier) {
    // Wrap in a Surface/Box with a fixed height to reserved space and prevent layout shifts.
    // The fixed height of 50.dp ensures the ad is "static" and doesn't jump during load.
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 0.dp
    ) {
        AndroidView(
            factory = {
                // Remove from previous parent if any to avoid visual artifacts or reuse issues
                (adView.parent as? android.view.ViewGroup)?.removeView(adView)
                adView
            },
            modifier = Modifier.fillMaxSize(),
            update = { /* AdView is managed externally */ }
        )
    }
}