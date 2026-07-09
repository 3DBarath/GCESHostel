package com.barath.gceshostel

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material3.windowsizeclass.WindowSizeClass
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
import com.barath.gceshostel.ui.screen.token.TokenRoute
import com.barath.gceshostel.ui.screen.token.ViewTokenRoute
import com.barath.gceshostel.ui.viewmodel.*
import java.security.InvalidParameterException

sealed class Screen(val route: String, val title: String, val icon: ImageVector? = null) {
    data object Home : Screen("home", "Home")
    data object Profile : Screen("profile", "Profile")
    data object Review : Screen("review", "Review")
    data object AddReview : Screen("add_review/{mealTime}", "Add Review") {
        fun createRoute(mealTime: String) = "add_review/$mealTime"
    }

    data object Analytics : Screen("analytics", "The Analysis")


    data object MyStatus : Screen("myStatus", "Attendance", icon = Icons.Default.HistoryToggleOff)
    data object ViewStatus : Screen("viewStatus", "View Status", icon = Icons.Default.Dashboard)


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

    data object ForgotPassword : Screen("forgot_password", "Forgot Password")
    data object ResetPassword : Screen("reset_password/{token}", "Reset Password") {
        fun createRoute(token: String = "") = if (token.isNotEmpty()) "reset_password/$token" else "reset_password/"
    }


    data object ClearancePortal : Screen("clearance_portal", "No Due Clearance")
    data object PersonalSite : Screen("personal_site", "Developer's Page")
    data object DeveloperConsole : Screen("developer_console", "Developer Console", icon = Icons.Default.DeveloperMode)

    data object VersionControl : Screen("version_control", "Version Control", icon = Icons.Default.Update)
    data object ServerEnvironment : Screen("server_environment", "Server Environment", icon = Icons.Default.Dns)
    data object DeveloperMetrics : Screen("developer_metrics", "Performance Metrics", icon = Icons.Default.QueryStats)
    data object Settings : Screen("settings", "Settings", icon = Icons.Default.Settings)

    data object Complaint : Screen("complaint", "Complaints", icon = Icons.Default.ReportProblem)
    data object Token : Screen("token", "Token", icon = Icons.Default.DeveloperBoard)
    data object ViewToken : Screen("viewToken", "View Token", icon = Icons.Default.Receipt)
    /*
        data object Announcement : Screen("announcement", "Announcement")
     */
    data object MultiView : Screen(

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
                MyStatus,
                ViewStatus,
                Menu,
                Login,
                Error,
                MultiView,
                Onboarding,
                StudentList,
                Token,
                ViewToken,
                /* TODO FUTURE RELEASE
                Announcement,
                TimeTable
*/
                Complaint,
                PromotionScreen,
                PassAdminAccess,
                BulkDisable,
                AddStudent,
                EditStudent,
                ForgotPassword,
                ResetPassword,
                ClearancePortal,
                PersonalSite,
                DeveloperConsole,
                VersionControl,
                ServerEnvironment,
                DeveloperMetrics,
                Settings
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
    onShowToast: (String) -> Unit,
    windowSizeClass: WindowSizeClass
) {
    val multiScreen = "Multi Screen"

    val bottomBarRoutes = listOf(Screen.Home.route, Screen.Analytics.route, Screen.Profile.route)

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            val initialIndex = bottomBarRoutes.indexOf(initialState.destination.route)
            val targetIndex = bottomBarRoutes.indexOf(targetState.destination.route)
            if (initialIndex != -1 && targetIndex != -1 && initialIndex != targetIndex) {
                val direction = if (targetIndex > initialIndex) 1 else -1
                fadeIn(animationSpec = tween(300)) + slideInHorizontally(animationSpec = tween(300)) { it / 4 * direction }
            } else {
                fadeIn(animationSpec = tween(300)) + slideInHorizontally(animationSpec = tween(300)) { it / 4 }
            }
        },
        exitTransition = {
            val initialIndex = bottomBarRoutes.indexOf(initialState.destination.route)
            val targetIndex = bottomBarRoutes.indexOf(targetState.destination.route)
            if (initialIndex != -1 && targetIndex != -1 && initialIndex != targetIndex) {
                val direction = if (targetIndex > initialIndex) -1 else 1
                fadeOut(animationSpec = tween(300)) + slideOutHorizontally(animationSpec = tween(300)) { it / 4 * direction }
            } else {
                fadeOut(animationSpec = tween(300)) + slideOutHorizontally(animationSpec = tween(300)) { -it / 4 }
            }
        },
        popEnterTransition = {
            val initialIndex = bottomBarRoutes.indexOf(initialState.destination.route)
            val targetIndex = bottomBarRoutes.indexOf(targetState.destination.route)
            if (initialIndex != -1 && targetIndex != -1 && initialIndex != targetIndex) {
                val direction = if (targetIndex > initialIndex) 1 else -1
                fadeIn(animationSpec = tween(300)) + slideInHorizontally(animationSpec = tween(300)) { it / 4 * direction }
            } else {
                fadeIn(animationSpec = tween(300)) + slideInHorizontally(animationSpec = tween(300)) { -it / 4 }
            }
        },
        popExitTransition = {
            val initialIndex = bottomBarRoutes.indexOf(initialState.destination.route)
            val targetIndex = bottomBarRoutes.indexOf(targetState.destination.route)
            if (initialIndex != -1 && targetIndex != -1 && initialIndex != targetIndex) {
                val direction = if (targetIndex > initialIndex) -1 else 1
                fadeOut(animationSpec = tween(300)) + slideOutHorizontally(animationSpec = tween(300)) { it / 4 * direction }
            } else {
                fadeOut(animationSpec = tween(300)) + slideOutHorizontally(animationSpec = tween(300)) { it / 4 }
            }
        }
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
                    navController.navigate(Screen.Onboarding.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                },
                onNavForgotPassword = {
                    navController.navigate(Screen.ForgotPassword.route)
                }
            )
        }
        composable(route = Screen.Onboarding.route) { backStackEntry ->
            val viewModel = hiltViewModel<OnboardingViewModel>(backStackEntry)
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(uiState) {
                if (uiState is UiState.Success) {
                    onShowToast("Profile Completed!")
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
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
                onNavigateToClearancePortal = {
                    navController.navigate(Screen.ClearancePortal.route)
                },
                onNavigateToDeveloperConsole = {
                    navController.navigate(Screen.DeveloperConsole.route)
                },
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                },
                windowSizeClass = windowSizeClass
            )
        }

        composable(Screen.ClearancePortal.route) {
            ClearancePortalScreen(
                url = "https://gces-no-due-clearance-portal.onrender.com/",
                title = "No Due Clearance",
                allowedHost = "onrender.com",
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.PersonalSite.route) {
            ClearancePortalScreen(
                url = "https://3dbarath.github.io/",
                title = "Developer's Page",
                allowedHost = "github.io",
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.DeveloperConsole.route) {
            MultiScreen(
                title = "Developer Console",
                ids = listOf(Screen.VersionControl.route, Screen.ServerEnvironment.route, Screen.DeveloperMetrics.route),
                isColumn = true,
                onNav = { selectedRoutes ->
                    onMultiRoutes(
                        routes = selectedRoutes,
                        navController = navController,
                        title = "Developer Console",
                        isColumn = true
                    )
                }
            )
        }

        composable(Screen.VersionControl.route) {
            VersionControlScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.ServerEnvironment.route) {
            ServerEnvironmentScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.DeveloperMetrics.route) {
            DeveloperMetricsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Settings.route) { backStackEntry ->
            val viewModel: SettingsViewModel = hiltViewModel(backStackEntry)
            SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToManageUsers = { routes ->
                    onMultiRoutes(routes, navController = navController, title = "Manage Students", isColumn = null)
                },
                onNavigateToPortfolio = {
                    navController.navigate(Screen.PersonalSite.route)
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
                onShowToast = onShowToast,
                windowSizeClass = windowSizeClass
            )
        }
        composable(Screen.Analytics.route) {
            ReviewAnalyticsRoute(windowSizeClass = windowSizeClass)
        }


        composable(Screen.MyStatus.route) { backStackEntry ->
            val viewModel: MyStatusViewModel =
                hiltViewModel(backStackEntry)
            MyStatusRoute(
                viewModel = viewModel,
                onShowToast = onShowToast
            )
        }
        composable(Screen.ViewStatus.route) {
            ViewStatusRoute(onShowToast = onShowToast, windowSizeClass = windowSizeClass)
        }

        composable(Screen.Menu.route) {
            MenuRoute(onShowToast = onShowToast)
        }


        composable(Screen.StudentList.route) {
            val viewModel: StudentDirectoryViewModel = hiltViewModel()

            StudentDirectoryScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToEdit = { studentId -> navController.navigate(Screen.EditStudent.createRoute(studentId)) },
                onShowToast = onShowToast,
                viewModel = viewModel,
                windowSizeClass = windowSizeClass
            )
        }

        composable(Screen.AddStudent.route) {
            val viewModel: StudentAdjustmentViewModel = hiltViewModel()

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
            val viewModel: StudentDetailViewModel = hiltViewModel()

            EditStudentScreen(
                studentId = studentId,
                onNavigateBack = { navController.popBackStack() },
                onShowToast = onShowToast,
                viewModel = viewModel
            )
        }

        composable(Screen.PromotionScreen.route) {
            val viewModel: PromotionViewModel = hiltViewModel()

            PromotionScreen(
                onNavigateBack = { navController.popBackStack() },
                viewModel = viewModel
            )
        }

        composable(Screen.PassAdminAccess.route) {
            PassAdminAccessScreen(
                onNavigateBack = { navController.popBackStack() },
                onTransferComplete = {

                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.BulkDisable.route) {
            val viewModel: BulkActionViewModel = hiltViewModel()
            BulkDisableScreen(
                onNavigateBack = { navController.popBackStack() },
                onShowToast = onShowToast,
                viewModel = viewModel
            )
        }

        composable(Screen.ForgotPassword.route) {
            ForgotPasswordRoute(
                onShowToast = onShowToast,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToReset = {
                    navController.navigate(Screen.ResetPassword.createRoute()) {
                        popUpTo(Screen.ForgotPassword.route) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Screen.ResetPassword.route,
            arguments = listOf(navArgument("token") {
                type = NavType.StringType
                defaultValue = ""
            })
        ) { backStackEntry ->
            val token = backStackEntry.arguments?.getString("token")
            ResetPasswordRoute(
                token = token,
                onShowToast = onShowToast,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToLogin = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Token.route) {
            TokenRoute(onShowToast = onShowToast)
        }
        composable(Screen.ViewToken.route) {
            ViewTokenRoute(onShowToast = onShowToast)
        }

        /* TODO FUTURE RELEASE
        composable(Screen.Announcement.route) {
            AnnouncementScreen(onShowToast = onShowToast)
        }
         */
         
        composable(Screen.Complaint.route) {
            ComplaintScreen(onNavigateBack = { navController.popBackStack() })
        }
        composable(
            route = Screen.MultiView.route,
            arguments = listOf(
                navArgument("ids") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("title") {
                    type = NavType.StringType
                    defaultValue = multiScreen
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

            val title = backStackEntry.arguments?.getString("title") ?: multiScreen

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

        navController.navigate(
            Screen.MultiView.createRoute(routes, title = title, isColumn = isColumn)
        )
    } else if (routes.isNotEmpty()) {

        navController.navigate(routes[0])
    } else {
        throw InvalidParameterException()
    }
}
