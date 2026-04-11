package com.barath.gceshostel

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.barath.gceshostel.ui.components.BannerAdView
import com.barath.gceshostel.ui.screen.MainApp
import com.barath.gceshostel.ui.theme.CircularRevealOverlay
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.ThemeTransitionController
import com.barath.gceshostel.ui.util.DisabledUserOverlay
import com.barath.gceshostel.ui.viewmodel.MainViewModel
import com.barath.gceshostel.utils.NotificationHelper
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private var hasNotificationPermission by mutableStateOf(false)

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        hasNotificationPermission = isGranted
    }

    private val viewModel: MainViewModel by viewModels()
    
    private val isTestLab by lazy {
        android.provider.Settings.System.getString(contentResolver, "firebase.test.lab") == "true"
    }

    @javax.inject.Inject
    lateinit var appOpenAdManager: com.barath.gceshostel.ads.AppOpenAdManager

    // AdView lives at Activity level — completely outside Compose's lifecycle
    private lateinit var adView: AdView

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Create AdView before setContent — Compose never owns this object
        adView = AdView(this).apply {
            setAdSize(AdSize.BANNER)
//            adUnitId = "ca-app-pub-3940256099942544/6300978111" this is test
            adUnitId = "ca-app-pub-2740473542426336/8263741279"
        }

        // Initialize SDK on a background thread to prevent UI stutter/lag
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            MobileAds.initialize(this@MainActivity) {
                if (!isTestLab) {
                    launch(kotlinx.coroutines.Dispatchers.Main) {
                        adView.loadAd(AdRequest.Builder().build())
                    }
                }
            }
        }

        NotificationHelper.createNotificationChannel(this)
        notificationSubscribe()
        checkPermissionStatus()

        enableEdgeToEdge()
        setContent {
            val systemStatus by viewModel.systemStatus.collectAsStateWithLifecycle()
            val themeOverride by viewModel.themeOverride.collectAsStateWithLifecycle()
            val user by viewModel.user.collectAsStateWithLifecycle()
            val isFemale = (user as? com.barath.common.data.Student)?.gender == com.barath.common.data.Gender.FEMALE
            val isDevAdmin =
                (user as? com.barath.common.data.Student)?.admin_level == com.barath.common.data.AdminLevel.DEV_ADMIN

            val isUserEnabled by viewModel.isUserEnabled.collectAsStateWithLifecycle()
            val disabledUntil by viewModel.disabledUntil.collectAsStateWithLifecycle()
            val disableReason by viewModel.disableReason.collectAsStateWithLifecycle()
            val isMaintenanceTime by viewModel.isMaintenanceTime.collectAsStateWithLifecycle()
            val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

            val windowSizeClass = calculateWindowSizeClass(this)
            
            val adLoadState by appOpenAdManager.adLoadState.collectAsStateWithLifecycle()
            var showSplash by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(true) }
            var hasHandledSplashAd by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            val activity = this@MainActivity

            androidx.compose.runtime.LaunchedEffect(adLoadState) {
                if (isTestLab) {
                    hasHandledSplashAd = true
                    showSplash = false
                    return@LaunchedEffect
                }

                if (!hasHandledSplashAd) {
                    if (adLoadState == com.barath.gceshostel.ads.AdLoadState.LOADED) {
                        hasHandledSplashAd = true
                        appOpenAdManager.showAdIfAvailable(activity, object : com.barath.gceshostel.ads.AppOpenAdManager.OnShowAdCompleteListener {
                            override fun onShowAdComplete() {
                                showSplash = false
                            }
                        })
                    } else if (adLoadState == com.barath.gceshostel.ads.AdLoadState.FAILED) {
                        hasHandledSplashAd = true
                        showSplash = false
                    }
                }
            }

            androidx.compose.runtime.LaunchedEffect(Unit) {
                if (!isTestLab) {
                    kotlinx.coroutines.delay(2000)
                }
                showSplash = false
            }

            Box(modifier = Modifier.fillMaxSize()) {
                androidx.compose.animation.Crossfade(targetState = showSplash, modifier = Modifier.fillMaxSize(), label = "SplashCF") { isSplash ->
                    if (isSplash) {
                        com.barath.gceshostel.ui.theme.GCESHostelTheme(darkTheme = isSystemInDarkTheme()) {
                            com.barath.gceshostel.ui.screen.SplashScreen()
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f)) {
                                com.barath.gceshostel.ui.update.UpdateWrapper {
                                    val finalIsFemale = when (val t = themeOverride) {
                                        com.barath.gceshostel.ui.theme.ThemeOverride.ForceFemaleLight,
                                        com.barath.gceshostel.ui.theme.ThemeOverride.ForceFemaleDark -> true

                                        com.barath.gceshostel.ui.theme.ThemeOverride.ForceMaleLight,
                                        com.barath.gceshostel.ui.theme.ThemeOverride.ForceMaleDark -> false

                                        is com.barath.gceshostel.ui.theme.ThemeOverride.CustomTheme -> false
                                        com.barath.gceshostel.ui.theme.ThemeOverride.SystemDefault -> isFemale
                                    }

                                    val finalIsDarkTheme = when (val t = themeOverride) {
                                        com.barath.gceshostel.ui.theme.ThemeOverride.ForceFemaleDark,
                                        com.barath.gceshostel.ui.theme.ThemeOverride.ForceMaleDark -> true

                                        com.barath.gceshostel.ui.theme.ThemeOverride.ForceFemaleLight,
                                        com.barath.gceshostel.ui.theme.ThemeOverride.ForceMaleLight -> false

                                        is com.barath.gceshostel.ui.theme.ThemeOverride.CustomTheme -> t.isDark
                                        com.barath.gceshostel.ui.theme.ThemeOverride.SystemDefault -> isSystemInDarkTheme()
                                    }

                                    Box(modifier = Modifier.fillMaxSize()) {
                                        val mainAppContent = @Composable {
                                            AppContent(
                                                systemStatus = systemStatus,
                                                isDevAdmin = isDevAdmin,
                                                isMaintenanceTime = isMaintenanceTime,
                                                isUserEnabled = isUserEnabled,
                                                disableReason = disableReason,
                                                disabledUntil = disabledUntil,
                                                hasNotificationPermission = hasNotificationPermission,
                                                isRefreshing = isRefreshing,
                                                windowSizeClass = windowSizeClass,
                                                onLogout = { viewModel.logout() },
                                                onRefresh = { viewModel.refreshUserStatus() },
                                                onGrantNotification = {
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                        requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    }
                                                },
                                                onOpenSettings = { openAppSettings() }
                                            )
                                        }

                                        if (themeOverride is com.barath.gceshostel.ui.theme.ThemeOverride.CustomTheme) {
                                            MaterialTheme(
                                                colorScheme = (themeOverride as com.barath.gceshostel.ui.theme.ThemeOverride.CustomTheme).colorScheme,
                                                typography = com.barath.gceshostel.ui.theme.Typography,
                                                shapes = com.barath.gceshostel.ui.theme.AppShapes
                                            ) {
                                                mainAppContent()
                                            }
                                        } else {
                                            GCESHostelTheme(isFemale = finalIsFemale, darkTheme = finalIsDarkTheme) {
                                                mainAppContent()
                                            }
                                        }
                                    }
                                }
                            }

                            // Pass the Activity-owned AdView directly — Compose just mounts it
                            if (!isTestLab) {
                                BannerAdView(
                                    adView = adView,
                                    modifier = Modifier.navigationBarsPadding()
                                )
                            }
                        }
                    }
                }

                // Global Reveal Overlay — sits at the very root of the content
                if (ThemeTransitionController.isRevealing) {
                    ThemeTransitionController.snapshot?.let { snapshot ->
                        CircularRevealOverlay(
                            snapshot = snapshot,
                            origin = ThemeTransitionController.revealOrigin,
                            revealMode = ThemeTransitionController.revealMode,
                            onRevealFinished = { ThemeTransitionController.endReveal() }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        adView.resume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasNotificationPermission = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    override fun onPause() {
        adView.pause()
        super.onPause()
    }

    override fun onDestroy() {
        adView.destroy()
        super.onDestroy()
    }

    private fun checkPermissionStatus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasNotificationPermission = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

            if (!hasNotificationPermission) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            hasNotificationPermission = true
        }
    }

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        startActivity(intent)
    }
}

fun notificationSubscribe() {
    com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("menu_updates").addOnFailureListener {
        com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(it)
    }
    com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("announcements_all").addOnFailureListener {
        com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(it)
    }
}

@Composable
private fun AppContent(
    systemStatus: com.barath.common.dto.SystemStatusResponse?,
    isDevAdmin: Boolean,
    isMaintenanceTime: Boolean,
    isUserEnabled: Boolean,
    disableReason: String?,
    disabledUntil: String?,
    hasNotificationPermission: Boolean,
    isRefreshing: Boolean,
    windowSizeClass: androidx.compose.material3.windowsizeclass.WindowSizeClass,
    onLogout: () -> Unit,
    onRefresh: () -> Unit,
    onGrantNotification: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val activity = androidx.activity.compose.LocalActivity.current
    val targetScreen = activity?.intent?.getStringExtra("TARGET_SCREEN")
        ?: activity?.intent?.getStringExtra("screen")

    when {
        systemStatus?.isAppLocked == true && !isDevAdmin -> {
            com.barath.gceshostel.ui.screen.UpdateScreen(
                lockMessage = systemStatus.lockMessage,
                onRefresh = onRefresh,
                isRefreshing = isRefreshing
            )
        }

        isMaintenanceTime && !isDevAdmin -> {
            com.barath.gceshostel.ui.screen.MaintenanceScreen()
        }

        !isUserEnabled -> {
            DisabledUserOverlay(
                reason = disableReason,
                disabledUntil = disabledUntil,
                onLogout = onLogout,
                onRefresh = onRefresh,
                isRefreshing = isRefreshing
            )
        }

        hasNotificationPermission -> {
            MainApp(
                windowSizeClass = windowSizeClass,
                deepLinkDestination = targetScreen
            )
        }

        else -> {
            PermissionRequiredScreen(
                onGrantClick = onGrantNotification,
                onOpenSettingsClick = onOpenSettings
            )
        }
    }
}

@Composable
fun PermissionRequiredScreen(
    onGrantClick: () -> Unit,
    onOpenSettingsClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Notifications Required",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "This app requires notifications to alert you about Tokens, Food Count, Community, Hostel Menu updates. You cannot use the app without this permission.",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.height(32.dp))

            Button(onClick = onGrantClick) {
                Text("Allow Notifications")
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Button not working? Enable manually in Settings:",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onOpenSettingsClick) {
                Text("Open Settings")
            }
        }
    }
}