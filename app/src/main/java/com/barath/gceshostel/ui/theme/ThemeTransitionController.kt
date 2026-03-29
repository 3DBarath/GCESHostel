package com.barath.gceshostel.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap

/**
 * Global singleton that coordinates the circular reveal animation between
 * the trigger site (ProfileScreen Switch) and the overlay host (MainActivity).
 */
object ThemeTransitionController {
    var snapshot: ImageBitmap? by mutableStateOf(null)
        private set
    var revealOrigin: Offset by mutableStateOf(Offset.Zero)
        private set
    var revealMode: RevealMode by mutableStateOf(RevealMode.EXPAND)
        private set
    var isRevealing: Boolean by mutableStateOf(false)
        private set

    fun startReveal(bitmap: ImageBitmap, origin: Offset, mode: RevealMode) {
        snapshot    = bitmap
        revealOrigin = origin
        revealMode   = mode
        isRevealing  = true
    }

    fun endReveal() {
        isRevealing = false
        snapshot    = null
    }
}
