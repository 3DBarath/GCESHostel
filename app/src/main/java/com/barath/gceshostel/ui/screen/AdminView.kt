package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.barath.gceshostel.ui.viewmodel.ManageUsersUiState
import com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel

@Composable
fun AdminView(
    userId: String,
    uiState: ManageUsersUiState,
    viewModel: ManageUsersViewModel
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Segmented control tabs
        TabRow(
            selectedTabIndex = uiState.selectedTab,
            modifier = Modifier.fillMaxWidth()
        ) {
            Tab(
                selected = uiState.selectedTab == 0,
                onClick = { viewModel.setTab(0) },
                text = { Text("Add / Import") }
            )
            Tab(
                selected = uiState.selectedTab == 1,
                onClick = { viewModel.setTab(1) },
                text = { Text("Students") }
            )
        }

        // Tab content
        when (uiState.selectedTab) {
            0 -> AddImportTab(
                userId = userId,
                isLoading = uiState.isLoading,
                viewModel = viewModel
            )

            1 -> StudentsTab(
                userId = userId,
                uiState = uiState,
                viewModel = viewModel
            )
        }
    }
}
