package com.barath.gceshostel

import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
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
import com.barath.gceshostel.ui.screen.token.TokenHistoryRoute
import com.barath.gceshostel.ui.screen.token.TokenRoute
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

    data object SessionExpired : Screen("session_expired", "Session Expired")

    data object Error : Screen("error", "Error")
    data object Menu : Screen("menu", "Menu", icon = Icons.Default.RestaurantMenu)


    data object Onboarding : Screen("onboarding", "Onboarding")


    data object AddStudent : Screen("add_student", "Add Student", icon = Icons.Rounded.GroupAdd)
    data object EditStudent : Screen("edit_student/{studentId}", "Edit Student") {
        fun createRoute(studentId: String) = "edit_student/$studentId"
    }

    data object StudentList : Screen("student_list", "Student List", icon = Icons.AutoMirrored.Filled.List)

    data object PromotionScreen : Screen("promotion_screen", "Promotion", icon = Icons.AutoMirrored.Filled.TrendingUp)

    data object PassAdminAccess :
        Screen("pass_admin_access", "Pass Admin Access", icon = Icons.Default.AdminPanelSettings)

    data object BulkDisable : Screen("bulk_disable", "Bulk Disable", icon = Icons.Default.Block)

    data object ForgotPassword : Screen("forgot_password", "Forgot Password")
    data object ResetPassword : Screen("reset_password/{token}", "Reset Password") {
        fun createRoute(token: String = "") = if (token.isNotEmpty()) "reset_password/$token" else "reset_password/"
    }


    data object ClearancePortal : Screen("clearance_portal", "No Due Clearance")
    /** Staff: the Mess Reduction web workspace, opened with a sign-on link. */
    data object MessReduction : Screen("mess_reduction_web?url={url}", "Mess Reduction") {
        fun createRoute(url: String): String = "mess_reduction_web?url=${android.net.Uri.encode(url)}"
    }
    /** The Outpass website, opened with a sign-on link. */
    data object Outpass : Screen("outpass_web?url={url}", "Outpass") {
        fun createRoute(url: String): String = "outpass_web?url=${android.net.Uri.encode(url)}"
    }
    /** Students: Mess Reduction in the app. The route is also the notification deep link "mess_reduction". */
    data object MessReductionStudent : Screen("mess_reduction", "Mess Reduction")
    data object PersonalSite : Screen("personal_site", "Developer's Page")
    data object DeveloperConsole : Screen("developer_console", "Developer Console", icon = Icons.Default.DeveloperMode)

    data object VersionControl : Screen("version_control", "Version Control", icon = Icons.Default.Update)
    data object ServerEnvironment : Screen("server_environment", "Server Environment", icon = Icons.Default.Dns)
    data object DeveloperMetrics : Screen("developer_metrics", "Performance Metrics", icon = Icons.Default.QueryStats)
    data object Settings : Screen("settings", "Settings", icon = Icons.Default.Settings)

    data object Complaint : Screen("complaint", "Complaints", icon = Icons.Default.ReportProblem)
    data object Token : Screen("token", "Token", icon = Icons.Default.DeveloperBoard)
    data object TokenHistory : Screen("token_history", "Token history")
    data object Announcement : Screen("announcement", "Announcement")
    data object Room : Screen("room", "Room number")
    data object Notifications : Screen("notifications", "Notifications")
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
                SessionExpired,
                Error,
                MultiView,
                Onboarding,
                StudentList,
                Token,
                Announcement,
                Room,
                Notifications,
                /*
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
                MessReduction,
                MessReductionStudent,
                Outpass,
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
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
    val slideSpec: FiniteAnimationSpec<IntOffset> = if (reducedMotion) {
        snap()
    } else {
        spring(dampingRatio = 0.85f, stiffness = 380f)
    }
    val fadeSpec: FiniteAnimationSpec<Float> = if (reducedMotion) {
        snap()
    } else {
        tween(200)
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            val direction = bottomBarNavDirection(initialState, targetState, bottomBarRoutes)
            val slideOffset = if (direction != 0) direction else 1
            fadeIn(animationSpec = fadeSpec) + slideInHorizontally(animationSpec = slideSpec) { it / 4 * slideOffset }
        },
        exitTransition = {
            val direction = bottomBarNavDirection(initialState, targetState, bottomBarRoutes)
            val slideOffset = if (direction != 0) -direction else -1
            fadeOut(animationSpec = fadeSpec) + slideOutHorizontally(animationSpec = slideSpec) { it / 4 * slideOffset }
        },
        popEnterTransition = {
            val direction = bottomBarNavDirection(initialState, targetState, bottomBarRoutes)
            val slideOffset = if (direction != 0) direction else -1
            fadeIn(animationSpec = fadeSpec) + slideInHorizontally(animationSpec = slideSpec) { it / 4 * slideOffset }
        },
        popExitTransition = {
            val direction = bottomBarNavDirection(initialState, targetState, bottomBarRoutes)
            val slideOffset = if (direction != 0) -direction else 1
            fadeOut(animationSpec = fadeSpec) + slideOutHorizontally(animationSpec = slideSpec) { it / 4 * slideOffset }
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

        composable(Screen.SessionExpired.route) {
            SessionExpiredScreen(
                onLogin = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Screen.Profile.route) { backStackEntry ->
            val viewModel: ProfileViewmodel =
                hiltViewModel(backStackEntry)
            ProfileRoute(
                onShowToast = onShowToast,
                viewModel = viewModel,
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                },
                onNavigateToClearancePortal = {
                    navController.navigate(Screen.ClearancePortal.route)
                },
                onNavigateToMessReduction = { url ->
                    navController.navigate(Screen.MessReduction.createRoute(url))
                },
                onNavigateToMessReductionStudent = {
                    navController.navigate(Screen.MessReductionStudent.route) { launchSingleTop = true }
                },
                onNavigateToOutpass = { url ->
                    navController.navigate(Screen.Outpass.createRoute(url)) { launchSingleTop = true }
                },
                onNavigateToRoom = { navController.navigate(Screen.Room.route) { launchSingleTop = true } },
                onNavigateToNotifications = { navController.navigate(Screen.Notifications.route) { launchSingleTop = true } },
                onNavigateToDeveloperConsole = {
                    navController.navigate(Screen.DeveloperConsole.route)
                },
                onNavigateToManageUsers = { routes ->
                    onMultiRoutes(
                        routes = routes,
                        navController = navController,
                        title = "Manage Students",
                        isColumn = null
                    )
                },
                onNavigateToPortfolio = {
                    navController.navigate(Screen.PersonalSite.route)
                },
                windowSizeClass = windowSizeClass
            )
        }

        composable(Screen.ClearancePortal.route) {
            ClearancePortalScreen(
                url = "https://nodue.gces.net.in/",
                title = "No Due Clearance",
                allowedHost = "gces.net.in",
                onNavigateBack = { navController.popBackStack() },
                showTopBar = false
            )
        }

        composable(
            route = Screen.MessReduction.route,
            arguments = listOf(
                navArgument("url") {
                    type = NavType.StringType
                    defaultValue = "https://messreduction.gces.net.in/"
                }
            )
        ) { backStackEntry ->
            val url = backStackEntry.arguments?.getString("url")
                ?.takeIf { it.isNotBlank() }
                ?: "https://messreduction.gces.net.in/"
            ClearancePortalScreen(
                url = url,
                title = "Mess Reduction",
                allowedHost = "gces.net.in",
                onNavigateBack = { navController.popBackStack() },
                showTopBar = false
            )
        }

        composable(
            route = Screen.Outpass.route,
            arguments = listOf(
                navArgument("url") {
                    type = NavType.StringType
                    defaultValue = "https://outpass.gces.net.in/"
                }
            )
        ) { backStackEntry ->
            val url = backStackEntry.arguments?.getString("url")
                ?.takeIf { it.isNotBlank() }
                ?: "https://outpass.gces.net.in/"
            ClearancePortalScreen(
                url = url,
                title = "Outpass",
                allowedHost = "gces.net.in",
                onNavigateBack = { navController.popBackStack() },
                showTopBar = false,
                padSystemBars = true
            )
        }

        composable(Screen.MessReductionStudent.route) {
            com.barath.gceshostel.ui.screen.messreduction.MessReductionScreen(
                onNavigateBack = { navController.popBackStack() },
                onShowToast = onShowToast
            )
        }

        composable(Screen.PersonalSite.route) {
            ClearancePortalScreen(
                url = "https://3dbarath.github.io/",
                title = "Developer's Page",
                allowedHost = "github.io",
                onNavigateBack = { navController.popBackStack() },
                showTopBar = false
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
                onNavigateToDeveloperConsole = {
                    navController.navigate(Screen.DeveloperConsole.route)
                },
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
            ReviewAnalyticsRoute(windowSizeClass = windowSizeClass, onReview = { meal ->
                navController.navigate(Screen.AddReview.createRoute(meal)) { launchSingleTop = true }
            })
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
            TokenRoute(
                onShowToast = onShowToast,
                onOpenHistory = { navController.navigate(Screen.TokenHistory.route) }
            )
        }

        composable(Screen.TokenHistory.route) {
            TokenHistoryRoute()
        }

        /* TODO FUTURE RELEASE
        composable(Screen.Announcement.route) {
            AnnouncementScreen(onShowToast = onShowToast)
        }
         */
         
        composable(Screen.Room.route) {
            com.barath.gceshostel.ui.screen.room.RoomUpdateScreen(
                gate = false,
                onOpenInbox = { navController.navigate(Screen.Notifications.route) { launchSingleTop = true } },
                onBack = { navController.popBackStack() },
                onShowToast = onShowToast
            )
        }

        composable(Screen.Notifications.route) {
            com.barath.gceshostel.ui.screen.room.InboxScreen(
                onBack = { navController.popBackStack() },
                onOpenLink = { link ->
                    val target = when (link) {
                        "room" -> Screen.Room.route
                        "menu" -> Screen.Menu.route
                        "token" -> Screen.Token.route
                        "mess_reduction" -> Screen.MessReductionStudent.route
                        else -> null
                    }
                    target?.let { navController.navigate(it) { launchSingleTop = true } }
                }
            )
        }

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

/**
 * Computes the navigation direction for bottom-bar tab switching.
 * Returns -1 (moving left), 0 (not a bottom-bar transition), or 1 (moving right).
 */
private fun bottomBarNavDirection(
    initialState: androidx.navigation.NavBackStackEntry,
    targetState: androidx.navigation.NavBackStackEntry,
    bottomBarRoutes: List<String>
): Int {
    val initialIdx = bottomBarRoutes.indexOf(initialState.destination.route)
    val targetIdx = bottomBarRoutes.indexOf(targetState.destination.route)
    if (initialIdx == -1 || targetIdx == -1 || initialIdx == targetIdx) return 0
    return if (targetIdx > initialIdx) 1 else -1
}

fun onMultiRoutes(
    routes: List<String>,
    title: String = "Multi Screen",
    isColumn: Boolean? = null,
    navController: NavHostController
) {
    val topLevelRoutes = setOf(Screen.Home.route, Screen.Analytics.route, Screen.Profile.route)
    if (routes.size > 1) {
        navController.navigate(
            Screen.MultiView.createRoute(routes, title = title, isColumn = isColumn)
        )
    } else if (routes.isNotEmpty()) {
        val target = routes[0]
        if (target in topLevelRoutes) {
            if (navController.currentBackStackEntry?.destination?.route == target) return
            if (target == Screen.Home.route) {
                if (!navController.popBackStack(Screen.Home.route, inclusive = false, saveState = true)) {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            } else {
                val homeExists = runCatching { navController.getBackStackEntry(Screen.Home.route) }.isSuccess
                navController.navigate(target) {
                    if (homeExists) {
                        popUpTo(Screen.Home.route) { saveState = true }
                    } else {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        } else {
            navController.navigate(target)
        }
    } else {
        throw InvalidParameterException()
    }
}
