package com.barath.gceshostel

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.barath.gceshostel.ui.screen.*

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object Profile : Screen("profile")
    data object Review : Screen("review")
    data object Attendance : Screen("attendance")
    data object Complaint : Screen("complaint")
    data object Token : Screen("token")
    data object Menu : Screen("menu")
    data object Announcement : Screen("announcement")
    data object Login : Screen("login")
    data object Error : Screen("error")

}

@Composable
fun NavGraph(
    navController: NavHostController,
    startDestination: String,
    innerPadding: PaddingValues,
    onShowToast: (String) -> Unit
) {
    NavHost(navController = navController, startDestination = startDestination) {
        composable(route = Screen.Home.route) {
            HomeRoute(innerPadding = innerPadding, onNav = { navController.navigate(it) })
        }
        composable(route = Screen.Login.route) {
            LoginRoute(
                innerPadding = innerPadding,
                onShowToast = onShowToast,
                onNavHome = {
                    navController.navigate(Screen.Home.route)
                },
            )
        }
        composable(Screen.Error.route) {
            ErrorScreen("")
        }
        composable(Screen.Profile.route) {
            ProfileRoute(
                innerPadding = innerPadding,
                onShowToast = onShowToast
            )
        }
        composable(Screen.Review.route) {
            ReviewScreen(innerPadding = innerPadding)
        }
        composable(Screen.Attendance.route) {
            AttendanceRoute(innerPadding = innerPadding, onShowToast = onShowToast)
        }
        composable(Screen.Complaint.route) {
            ComplaintScreen(innerPadding = innerPadding)
        }
        composable(Screen.Token.route) {
            TokenRoute(innerPadding = innerPadding,onShowToast = onShowToast)
        }
        composable(Screen.Menu.route) {
            MenuScreen(innerPadding = innerPadding)
        }
        composable(Screen.Announcement.route) {
            AnnouncementScreen(innerPadding = innerPadding)
        }
    }
}
