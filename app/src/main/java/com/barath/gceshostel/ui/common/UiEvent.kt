package com.barath.gceshostel.ui.common


sealed interface UiEvent {
    data class ShowToast(val message: String) : UiEvent
    data class Navigate(val route: String) : UiEvent
    data class NavigateBack(val result: Any? = null) : UiEvent
}
