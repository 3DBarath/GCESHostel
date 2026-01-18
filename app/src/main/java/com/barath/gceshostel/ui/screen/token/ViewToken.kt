package com.barath.gceshostel.ui.screen.token

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel

@Composable
fun ViewTokenRoute(onShowToast: (String) -> Unit) {
    val viewModel: ViewTokenViewModel = hiltViewModel()
    ViewTokenScreen()
}

@Composable
fun ViewTokenScreen() {

}