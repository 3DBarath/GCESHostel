package com.barath.gceshostel.ui.screen

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Reviews
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.barath.common.data.Student
import com.barath.common.data.User
import com.barath.gceshostel.NavGraph
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.components.RateLimitIndicator
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

val LocalInnerPadding = compositionLocalOf { PaddingValues(0.dp) }
val LocalOnBack = compositionLocalOf { {} }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(
    windowSizeClass: WindowSizeClass,
    deepLinkDestination: String? = null
) {
    val tokens = LocalHostelTokens.current
    val viewmodel: MainViewModel = hiltViewModel()
    val startDestination by viewmodel.startDestination.collectAsStateWithLifecycle()
    val user by viewmodel.user.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewmodel.initialize()
    }

    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route

    val showBottomBar = remember {
        listOf(
            Screen.Home.route,
            Screen.Profile.route,
            Screen.Analytics.route
        )
    }

    val onBack: () -> Unit = remember(navController) {
        {
            navController.navigateUp()
        }
    }

    val onNavBottomBar: (String) -> Unit = remember(navController) {
        { route -> navController.navigateSingleTopTo(route) }
    }

    val onShowToast: (String) -> Unit = remember(snackbarHostState, coroutineScope) {
        { message ->
            coroutineScope.launch {
                showHostelSnackbar(
                    snackbarHostState = snackbarHostState,
                    message = message
                )
            }
        }
    }

    var showProfileDialog by remember { mutableStateOf(false) }
    LaunchedEffect(user) {
        val currentUser = user
        if (currentUser is Student && currentUser.isProfileComplete == false) {
            showProfileDialog = true
        }
    }
    LaunchedEffect(showProfileDialog, currentRoute) {
        if (showProfileDialog && currentRoute != null &&
            currentRoute != Screen.Onboarding.route &&
            currentRoute != Screen.Login.route
        ) {
            showProfileDialog = false
            navController.navigate(Screen.Onboarding.route) {
                launchSingleTop = true
            }
        }
    }

    var consumedDeepLink by remember(deepLinkDestination) { mutableStateOf<String?>(null) }
    LaunchedEffect(deepLinkDestination, currentBackStackEntry) {
        val dest = deepLinkDestination
        if (dest != null && dest != consumedDeepLink && currentBackStackEntry != null) {
            // A staff notice from Mess Reduction or Outpass opens that website, signed in.
            if (dest == MainViewModel.STAFF_OPEN_MESS_REDUCTION || dest == MainViewModel.STAFF_OPEN_OUTPASS) {
                consumedDeepLink = dest
                val url = viewmodel.staffPortalUrl(dest)
                val target = when {
                    url == null -> Screen.Notifications.route
                    dest == MainViewModel.STAFF_OPEN_OUTPASS -> Screen.Outpass.createRoute(url)
                    else -> Screen.MessReduction.createRoute(url)
                }
                navController.navigate(target) {
                    launchSingleTop = true
                }
                return@LaunchedEffect
            }
            try {
                navController.navigate(dest)
                consumedDeepLink = dest
            } catch (e: Exception) {
                android.util.Log.e("MainApp", "Failed to navigate to deep link destination: $dest", e)
            }
        }
    }

    var previousDestination by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(startDestination) {
        val dest = startDestination ?: return@LaunchedEffect
        val prev = previousDestination
        if (prev == null) {
            previousDestination = dest
            return@LaunchedEffect
        }
        if (prev == dest) return@LaunchedEffect
        if (dest != Screen.Login.route && dest != Screen.SessionExpired.route) {
            previousDestination = dest
            return@LaunchedEffect
        }
        val current = navController.currentDestination?.route
        if (current == dest) {
            previousDestination = dest
            return@LaunchedEffect
        }
        if (navController.currentBackStackEntry == null) return@LaunchedEffect
        previousDestination = dest
        navController.navigate(dest) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    val isExpanded = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

    if (startDestination != null) {
        Row(
            Modifier
                .fillMaxSize()
                .background(tokens.canvasBg)
        ) {
            if (isExpanded) {
                AppNavRail(
                    isVisible = currentRoute in showBottomBar,
                    currentRoute = currentRoute ?: startDestination!!,
                    user = user,
                    onNav = onNavBottomBar
                )
            }

            Scaffold(
                containerColor = tokens.canvasBg,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!isExpanded) {
                        AppBottomBar(
                            isVisible = currentRoute in showBottomBar,
                            currentRoute = currentRoute ?: startDestination!!,
                            user = user,
                            onNav = onNavBottomBar
                        )
                    }
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize()) {
                    CompositionLocalProvider(
                        LocalInnerPadding provides innerPadding,
                        LocalOnBack provides onBack
                    ) {
                        NavGraph(
                            navController = navController,
                            startDestination = startDestination!!,
                            onShowToast = onShowToast,
                            windowSizeClass = windowSizeClass
                        )
                    }

                    val isDockVisible = currentRoute in showBottomBar
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = innerPadding.calculateBottomPadding())
                            .then(if (isDockVisible) Modifier else Modifier.navigationBarsPadding())
                            .imePadding()
                            .padding(bottom = 8.dp)
                    ) {
                        RateLimitIndicator()
                    }
                }
            }
        }
    } else {
        Box(
            Modifier
                .fillMaxSize()
                .background(tokens.canvasBg)
        )
    }
}

@Composable
fun AppBottomBar(isVisible: Boolean, currentRoute: String, user: User?, onNav: (String) -> Unit) {
    FloatingHostelDock(
        isVisible = isVisible,
        currentRoute = currentRoute,
        user = user,
        onNav = onNav
    )
}

private val DOCK_NAV_ITEMS by lazy(LazyThreadSafetyMode.NONE) {
    listOf(
        Triple(Screen.Home.route, "Home", Icons.Rounded.Home),
        Triple(Screen.Analytics.route, "Review", Icons.Rounded.Reviews),
        Triple(Screen.Profile.route, "Profile", Icons.Rounded.Person)
    )
}

/**
 * Shared Floating Capsule Navigation Dock.
 * Clean theme-coherent cardSurface + cardBorder (works seamlessly in Light, Dark, and Custom themes),
 * sliding active pill indicator, 64dp height, proper Material ripple, and >=48dp touch slots.
 */
@Composable
fun FloatingHostelDock(
    isVisible: Boolean,
    currentRoute: String,
    user: User?,
    onNav: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val screenWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val showIcons = (minOf(screenWidth - 40, 440) - 10) / 3 >= 34 + 50 * fontScale
    val tokens = LocalHostelTokens.current
    val items = DOCK_NAV_ITEMS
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

    val activeIndex = items.indexOfFirst { it.first == currentRoute }.coerceAtLeast(0)
    val animatedIndex = remember { Animatable(activeIndex.toFloat()) }

    LaunchedEffect(activeIndex, reducedMotion) {
        if (reducedMotion) {
            animatedIndex.snapTo(activeIndex.toFloat())
        } else {
            animatedIndex.animateTo(
                targetValue = activeIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = 460f
                )
            )
        }
    }

    AnimatedVisibility(visible = isVisible) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 60.dp),
                shape = ShapePill,
                color = tokens.cardSurface,
                tonalElevation = 3.dp,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, tokens.cardBorder)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(1f / items.size)
                            .graphicsLayer {
                                translationX = animatedIndex.value * size.width
                            }
                            .clip(ShapePill)
                            .background(tokens.brandContainerActive)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEachIndexed { index, (screen, name, icon) ->
                            val isSelected = activeIndex == index
                            val contentTint = if (isSelected) {
                                tokens.onBrandContainerActive
                            } else {
                                tokens.subtitleInk
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 50.dp)
                                    .clip(ShapePill)
                                    .testTag("nav_dock_$screen")
                                    .clickable(role = Role.Tab) { onNav(screen) }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (showIcons) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = contentTint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = contentTint,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppNavRail(isVisible: Boolean, currentRoute: String, user: User?, onNav: (String) -> Unit) {
    val tokens = LocalHostelTokens.current
    AnimatedVisibility(visible = isVisible) {
        NavigationRail(
            containerColor = tokens.cardSurface,
            contentColor = tokens.headingInk
        ) {
            val items = DOCK_NAV_ITEMS
            Spacer(Modifier.weight(1f))
            items.forEach { (screen, name, icon) ->
                NavigationRailItem(
                    selected = screen == currentRoute,
                    onClick = { onNav(screen) },
                    icon = { Icon(icon, name) },
                    label = {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    modifier = Modifier.testTag("nav_rail_$screen"),
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = tokens.onBrandContainerActive,
                        selectedTextColor = tokens.brandPrimary,
                        indicatorColor = tokens.brandContainerActive,
                        unselectedIconColor = tokens.subtitleInk,
                        unselectedTextColor = tokens.subtitleInk
                    )
                )
                Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

suspend fun showHostelSnackbar(
    snackbarHostState: SnackbarHostState,
    message: String,
    actionLabel: String? = null
): SnackbarResult {
    snackbarHostState.currentSnackbarData?.dismiss()
    return snackbarHostState.showSnackbar(
        message = message,
        actionLabel = actionLabel,
        duration = if (actionLabel != null) SnackbarDuration.Indefinite else SnackbarDuration.Short
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavBackTopBar(
    title: String,
    onNavBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
): @Composable (() -> Unit) {
    return {
        com.barath.gceshostel.ui.components.HostelTopBar(
            title = title,
            onNavBack = onNavBack,
            actions = actions
        )
    }
}

private fun NavHostController.navigateSingleTopTo(route: String) {
    if (currentBackStackEntry?.destination?.route == route) return

    if (route == Screen.Home.route) {
        val poppedToHome = popBackStack(
            route = Screen.Home.route,
            inclusive = false,
            saveState = true
        )
        if (poppedToHome) return

        navigate(route = Screen.Home.route) {
            popUpTo(0) {
                inclusive = true
            }
            launchSingleTop = true
        }
        return
    }

    val homeExists = runCatching { getBackStackEntry(Screen.Home.route) }.isSuccess
    navigate(route = route) {
        if (homeExists) {
            popUpTo(Screen.Home.route) {
                saveState = true
            }
        } else {
            popUpTo(this@navigateSingleTopTo.graph.startDestinationId) {
                saveState = true
            }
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
