package com.barath.gceshostel

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.screen.*
import com.barath.gceshostel.ui.screen.attendance.AttendanceRoute
import com.barath.gceshostel.ui.screen.attendance.ViewAttendanceRoute
import com.barath.gceshostel.ui.screen.daily_count.DailyCountRoute
import com.barath.gceshostel.ui.screen.daily_count.ViewCountRoute
import com.barath.gceshostel.ui.screen.menu.MenuRoute
import com.barath.gceshostel.ui.screen.review.ReviewRoute
import com.barath.gceshostel.ui.screen.status.MyStatusRoute
import com.barath.gceshostel.ui.screen.status.ViewStatusRoute
import com.barath.gceshostel.ui.viewmodel.OnboardingViewModel

sealed class Screen(val route: String, val title: String, val icon: ImageVector? = null) {
    data object Home : Screen("home", "Home")
    data object Profile : Screen("profile", "Profile")
    data object Review : Screen("review", "Review")
    data object AddReview : Screen("add_review/{mealTime}", "Add Review") {
        fun createRoute(mealTime: String) = "add_review/$mealTime"
    }

    data object Analytics : Screen("analytics", "The Verdict")


    // New unified status screens
    data object MyStatus : Screen("myStatus", "Attendance", icon = Icons.Default.HistoryToggleOff)
    data object ViewStatus : Screen("viewStatus", "View Status", icon = Icons.Default.Dashboard)

    // Old screens - kept for backwards compatibility, will be removed
    @Deprecated("Use MyStatus instead")
    data object Attendance : Screen("attendance", "Attendance", icon = Icons.Default.HistoryToggleOff)

    @Deprecated("Use ViewStatus instead")
    data object ViewAttendance : Screen("viewAttendance", "View Attendance", icon = Icons.Default.Receipt)

    @Deprecated("Use MyStatus instead")
    data object Count : Screen("count", "Count", icon = Icons.Default.Timeline)

    @Deprecated("Use ViewStatus instead")
    data object ViewCount : Screen("viewcount", "View Count", icon = Icons.Default.Timeline)

    data object Login : Screen("login", "Login")

    data object Error : Screen("error", "Error")
    data object Menu : Screen("menu", "Menu", icon = Icons.Default.RestaurantMenu)

    data object ManageUsers : Screen("manage_users/{userId}", "Manage Users") {
        fun createRoute(userId: String) = "manage_users/$userId"
    }

    data object Onboarding : Screen("onboarding", "Onboarding")

    data object AddStudent : Screen("add_student", "Add Student")
    data object EditStudent : Screen("edit_student/{studentId}", "Edit Student") {
        fun createRoute(studentId: String) = "edit_student/$studentId"
    }

    data object StudentList : Screen("student_list", "Student List", icon = Icons.Default.List)

    data object PromotionScreen : Screen("promotion_screen", "Promotion", icon = Icons.Default.TrendingUp)


    // TODO FUTURE
//    data object Complaint : Screen("complaint", "Complaint")
//    data object Token : Screen("token", "Token", icon = Icons.Default.DeveloperBoard)
//    data object ViewToken : Screen("viewToken", "View Token", icon = Icons.Default.Receipt)
//    data object Announcement : Screen("announcement", "Announcement")
    data object MultiView : Screen("multiView?ids={ids}", "Multi View") {
        fun createRoute(ids: List<String>): String {
            val idString = ids.joinToString(",")
            return "multiView?ids=$idString"
        }
    }

    companion object {

        val allScreen by lazy {
            listOf(
                Home,
                Profile,
                Review,
                AddReview,
                MyStatus,  // New unified student screen
                ViewStatus,  // New unified admin screen
                Menu,
                Login,
                Error,
                MultiView,
                ManageUsers,
                Onboarding,
                StudentList,
                // TODO FUTURE RELEASE
//                Token,
//                ViewToken,
//                Announcement,
//                Complaint,
                PromotionScreen
            )
        }

        fun getById(id: String?): Screen? {
            if (id == null) return null
            return allScreen.firstOrNull { screen ->
                id == screen.route
            }
        }
    }
}

@Composable
fun NavGraph(
    navController: NavHostController,
    startDestination: String,
    onShowToast: (String) -> Unit
) {

    // Define standard transitions for smooth navigation
    val enterTransition: EnterTransition = fadeIn(animationSpec = tween(300)) +
            slideInHorizontally(animationSpec = tween(300)) { it / 4 }
    val exitTransition: ExitTransition = fadeOut(animationSpec = tween(300)) +
            slideOutHorizontally(animationSpec = tween(300)) { -it / 4 }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { enterTransition },
        exitTransition = { exitTransition },
        popEnterTransition = { enterTransition },
        popExitTransition = { exitTransition }
    ) {
        composable(route = Screen.Home.route) { backStackEntry ->
            val viewModel: com.barath.gceshostel.ui.viewmodel.HomeViewModel =
                androidx.hilt.navigation.compose.hiltViewModel(backStackEntry)
            HomeRoute(
                viewModel = viewModel,
                onShowToast = onShowToast,
                onNav = {
                    onMultiRoutes(
                        routes = it,
                        navController = navController
                    )
                }
            )
        }
        composable(route = Screen.Login.route) { backStackEntry ->
            val viewModel: com.barath.gceshostel.ui.viewmodel.LoginViewModel =
                androidx.hilt.navigation.compose.hiltViewModel(backStackEntry)
            LoginRoute(
                viewModel = viewModel,
                onShowToast = onShowToast,
                onNavHome = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                },
                onNavOnboarding = {
                    // Token is already saved in SessionManager by ViewModel
                    navController.navigate(Screen.Onboarding.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            )
        }
        composable(route = Screen.Onboarding.route) { backStackEntry ->
            val viewModel = hiltViewModel<OnboardingViewModel>(backStackEntry)
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            // 1. Handle Navigation Side-Effect
            LaunchedEffect(uiState) {
                if (uiState is UiState.Success) {
                    // Success! The token is saved, proceed to Home
                    onShowToast("Profile Completed!")
                    navController.navigate(Screen.Home.route) {
                        // Clear Onboarding from backstack so they can't go back
                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }

            // 2. Render Screen
            // Remove the 'isLoading' parameter here if the screen reads it from VM,
            // OR pass the correct value:
            OnboardingScreen(
                viewModel = viewModel
            )
        }
        composable(Screen.Error.route) {
            ErrorScreen("")
        }
        composable(Screen.Profile.route) { backStackEntry ->
            val viewModel: com.barath.gceshostel.ui.viewmodel.ProfileViewmodel =
                hiltViewModel(backStackEntry)
            ProfileRoute(
                onShowToast = onShowToast,
                viewModel = viewModel,
                onNavigateToManageUsers = { userId ->
                    navController.navigate(Screen.ManageUsers.createRoute(userId))
                }
            )
        }

        composable(Screen.Review.route) {
            ReviewScreen()
        }
        composable(
            route = Screen.AddReview.route,
            arguments = listOf(navArgument("mealTime") { type = NavType.StringType })
        ) { backStackEntry ->
            val mealTime = backStackEntry.arguments?.getString("mealTime") ?: "LUNCH"
            ReviewRoute(
                mealTime = mealTime,
                onShowToast = onShowToast
            )
        }
        composable(Screen.Analytics.route) {
            com.barath.gceshostel.ui.screen.review.ReviewAnalyticsRoute()
        }


        // New unified status screens
        composable(Screen.MyStatus.route) { backStackEntry ->
            val viewModel: com.barath.gceshostel.ui.screen.status.MyStatusViewModel =
                androidx.hilt.navigation.compose.hiltViewModel(backStackEntry)
            MyStatusRoute(
                viewModel = viewModel,
                onShowToast = onShowToast
            )
        }
        composable(Screen.ViewStatus.route) {
            ViewStatusRoute(onShowToast = onShowToast)
        }

        // Old routes - kept for backwards compatibility, will be removed later
        composable(Screen.Attendance.route) {
            AttendanceRoute(onShowToast = onShowToast)
        }
        composable(Screen.ViewAttendance.route) {
            ViewAttendanceRoute(onShowToast = onShowToast)
        }
        composable(Screen.Menu.route) {
            MenuRoute(onShowToast = onShowToast)
        }
        composable(Screen.Count.route) {
            DailyCountRoute(onShowToast = onShowToast)
        }
        composable(Screen.ViewCount.route) {
            ViewCountRoute()
        }
        composable(
            Screen.ManageUsers.route,
            arguments = listOf(navArgument("userId") { type = NavType.StringType })
        ) { backStackEntry ->
            MultiScreen(
                ids = listOf(Screen.StudentList.route, Screen.PromotionScreen.route, Screen.ViewStatus.route),
                onNav = { routes ->
                    if (routes.isNotEmpty()) navController.navigate(routes[0])
                }
            )
        }

        composable(Screen.StudentList.route) {
            val viewModel: com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel =
                hiltViewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            StudentDirectoryScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToAdd = { navController.navigate(Screen.AddStudent.route) },
                onNavigateToEdit = { studentId -> navController.navigate(Screen.EditStudent.createRoute(studentId)) },
                viewModel = viewModel
            )
        }

        composable(Screen.AddStudent.route) {
            val viewModel: com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel =
                hiltViewModel()
            // val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            AddStudentScreen(
                userId = "",
                onNavigateBack = { navController.popBackStack() },
                onShowToast = onShowToast,
                viewModel = viewModel
            )
        }

        composable(
            Screen.EditStudent.route,
            arguments = listOf(navArgument("studentId") { type = NavType.StringType })
        ) { backStackEntry ->
            val studentId = backStackEntry.arguments?.getString("studentId") ?: ""
            val viewModel: com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel =
                androidx.hilt.navigation.compose.hiltViewModel()

            EditStudentScreen(
                studentId = studentId,
                onNavigateBack = { navController.popBackStack() },
                onShowToast = onShowToast,
                viewModel = viewModel
            )
        }

        composable(Screen.PromotionScreen.route) {
            val viewModel: com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel =
                hiltViewModel()

            PromotionScreen(
                onNavigateBack = { navController.popBackStack() },
                viewModel = viewModel
            )
        }

        //TODO FUTURE RELEASE
//        composable(Screen.Complaint.route) {
//            ComplaintScreen()
//        }
//        composable(Screen.Token.route) {
//            TokenRoute(onShowToast = onShowToast)
//        }
//        composable(Screen.ViewToken.route) {
//            ViewTokenRoute(onShowToast = onShowToast)
//        }
//
//        composable(Screen.Announcement.route) {
//            AnnouncementScreen(onShowToast = onShowToast)
//        }
        composable(
            Screen.MultiView.route, arguments = listOf(
                navArgument("ids") {
                    type = NavType.StringType
                    defaultValue = ""
                    nullable = true
                }
            )
        ) { backStackEntry ->
            val idsString = backStackEntry.arguments?.getString("ids") ?: ""
            val ids = if (idsString.isNotEmpty()) {
                idsString.split(",")
            } else {
                emptyList()
            }
            MultiScreen(ids = ids, onNav = {
                onMultiRoutes(
                    routes = it,
                    navController = navController
                )
            })
        }
    }
}

fun onMultiRoutes(routes: List<String>, navController: NavHostController) {
    if (routes.count() > 1) {
        navController.navigate(Screen.MultiView.createRoute(routes))
    } else {
        navController.navigate(routes[0])
    }
}
