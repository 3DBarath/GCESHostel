package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.barath.gceshostel.ui.viewmodel.ManageUsersUiState
import com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel

@Composable
fun AdminView(
    userId: String,
    uiState: ManageUsersUiState,
    viewModel: ManageUsersViewModel,
    onEditStudent: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {


        val isHead = uiState.userRole == "HEAD"
        StudentsTab(
            userId = userId,
            uiState = uiState,
            viewModel = viewModel,
            isHead = isHead,
            onEditStudent = onEditStudent
        )
    }
}
