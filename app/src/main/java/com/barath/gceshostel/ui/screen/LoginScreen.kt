package com.barath.gceshostel.ui.screen

import android.annotation.SuppressLint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.R
import com.barath.gceshostel.ui.common.UiEvent
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.components.PolygonLoader
import com.barath.gceshostel.ui.viewmodel.LoginEvent
import com.barath.gceshostel.ui.viewmodel.LoginFormState
import com.barath.gceshostel.ui.viewmodel.LoginViewModel

@Composable
fun LoginRoute(
    onShowToast: (String) -> Unit,
    onNavHome: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()

    // Handle one-time events (toasts, navigation)
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowToast -> onShowToast(event.message)
                is UiEvent.Navigate -> onNavHome()
                else -> {}
            }
        }
    }

    // Navigate on successful login
    LaunchedEffect(uiState) {
        if (uiState is UiState.Success) {
            onNavHome()
        }
    }

    LoginScreen(
        formState = formState,
        isLoading = uiState is UiState.Loading,
        onEvent = viewModel::onEvent
    )
}

@Composable
fun LoginScreen(
    formState: LoginFormState,
    isLoading: Boolean,
    onEvent: (LoginEvent) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(color = MaterialTheme.colorScheme.background)
            .padding(top = 150.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painter = painterResource(id = R.drawable.gces), contentDescription = "Logo", Modifier.size(90.dp))
        Spacer(Modifier.height(80.dp))
        TextField(
            value = formState.rollNo,
            onValueChange = { onEvent(LoginEvent.OnRollnoChange(it)) },
            placeholder = { Text("Enter RollNo") })
        Spacer(Modifier.height(40.dp))
        TextField(
            value = formState.password,
            onValueChange = { onEvent(LoginEvent.OnPasswordChange(it)) },
            placeholder = { Text("Enter Password") })

        Spacer(Modifier.height(80.dp))
        if (isLoading) {
            PolygonLoader(
                modifier = Modifier.padding(top = 16.dp),
                color = MaterialTheme.colorScheme.primary
            )
        } else {
            Button(onClick = {
                onEvent(LoginEvent.OnLogin)
            }) {
                Text("Login", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Preview
@Composable
fun LoginPrev() {
    Scaffold {
        LoginScreen(
            formState = LoginFormState(),
            isLoading = false,
            onEvent = {}
        )
    }
}