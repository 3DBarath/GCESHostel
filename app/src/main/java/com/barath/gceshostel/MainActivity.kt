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
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.barath.gceshostel.ui.screen.MainApp
import com.barath.gceshostel.ui.theme.CircularRevealOverlay
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.ThemeTransitionController
import com.barath.gceshostel.ui.util.DisabledUserOverlay
import com.barath.gceshostel.ui.viewmodel.MainViewModel
import com.barath.gceshostel.utils.NotificationHelper
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** Notifications on for this app (the permission on Android 13+, and not switched off in settings). */
    private var notificationsOn by mutableStateOf(true)

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _: Boolean ->
        checkPermissionStatus()
    }

    private val viewModel: MainViewModel by viewModels()
    
    private val isTestLab by lazy {
        android.provider.Settings.System.getString(contentResolver, "firebase.test.lab") == "true"
    }



    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)



        NotificationHelper.createNotificationChannel(this)
        notificationSubscribe()
        checkPermissionStatus()
        // Ask once when the app opens; after that the gate's button asks again or opens settings.
        if (savedInstanceState == null && !notificationsOn && !isTestLab) askForNotifications()

        enableEdgeToEdge()
        setContent {
            val systemStatus by viewModel.systemStatus.collectAsStateWithLifecycle()
            val themeOverride by viewModel.themeOverride.collectAsStateWithLifecycle()
            val user by viewModel.user.collectAsStateWithLifecycle()
            val isFemale = when (val u = user) {
                is com.barath.common.data.Student -> u.gender == com.barath.common.data.Gender.FEMALE
                is com.barath.common.data.Staff -> u.gender == com.barath.common.data.Gender.FEMALE
                else -> false
            }
            val isDevAdmin =
                (user as? com.barath.common.data.Student)?.admin_level == com.barath.common.data.AdminLevel.DEV_ADMIN
            val isAdmin =
                (user as? com.barath.common.data.Student)?.admin_level in listOf(com.barath.common.data.AdminLevel.DEV_ADMIN, com.barath.common.data.AdminLevel.HEAD,com.barath.common.data.AdminLevel.HEAD_DEPT)
            val isUserEnabled by viewModel.isUserEnabled.collectAsStateWithLifecycle()
            val disabledUntil by viewModel.disabledUntil.collectAsStateWithLifecycle()
            val disableReason by viewModel.disableReason.collectAsStateWithLifecycle()
            val isMaintenanceTime by viewModel.isMaintenanceTime.collectAsStateWithLifecycle()
            val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
            val roomUpdateRequired by viewModel.roomUpdateRequired.collectAsStateWithLifecycle()
            val phoneRequired by viewModel.phoneRequired.collectAsStateWithLifecycle()

            val windowSizeClass = calculateWindowSizeClass(this)

            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f)) {
                        com.barath.gceshostel.ui.update.UpdateWrapper {
                            val finalIsFemale = when (val t = themeOverride) {
                                com.barath.gceshostel.ui.theme.ThemeOverride.ForceFemaleLight,
                                com.barath.gceshostel.ui.theme.ThemeOverride.ForceFemaleDark -> true

                                com.barath.gceshostel.ui.theme.ThemeOverride.ForceMaleLight,
                                com.barath.gceshostel.ui.theme.ThemeOverride.ForceMaleDark -> false

                                is com.barath.gceshostel.ui.theme.ThemeOverride.CustomTheme -> false
                                com.barath.gceshostel.ui.theme.ThemeOverride.SystemDefault,
                                com.barath.gceshostel.ui.theme.ThemeOverride.ForceLight,
                                com.barath.gceshostel.ui.theme.ThemeOverride.ForceDark -> isFemale
                            }

                            val finalIsDarkTheme = when (val t = themeOverride) {
                                com.barath.gceshostel.ui.theme.ThemeOverride.ForceDark,
                                com.barath.gceshostel.ui.theme.ThemeOverride.ForceFemaleDark,
                                com.barath.gceshostel.ui.theme.ThemeOverride.ForceMaleDark -> true

                                com.barath.gceshostel.ui.theme.ThemeOverride.ForceLight,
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
                                        isAdmin = isAdmin,
                                        isMaintenanceTime = isMaintenanceTime,
                                        isUserEnabled = isUserEnabled,
                                        disableReason = disableReason,
                                        disabledUntil = disabledUntil,
                                        isRefreshing = isRefreshing,
                                        roomUpdateRequired = roomUpdateRequired,
                                        phoneRequired = phoneRequired,
                                        notificationsRequired = !notificationsOn && !isTestLab,
                                        onAllowNotifications = { askForNotifications() },
                                        windowSizeClass = windowSizeClass,
                                        onLogout = { viewModel.logout() },
                                        onRefresh = { viewModel.refreshUserStatus() }
                                    )
                                }

                                if (themeOverride is com.barath.gceshostel.ui.theme.ThemeOverride.CustomTheme) {
                                    val custom = themeOverride as com.barath.gceshostel.ui.theme.ThemeOverride.CustomTheme
                                    GCESHostelTheme(
                                        darkTheme = custom.isDark,
                                        customColorScheme = custom.colorScheme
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
                }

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
        // Back from the phone settings (or notifications switched off meanwhile).
        checkPermissionStatus()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onPause() {
        super.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    private fun checkPermissionStatus() {
        val permitted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        // areNotificationsEnabled is also false when the user switched the app's notifications off in settings.
        notificationsOn = permitted && NotificationManagerCompat.from(this).areNotificationsEnabled()
    }

    /**
     * Shows the system "Allow notifications" popup while Android still offers it (Android 13+:
     * first time, or after one "Don't allow"). Otherwise the system will not show it again,
     * so the app's notification settings open instead.
     */
    private fun askForNotifications() {
        val prefs = getSharedPreferences(NOTIFICATION_PREFS, MODE_PRIVATE)
        val permission = Manifest.permission.POST_NOTIFICATIONS
        val canAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED &&
            (!prefs.getBoolean(KEY_ASKED, false) || shouldShowRequestPermissionRationale(permission))
        if (canAsk) {
            prefs.edit().putBoolean(KEY_ASKED, true).apply()
            requestPermissionLauncher.launch(permission)
        } else {
            openNotificationSettings()
        }
    }

    private fun openNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", packageName, null))
        }
        runCatching { startActivity(intent) }.onFailure {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", packageName, null)))
        }
    }

    private companion object {
        const val NOTIFICATION_PREFS = "notification_gate"
        const val KEY_ASKED = "asked_post_notifications"
    }
}

fun notificationSubscribe() {
    runCatching {
        com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("menu_updates").addOnFailureListener {
            runCatching { com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(it) }
        }
        com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("announcements_all").addOnFailureListener {
            runCatching { com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(it) }
        }
    }
}

@Composable
private fun AppContent(
    systemStatus: com.barath.common.dto.SystemStatusResponse?,
    isDevAdmin: Boolean,
    isAdmin: Boolean,
    isMaintenanceTime: Boolean,
    isUserEnabled: Boolean,
    disableReason: String?,
    disabledUntil: String?,
    isRefreshing: Boolean,
    roomUpdateRequired: Boolean,
    phoneRequired: Boolean,
    notificationsRequired: Boolean,
    onAllowNotifications: () -> Unit,
    windowSizeClass: androidx.compose.material3.windowsizeclass.WindowSizeClass,
    onLogout: () -> Unit,
    onRefresh: () -> Unit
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

        // Notices, menu changes and mess reduction decisions reach students only as
        // notifications, so the app stays closed while they are off for this app.
        notificationsRequired -> {
            com.barath.gceshostel.ui.screen.notification.NotificationGateScreen(onAllow = onAllowNotifications)
        }

        isMaintenanceTime && !isAdmin -> {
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

        // The server requires the room number for the new academic period. Not a navigation
        // route, so the back button cannot leave it; the server refuses other requests meanwhile.
        // The hostel office needs a mobile number to reach the student. Same rule as the room:
        // not a route, so Back cannot leave it, and the server refuses other requests meanwhile.
        phoneRequired -> {
            com.barath.gceshostel.ui.screen.contact.PhoneGateScreen(onLogout = onLogout)
        }

        roomUpdateRequired -> {
            com.barath.gceshostel.ui.screen.room.RoomGateHost(onLogout = onLogout)
        }

        else -> {
            MainApp(
                windowSizeClass = windowSizeClass,
                deepLinkDestination = targetScreen
            )
        }
    }
}