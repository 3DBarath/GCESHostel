package com.barath.gceshostel

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.screen.*
import com.barath.gceshostel.ui.screen.menu.MenuRoute
import com.barath.gceshostel.ui.screen.review.ReviewAnalyticsRoute
import com.barath.gceshostel.ui.screen.review.ReviewRoute
import com.barath.gceshostel.ui.screen.status.MyStatusRoute
import com.barath.gceshostel.ui.screen.status.MyStatusViewModel
import com.barath.gceshostel.ui.screen.status.ViewStatusRoute
import com.barath.gceshostel.ui.viewmodel.*
import java.security.InvalidParameterException

sealed class Screen(val route: String, val title: String, val icon: ImageVector? = null) {
    data object Home : Screen("home", "Home")
    data object Profile : Screen("profile", "Profile")
    data object Review : Screen("review", "Review")
    data object AddReview : Screen("add_review/{mealTime}", "Add Review") {
        fun createRoute(mealTime: String) = "add_review/$mealTime"
    }

    data object Analytics : Screen("analytics", "The Verdict")


    data object MyStatus : Screen("myStatus", "Attendance", icon = Icons.Default.HistoryToggleOff)
    data object ViewStatus : Screen("viewStatus", "View Status", icon = Icons.Default.Dashboard)

    // Old screens - kept for backwards compatibility, will be removed
//    @Deprecated("Use MyStatus instead")
//    data object Attendance : Screen("attendance", "Attendance", icon = Icons.Default.HistoryToggleOff)
//
//    @Deprecated("Use ViewStatus instead")
//    data object ViewAttendance : Screen("viewAttendance", "View Attendance", icon = Icons.Default.Receipt)
//
//    @Deprecated("Use MyStatus instead")
//    data object Count : Screen("count", "Count", icon = Icons.Default.Timeline)
//
//    @Deprecated("Use ViewStatus instead")
//    data object ViewCount : Screen("viewcount", "View Count", icon = Icons.Default.Timeline)

    data object Login : Screen("login", "Login")

    data object Error : Screen("error", "Error")
    data object Menu : Screen("menu", "Menu", icon = Icons.Default.RestaurantMenu)


    data object Onboarding : Screen("onboarding", "Onboarding")

    data object AddStudent : Screen("add_student", "Add Student", icon = Icons.Rounded.GroupAdd)
    data object EditStudent : Screen("edit_student/{studentId}", "Edit Student") {
        fun createRoute(studentId: String) = "edit_student/$studentId"
    }

    data object StudentList : Screen("student_list", "Student List", icon = Icons.Default.List)

    data object PromotionScreen : Screen("promotion_screen", "Promotion", icon = Icons.Default.TrendingUp)

    data object PassAdminAccess :
        Screen("pass_admin_access", "Pass Admin Access", icon = Icons.Default.AdminPanelSettings)

    data object BulkDisable : Screen("bulk_disable", "Bulk Disable", icon = Icons.Default.Block)


    // TODO FUTURE
//    data object Complaint : Screen("complaint", "Complaint")
//    data object Token : Screen("token", "Token", icon = Icons.Default.DeveloperBoard)
//    data object ViewToken : Screen("viewToken", "View Token", icon = Icons.Default.Receipt)
//    data object Announcement : Screen("announcement", "Announcement")
    data object MultiView : Screen(
        // Use '&' to separate parameters after the first '?'
        route = "multiView?ids={ids}&title={title}&isColumn={isColumn}",
        title = "Multi View"
    ) {
        fun createRoute(
            ids: List<String>,
            title: String = "Multi Screen",
            isColumn: Boolean? = null
        ): String {
            val idString = ids.joinToString(",")
            val columnParam = isColumn?.toString() ?: return "multiView?ids=$idString&title=$title"
            return "multiView?ids=$idString&title=$title&isColumn=$columnParam"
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
                Onboarding,
                StudentList,
                // TODO FUTURE RELEASE
//                Token,
//                ViewToken,
//                Announcement,
//                Complaint,
                PromotionScreen,
                PassAdminAccess,
                PromotionScreen,
                PassAdminAccess,
                BulkDisable,
                AddStudent,
                EditStudent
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
            val viewModel: HomeViewModel =
                hiltViewModel(backStackEntry)
            HomeRoute(
                viewModel = viewModel,
                onShowToast = onShowToast,
                onNav = {
                    onMultiRoutes(
                        routes = it,
                        navController = navController,
                        title = "Categories",
                        isColumn = true
                    )
                }
            )
        }
        composable(route = Screen.Login.route) { backStackEntry ->
            val viewModel: LoginViewModel =
                hiltViewModel(backStackEntry)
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
            val viewModel: ProfileViewmodel =
                hiltViewModel(backStackEntry)
            ProfileRoute(
                onShowToast = onShowToast,
                viewModel = viewModel,
                onNavigateToManageUsers = { routes ->
                    onMultiRoutes(routes, navController = navController, title = "Manage Students", isColumn = null)
                }
            )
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
            ReviewAnalyticsRoute()
        }


        // New unified status screens
        composable(Screen.MyStatus.route) { backStackEntry ->
            val viewModel: MyStatusViewModel =
                hiltViewModel(backStackEntry)
            MyStatusRoute(
                viewModel = viewModel,
                onShowToast = onShowToast
            )
        }
        composable(Screen.ViewStatus.route) {
            ViewStatusRoute(onShowToast = onShowToast)
        }

        // Old routes - kept for backwards compatibility, will be removed later
//        composable(Screen.Attendance.route) {
//            AttendanceRoute(onShowToast = onShowToast)
//        }
//        composable(Screen.ViewAttendance.route) {
//            ViewAttendanceRoute(onShowToast = onShowToast)
//        }
        composable(Screen.Menu.route) {
            MenuRoute(onShowToast = onShowToast)
        }
//        composable(Screen.Count.route) {
//            DailyCountRoute(onShowToast = onShowToast)
//        }
//        composable(Screen.ViewCount.route) {
//            ViewCountRoute()
//        }

        composable(Screen.StudentList.route) {
            val viewModel: ManageUsersViewModel =
                hiltViewModel()

            StudentDirectoryScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToEdit = { studentId -> navController.navigate(Screen.EditStudent.createRoute(studentId)) },
                onShowToast = onShowToast,
                viewModel = viewModel
            )
        }

        composable(Screen.AddStudent.route) {
            val viewModel: ManageUsersViewModel = hiltViewModel()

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
            val viewModel: ManageUsersViewModel =
                hiltViewModel()

            EditStudentScreen(
                studentId = studentId,
                onNavigateBack = { navController.popBackStack() },
                onShowToast = onShowToast,
                viewModel = viewModel
            )
        }

        composable(Screen.PromotionScreen.route) {
            val viewModel: ManageUsersViewModel =
                hiltViewModel()

            PromotionScreen(
                onNavigateBack = { navController.popBackStack() },
                viewModel = viewModel
            )
        }

        composable(Screen.PassAdminAccess.route) {
            PassAdminAccessScreen(
                onNavigateBack = { navController.popBackStack() },
                onTransferComplete = {
                    // Transfer complete - force logout and return to login
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.BulkDisable.route) {
            val viewModel: ManageUsersViewModel = hiltViewModel()
            BulkDisableScreen(
                onNavigateBack = { navController.popBackStack() },
                onShowToast = onShowToast,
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
            route = Screen.MultiView.route,
            arguments = listOf(
                navArgument("ids") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("title") {
                    type = NavType.StringType
                    defaultValue = "Multi Screen"
                },
                navArgument("isColumn") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val idsString = backStackEntry.arguments?.getString("ids") ?: ""
            val ids = if (idsString.isNotEmpty()) idsString.split(",") else emptyList()

            val title = backStackEntry.arguments?.getString("title") ?: "Multi Screen"

            val isColumnString = backStackEntry.arguments?.getString("isColumn")
            val isColumn = when (isColumnString) {
                "true" -> true
                "false" -> false
                else -> null
            }

            MultiScreen(
                title = title,
                ids = ids,
                isColumn = isColumn,
                onNav = { selectedRoutes ->
                    onMultiRoutes(
                        routes = selectedRoutes,
                        navController = navController,
                        title = title,
                        isColumn = isColumn
                    )
                }
            )
        }
    }
}

fun onMultiRoutes(
    routes: List<String>,
    title: String = "Multi Screen",
    isColumn: Boolean? = null,
    navController: NavHostController
) {
    if (routes.size > 1) {
        // Multi-view mode
        navController.navigate(
            Screen.MultiView.createRoute(routes, title = title, isColumn = isColumn)
        )
    } else if (routes.isNotEmpty()) {
        // Single view mode - Safer check
        navController.navigate(routes[0])
    } else {
        throw InvalidParameterException()
    }
}
