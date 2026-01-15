package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.Admin
import com.barath.common.data.BaseStudent
import com.barath.common.data.Staff
import com.barath.common.data.User
import com.barath.gceshostel.ui.viewmodel.ProfileViewmodel

@Composable
fun ProfileRoute(innerPadding: PaddingValues, onShowToast: (String) -> Unit) {
    val viewModel = hiltViewModel<ProfileViewmodel>()
    val user by viewModel.user.collectAsStateWithLifecycle()
    ProfileScreen(innerPadding = innerPadding, user = user, onLogout = viewModel::onLogout, onShowToast = onShowToast)
}

@Composable
fun ProfileScreen(innerPadding: PaddingValues, user: User?, onLogout: () -> Unit, onShowToast: (String) -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
    ) {
        Text("Profile Screen", style = MaterialTheme.typography.titleMedium)
        user?.name?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        user?.id?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        when (user) {
            is Admin -> {
                Text("Admin Level" + user.level.toString(), style = MaterialTheme.typography.bodyLarge)

            }

            is BaseStudent -> {

                Text("Dept" + user.dept, style = MaterialTheme.typography.bodyLarge)
                Text("Year" + user.year.toString(), style = MaterialTheme.typography.bodyLarge)
            }

            is Staff -> {

                Text("Staff", style = MaterialTheme.typography.bodyLarge)
            }

            else -> {}
        }
        Button(onClick = {
            onLogout()
            onShowToast("Logged out")
        }) {
            Text("Logout", style = MaterialTheme.typography.bodyMedium)
        }
    }
}