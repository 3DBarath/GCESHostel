package com.barath.gceshostel.ui.screen

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Reviews
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.barath.common.data.Staff
import com.barath.common.data.Student
import com.barath.common.data.User
import com.barath.gceshostel.NavGraph
import com.barath.gceshostel.R
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.components.CompleteProfileDialog
import com.barath.gceshostel.ui.viewmodel.MainViewModel

val LocalInnerPadding = compositionLocalOf { PaddingValues(0.dp) }
val LocalOnBack = compositionLocalOf { {} }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(deepLinkDestination: String? = null) {
    val viewmodel: MainViewModel = hiltViewModel()
    val startDestination by viewmodel.startDestination.collectAsState()
    val user by viewmodel.user.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val context = LocalContext.current
//    val currentRoute = navController.currentDestination?.route
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route
    val showBottomBar = listOf(
        Screen.Home.route,
        Screen.Profile.route,
        Screen.Analytics.route
    )
    val onBack: () -> Unit = remember(navController) {
        {
            navController.navigateUp()
        }
    }
    
    // Check if user needs to complete profile
    var showProfileDialog by remember { mutableStateOf(false) }
    LaunchedEffect(user) {
        val currentUser = user
        if (currentUser is Student && currentUser.isProfileComplete == false) {
            showProfileDialog = true
        }
    }
    
    LaunchedEffect(deepLinkDestination) {
        if (deepLinkDestination == "daily_count") {
             navController.navigate(Screen.Count.route)
        }
    }
    
    if (startDestination != null) {
        Scaffold(
            bottomBar = {
                AppBottomBar(
                    isVisible = currentRoute in showBottomBar,
                    currentRoute = currentRoute ?: startDestination!!,
                    user = user,
                    onNav = { navController.navigateSingleTopTo(it) })
            },
        ) { innerPadding ->
            CompositionLocalProvider(
                LocalInnerPadding provides innerPadding,
                LocalOnBack provides onBack
            ) {
                NavGraph(
                    navController = navController,
                    startDestination = startDestination!!,
                    onShowToast = {
                        Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                    })
            }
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
    
    // Show profile completion dia log if needed
    val currentUser = user
    if (showProfileDialog && currentUser is Student) {
        CompleteProfileDialog(
            userId = currentUser.id,
            onComplete = {
                // Dialog will close automatically, user Flow will update
                showProfileDialog = false
            }
        )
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
                Triple(Screen.Analytics.route, "Verdict", Icons.Default.Reviews),
                Triple(Screen.Profile.route, "Profile", Icons.Default.Person)
            )
            user.let {
                when (it) {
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
                            selectedIconColor = MaterialTheme.colorScheme.tertiary,
                            selectedTextColor = MaterialTheme.colorScheme.tertiary,
                            indicatorColor = Color.White.copy(alpha = 0f)
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavBackTopBar(
    title: String,
    onNavBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
): @Composable (() -> Unit) {
    return {
        CenterAlignedTopAppBar(
            title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                IconButton(onClick = onNavBack) {
                    Icon(imageVector = Icons.Default.ArrowBackIosNew, contentDescription = "Back")
                }
            },
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )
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
        onNav = { }
    )
}
