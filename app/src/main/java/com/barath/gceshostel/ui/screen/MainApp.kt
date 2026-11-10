package com.barath.gceshostel.ui.screen

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.font.FontWeight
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
import com.barath.gceshostel.ui.viewmodel.MainViewModel

val LocalInnerPadding = compositionLocalOf { PaddingValues(0.dp) }
val LocalOnBack = compositionLocalOf { {} }


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(
    windowSizeClass: WindowSizeClass,
    deepLinkDestination: String? = null
) {
    val viewmodel: MainViewModel = hiltViewModel()
    val startDestination by viewmodel.startDestination.collectAsStateWithLifecycle()
    val user by viewmodel.user.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val context = LocalContext.current

    // Defer ViewModel initialization so it doesn't block the first frame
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

    val onShowToast: (String) -> Unit = remember(context) {
        { message -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
    }


    var showProfileDialog by remember { mutableStateOf(false) }
    LaunchedEffect(user) {
        val currentUser = user
        if (currentUser is Student && currentUser.isProfileComplete == false) {
            showProfileDialog = true
        }
    }

    // Deep links (FCM "screen" data / TARGET_SCREEN extra) are routed here. We must wait
    // until the NavHost has actually attached its graph before navigating — otherwise we
    // hit "Navigation graph has not been set". We check navController.graph != null and
    // currentBackStackEntry != null to guarantee the graph is attached before navigating.
    var consumedDeepLink by remember(deepLinkDestination) { mutableStateOf<String?>(null) }
    LaunchedEffect(deepLinkDestination, currentBackStackEntry) {
        val dest = deepLinkDestination
        if (dest != null && dest != consumedDeepLink && currentBackStackEntry != null) {
            try {
                navController.navigate(dest)
                consumedDeepLink = dest
            } catch (e: Exception) {
                android.util.Log.e("MainApp", "Failed to navigate to deep link destination: $dest", e)
            }
        }
    }

    // React to session termination: MainViewModel.startDestination is isLogged+isExpired
    // combined (Login vs SessionExpired vs Home). NavHost's startDestination is
    // immutable, so we navigate imperatively. The SessionExpired destination is
    // the _real_ expiry UI — ProfileRoute's null-user fallback is kept only as
    // a legacy guard and now auto-redirects.
    var previousDestination by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(startDestination) {
        val dest = startDestination ?: return@LaunchedEffect
        val prev = previousDestination
        if (prev == null) {
            previousDestination = dest
            return@LaunchedEffect // cold start — NavHost already has correct start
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
        // Guard: graph must be attached (process recreation race with AppLifecycleObserver).
        // Don't advance previousDestination so the transition retries next frame.
        if (navController.currentBackStackEntry == null) return@LaunchedEffect
        previousDestination = dest
        navController.navigate(dest) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    val isExpanded = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

    if (startDestination != null) {
        Row(Modifier.fillMaxSize()) {
            if (isExpanded) {
                AppNavRail(
                    isVisible = currentRoute in showBottomBar,
                    currentRoute = currentRoute ?: startDestination!!,
                    user = user,
                    onNav = onNavBottomBar
                )
            }

            Scaffold(
                bottomBar = {
                    if (!isExpanded) {
                        AppBottomBar(
                            isVisible = currentRoute in showBottomBar,
                            currentRoute = currentRoute ?: startDestination!!,
                            user = user,
                            onNav = onNavBottomBar
                        )
                    }
                },
            ) { innerPadding ->
                RateLimitIndicator()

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
            }
        }
    } else {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
    }
}

private val DockCapsuleShape = RoundedCornerShape(100.dp)

@Composable
fun AppBottomBar(isVisible: Boolean, currentRoute: String, user: User?, onNav: (String) -> Unit) {
    FloatingHostelDock(
        isVisible = isVisible,
        currentRoute = currentRoute,
        user = user,
        onNav = onNav
    )
}

/**
 * Shared Floating Capsule Navigation Dock.
 * - Floating CardPure container (CapsuleShape, 68dp height, 20dp horizontal margin, 12dp bottom offset, 1.5dp white border, soft ambient shadow).
 * - Sliding ActivePillBg capsule behind the active destination driven by spring physics (dampingRatio = 0.72f, stiffness = 480f).
 * - Spring translation offset evaluated strictly in graphicsLayer to eliminate relayouts.
 */
@Composable
fun FloatingHostelDock(
    isVisible: Boolean,
    currentRoute: String,
    user: User?,
    onNav: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current

    val items = remember(user) {
        listOf(
            Triple(Screen.Home.route, "Home", Icons.Rounded.Home),
            Triple(Screen.Analytics.route, "Review", Icons.Rounded.Reviews),
            Triple(Screen.Profile.route, "Profile", Icons.Rounded.Person)
        )
    }

    val activeIndex = items.indexOfFirst { it.first == currentRoute }.coerceAtLeast(0)
    val animatedIndex = remember { Animatable(activeIndex.toFloat()) }

    LaunchedEffect(activeIndex) {
        animatedIndex.animateTo(
            targetValue = activeIndex.toFloat(),
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = 480f
            )
        )
    }

    AnimatedVisibility(visible = isVisible) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp)
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = DockCapsuleShape,
                        ambientColor = tokens.brandPrimary.copy(alpha = 0.08f),
                        spotColor = tokens.brandPrimary.copy(alpha = 0.12f)
                    )
                    .border(
                        width = 1.5.dp,
                        color = Color.White.copy(alpha = 0.9f),
                        shape = DockCapsuleShape
                    ),
                shape = DockCapsuleShape,
                color = tokens.cardSurface
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                ) {
                    // Sliding Active Pill Capsule
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(1f / items.size)
                            .graphicsLayer {
                                translationX = animatedIndex.value * size.width
                            }
                            .clip(DockCapsuleShape)
                            .background(tokens.brandContainerActive)
                    )

                    // Navigation Destinations Row
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEachIndexed { index, (screen, name, icon) ->
                            val isSelected = activeIndex == index
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(DockCapsuleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onNav(screen) },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = name,
                                        tint = if (isSelected) tokens.brandPrimary else tokens.subtitleInk,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = name,
                                        style = androidx.compose.ui.text.TextStyle(
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) tokens.brandPrimary else tokens.subtitleInk
                                        )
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
    AnimatedVisibility(visible = isVisible) {
        NavigationRail(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            val items = remember(user) {
                listOf(
                    Triple(Screen.Home.route, "Home", Icons.Rounded.Home),
                    Triple(Screen.Analytics.route, "Review", Icons.Rounded.Reviews),
                    Triple(Screen.Profile.route, "Profile", Icons.Rounded.Person)
                )
            }
            Spacer(Modifier.weight(1f))
            items.forEach { (screen, name, icon) ->
                NavigationRailItem(
                    selected = screen == currentRoute,
                    onClick = { onNav(screen) },
                    icon = { Icon(icon, name) },
                    label = { Text(name) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = Color.Transparent
                    )
                )
                Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.weight(1f))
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
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = actions,
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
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
