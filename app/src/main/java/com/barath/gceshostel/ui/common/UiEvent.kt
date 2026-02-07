package com.barath.gceshostel.ui.common

/**
 * Represents a one-time UI event (e.g., showing a toast, navigating to a screen).
 * These should not be part of the persistent state.
 */
sealed interface UiEvent {
    data class ShowToast(val message: String) : UiEvent
    data class Navigate(val route: String) : UiEvent
    data class NavigateBack(val result: Any? = null) : UiEvent
}
