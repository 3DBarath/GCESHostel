package com.barath.gceshostel.ui.screen.token

import android.util.Log
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.Student
import com.barath.gceshostel.ui.screen.LocalInnerPadding
import com.barath.gceshostel.ui.screen.LocalOnBack
import com.barath.gceshostel.ui.screen.NavBackTopBar


@Composable
fun ViewTokenRoute(onShowToast: (String) -> Unit) {
    val viewModel: ViewTokenViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.user) {
        val user = uiState.user
        if (user is Student) {
            viewModel.getTokenByYearDeptGender(
                year = user.year,
                dept = user.dept,
                gender = user.gender.name,
                onShowToast = onShowToast
            )
        }
    }
    ViewTokenScreen(uiState = uiState)
}

@Composable
fun ViewTokenScreen(uiState: ViewTokenUiState) {
    Scaffold(
        topBar = NavBackTopBar("View Token List", onNavBack = LocalOnBack.current)
    ) { innerPadding ->
        LazyColumn(
            Modifier.padding(top = LocalInnerPadding.current.calculateTopPadding() + innerPadding.calculateTopPadding())
        ) {
            if (uiState.loading) {
                item {
                    CircularProgressIndicator()
                }
            } else {
                items(uiState.nameList) {
                    Log.d("Name list", it.name)
                    Text(it.name)
                }
            }
        }
    }
}