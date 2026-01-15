package com.barath.gceshostel.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Reviews
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.barath.common.data.Admin
import com.barath.common.data.Staff
import com.barath.common.data.Student
import com.barath.common.data.User
import com.barath.gceshostel.NavGraph
import com.barath.gceshostel.R
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun MainApp() {
    val viewmodel: MainViewModel = hiltViewModel()
    val startDestination by viewmodel.startDestination.collectAsState()
    val user by viewmodel.user.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
//    val currentRoute = navController.currentDestination?.route
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route
    val showBottomBar = listOf(
        Screen.Home.route,
        Screen.Profile.route,
        Screen.Review.route
    )
    if (startDestination != null) {
        Scaffold(
            bottomBar = {
                AppBottomBar(
                    isVisible = currentRoute in showBottomBar,
                    currentRoute = currentRoute ?: startDestination!!,
                    user = user,
                    onNav = { navController.navigateSingleTopTo(it) })
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            NavGraph(
                navController = navController,
                startDestination = startDestination!!,
                innerPadding = innerPadding,
                onShowToast = {
                    scope.launch {
                        snackbarHostState.showSnackbar(message = it)
                    }
                })
        }
    } else {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = "",
                Modifier.fillMaxSize(0.45f)
            )
        }
    }
}


@Composable
fun AppBottomBar(isVisible: Boolean, currentRoute: String, user: User?, onNav: (String) -> Unit) {
    AnimatedVisibility(visible = isVisible) {
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            val items = listOf(
                Triple(Screen.Home.route, "Home", Icons.Default.Home),
                Triple(Screen.Review.route, "Review", Icons.Default.Reviews),
                Triple(Screen.Profile.route, "Profile", Icons.Default.Person)
            )
            user.let {
                when (it) {
                    is Admin -> {}
                    is Student -> {}
                    is Staff -> {}
                    else -> {}
                }
                items.forEach { (screen, name, icon) ->
                    NavigationBarItem(
                        selected = screen == currentRoute,
                        onClick = { onNav(screen) },
                        icon = { Icon(icon, name) },
                        label = { Text(name, style = MaterialTheme.typography.labelMedium) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    )
                }
            }
        }

    }
}

private fun NavHostController.navigateSingleTopTo(route: String) {
    this.navigate(route = route) {
        popUpTo(this@navigateSingleTopTo.graph.startDestinationId) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Preview
@Composable
private fun Bottom() {
    AppBottomBar(
        true, Screen.Home.route, null,
        onNav = TODO()
    )
}
