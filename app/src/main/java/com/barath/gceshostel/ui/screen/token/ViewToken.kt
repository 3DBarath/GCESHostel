package com.barath.gceshostel.ui.screen.token

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.screen.LocalInnerPadding
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar


@Composable
fun ViewTokenRoute(onShowToast: (String) -> Unit) {
    val viewModel: ViewTokenViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.user) {
        if (uiState.user != null) {
            viewModel.fetchData(uiState.selectedToken, onShowToast)
        }
    }
    ViewTokenScreen(
        uiState = uiState,
        onTabSelected = { token -> viewModel.onTokenTabSelected(tokenName = token, onShowToast = onShowToast) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewTokenScreen(uiState: ViewTokenUiState, onTabSelected: (String) -> Unit) {
    Scaffold(
        topBar = NavBackTopBar("View Token List", onNavBack = LocalOnBack.current)
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .padding(top = LocalInnerPadding.current.calculateTopPadding() + innerPadding.calculateTopPadding())
                .fillMaxSize()
        ) {
            SecondaryScrollableTabRow(
                selectedTabIndex = uiState.availableTokens.indexOf(uiState.selectedToken),
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                uiState.availableTokens.forEach { token ->
                    Tab(
                        selected = uiState.selectedToken == token,
                        onClick = { onTabSelected(token) },
                        text = { Text(token.uppercase()) }
                    )
                }
            }
            if (uiState.loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (uiState.nameList.isEmpty()) {
                        item {
                            Text(
                                "No students found for ${uiState.selectedToken}.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    } else {
                        items(uiState.nameList) { student ->
                            Card(Modifier.fillMaxWidth()) {
                                Text(
                                    text = student.name,
                                    modifier = Modifier.padding(16.dp),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}