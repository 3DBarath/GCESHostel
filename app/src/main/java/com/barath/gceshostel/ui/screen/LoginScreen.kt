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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.R
import com.barath.gceshostel.ui.viewmodel.LoginEvent
import com.barath.gceshostel.ui.viewmodel.LoginUiState
import com.barath.gceshostel.ui.viewmodel.LoginViewModel

@Composable
fun LoginRoute(
    onShowToast: (String) -> Unit,
    onNavHome: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle(LoginUiState())
    LaunchedEffect(state.isLogged) {
        if (state.isLogged == true) {
            onNavHome()
        }
    }
    LoginScreen(state = state, onEvent = viewModel::onEvent, onShowToast = onShowToast)
}

@Composable
fun LoginScreen(
    state: LoginUiState,
    onEvent: (LoginEvent) -> Unit,
    onShowToast: (String) -> Unit
) {
    LaunchedEffect(state.message) {
        state.message?.let {
            onShowToast(it)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(color = Color.White)
            .padding(top = 150.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painter = painterResource(id = R.drawable.gces), contentDescription = "Logo", Modifier.size(90.dp))
        Spacer(Modifier.height(80.dp))
        TextField(
            value = state.rollNo,
            onValueChange = { onEvent(LoginEvent.onRollnoChange(it)) },
            placeholder = { Text("Enter RollNo") })
        Spacer(Modifier.height(40.dp))
        TextField(
            value = state.password,
            onValueChange = { onEvent(LoginEvent.onPasswordChange(it)) },
            placeholder = { Text("Enter Password") })

        Spacer(Modifier.height(80.dp))
        if (state.isLoading) {
            CircularProgressIndicator()
        } else {
            Button(onClick = {
                onEvent(LoginEvent.onLogin)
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
            state = LoginUiState(), onEvent = {},
            onShowToast = {}
        )
    }
}