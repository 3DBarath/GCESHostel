package com.barath.gceshostel

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.barath.gceshostel.ui.screen.ErrorScreen
import com.barath.gceshostel.ui.screen.HomeRoute
import com.barath.gceshostel.ui.screen.LoginRoute

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object Profile : Screen("profile")
    data object Review : Screen("review")
    data object Login : Screen("login")
    data object Error : Screen("error")

}

@Composable
fun NavGraph(navController: NavHostController, startDestination: String) {
    NavHost(navController = navController, startDestination = startDestination) {
        composable(route = Screen.Home.route) {
            HomeRoute()
        }
        composable(route = Screen.Login.route) {
            LoginRoute(onNavHome = {
                navController.navigate(Screen.Home.route)
            })
        }
        composable(Screen.Error.route) {
            ErrorScreen()
        }
    }
}
