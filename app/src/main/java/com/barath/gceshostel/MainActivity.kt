package com.barath.gceshostel

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.barath.gceshostel.ui.screen.HomeRoute
import com.barath.gceshostel.ui.screen.LoginRoute
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import dagger.hilt.android.AndroidEntryPoint


@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GCESHostelTheme {
                MainApp()
            }
        }
    }
}

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object Login : Screen("login")
}

@Composable
fun MainApp() {

    val viewmodel: MainViewModel = hiltViewModel()
    val startDestination by viewmodel.startDestination.collectAsState()
    val navController = rememberNavController()
    if (startDestination != null) {
        NavHost(navController = navController, startDestination = startDestination!!) {
            composable(route = Screen.Home.route) {
                HomeRoute()
            }
            composable(route = Screen.Login.route) {
                LoginRoute(onNavHome = {
                    navController.navigate(Screen.Home.route)
                })
            }
        }
    } else {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center
        ) {
            Image(painter = painterResource(R.drawable.ic_launcher_foreground), contentDescription = "")
        }
    }
}

