package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.barath.gceshostel.ui.viewmodel.StudentDirectoryUiState
import com.barath.gceshostel.ui.viewmodel.StudentDirectoryViewModel

@Composable
fun AdminView(
    userId: String,
    uiState: StudentDirectoryUiState,
    viewModel: StudentDirectoryViewModel,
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
