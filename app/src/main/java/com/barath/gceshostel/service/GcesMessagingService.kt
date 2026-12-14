package com.barath.gceshostel.service

import android.util.Log
import com.barath.common.dto.FcmTokenRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class GcesMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var apiService: ApiService

    @Inject
    lateinit var sessionManager: SessionManager

    private val job = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + job)

    override fun onDestroy() {
        super.onDestroy()
        job.cancel()
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("FCM", "New token: $token")

        serviceScope.launch {
            try {
                val userId = sessionManager.getUserId()
                if (userId != null) {
                    apiService.updateFcmToken(FcmTokenRequest(userId, token))
                    Log.d("FCM", "Token synced for user: $userId")
                } else {
                    Log.w("FCM", "User not logged in, skipping token sync")
                }
            } catch (e: Exception) {
                runCatching {
                    FirebaseCrashlytics.getInstance().log("FCM: Failed to sync token to server")
                    FirebaseCrashlytics.getInstance().recordException(e)
                }
                Log.e("FCM", "Failed to sync token", e)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        Log.d("FCM", "Message received: ${message.data}")


        val action = message.data["action"]
        if (action == "FORCE_LOGOUT" || action == "SESSION_REVOKED") {
            handleForceLogout(message.data["reason"] ?: "Your account has been removed")
            return
        }

        // Notification-centre messages are data only and name their recipient account. On a
        // shared phone the signed-in account may differ: such a message is never shown.
        if (message.data["type"] == "INBOX") {
            serviceScope.launch {
                val signedIn = try { sessionManager.getUserId() } catch (_: Exception) { null }
                val recipient = message.data["recipientId"]
                if (signedIn == null || recipient == null || signedIn != recipient) {
                    Log.d("FCM", "Inbox message not shown: it is not for the account signed in on this device")
                    return@launch
                }
                val screen = message.data["screen"]?.takeIf { it in setOf("room", "notifications", "menu", "token", "mess_reduction", "open_mess_reduction", "open_outpass") } ?: "notifications"
                com.barath.gceshostel.utils.NotificationHelper.showNotification(
                    applicationContext,
                    message.data["title"] ?: "Hostel office",
                    message.data["body"] ?: "",
                    screen
                )
            }
            return
        }

        if (message.data["type"] == "FOOD_REMINDER") {
            val title = message.data["title"] ?: message.notification?.title ?: "Action Required"
            val body = message.data["body"] ?: message.notification?.body ?: "You haven't verified your food status for tomorrow. Please confirm now."
            com.barath.gceshostel.utils.NotificationHelper.showFoodReminderNotification(applicationContext, title, body)
            return
        }

        // Backward compat: legacy server payload still uses notification title "Action Required" without type field
        val legacyTitle = message.notification?.title ?: message.data["title"] ?: ""
        val legacyBody = message.notification?.body ?: message.data["body"] ?: ""
        if (legacyTitle.contains("Action Required", ignoreCase = true) ||
            legacyBody.contains("haven't verified", ignoreCase = true)) {
            com.barath.gceshostel.utils.NotificationHelper.showFoodReminderNotification(
                applicationContext,
                legacyTitle.ifBlank { "Action Required" },
                legacyBody.ifBlank { "You haven't verified your food status for tomorrow. Please confirm now." }
            )
            return
        }

        if (message.data["type"] == "MEAL_REVIEW") {
            serviceScope.launch {
                try {
                    val prefs = try { sessionManager.dataStore.data.firstOrNull() } catch (_: Exception) { null }
                    val isLoggedKey = androidx.datastore.preferences.core.booleanPreferencesKey("is_logged")
                    val legacyKey = androidx.datastore.preferences.core.booleanPreferencesKey("islogged")
                    val attKey = androidx.datastore.preferences.core.booleanPreferencesKey("user_attendance")
                    val enabledKey = androidx.datastore.preferences.core.booleanPreferencesKey("user_enabled")
                    val isLogged: Boolean = prefs?.get(isLoggedKey) ?: prefs?.get(legacyKey) ?: false
                    if (!isLogged) {
                        Log.d("FCM", "Suppressing MEAL_REVIEW: not logged in")
                        return@launch
                    }
                    val att: Boolean? = prefs?.get(attKey)
                    if (att == false) {
                        Log.d("FCM", "Suppressing MEAL_REVIEW: attendance=false")
                        return@launch
                    }
                    val enabled: Boolean? = prefs?.get(enabledKey)
                    if (enabled == false) {
                        Log.d("FCM", "Suppressing MEAL_REVIEW: disabled")
                        return@launch
                    }
                    val mealTime = message.data["mealTime"]
                    val date = message.data["date"]
                    if (mealTime != null && date != null) {
                        com.barath.gceshostel.utils.NotificationHelper.showMealReviewNotification(applicationContext, mealTime, date)
                    }
                } catch (e: Exception) {
                    Log.e("FCM", "Guard check failed, showing anyway", e)
                    val mealTime = message.data["mealTime"]
                    val date = message.data["date"]
                    if (mealTime != null && date != null) {
                        com.barath.gceshostel.utils.NotificationHelper.showMealReviewNotification(applicationContext, mealTime, date)
                    }
                }
            }
            return
        }

        val title = message.notification?.title ?: message.data["title"] ?: "New Notification"
        val body = message.notification?.body ?: message.data["body"] ?: ""


        if (message.from?.endsWith("/topics/menu_updates") == true || title.contains("Menu", ignoreCase = true)) {
            serviceScope.launch {
                try {
                    sessionManager.setMenuUpdateNeeded(true)
                    sessionManager.invalidateAnalytics()
                    Log.d("FCM", "Menu update flag set to true and analytics invalidated")
                } catch (e: Exception) {
                    runCatching {
                        FirebaseCrashlytics.getInstance().log("FCM: Failed to set menu update flag from notification")
                        FirebaseCrashlytics.getInstance().recordException(e)
                    }
                    Log.e("FCM", "Failed to set menu update flag", e)
                }
            }
        }


        if (body.contains("Gate", ignoreCase = true) && (body.contains(
                "Open",
                ignoreCase = true
            ) || body.contains("Closed", ignoreCase = true))
        ) {
            Log.d("FCM", "Skipping Gate error notification: $body")
            return
        }


        if (action == "ACCOUNT_DISABLED" || action == "ACCOUNT_ENABLED") {
            serviceScope.launch {
                val isEnabled = message.data["isEnabled"]?.toBoolean() ?: true
                val disabledUntil = message.data["disabledUntil"]
                val reason = message.data["reason"]
                try {
                    sessionManager.updateUserDisableStatus(isEnabled, disabledUntil, reason)
                    Log.d("FCM", "Updated local user status: enabled=$isEnabled")
                } catch (e: Exception) {
                    runCatching {
                        FirebaseCrashlytics.getInstance().log("FCM: Failed to update local user disable status from notification. isEnabled=$isEnabled, until=$disabledUntil")
                        FirebaseCrashlytics.getInstance().recordException(e)
                    }
                    Log.e("FCM", "Failed to update user status from notification", e)
                }
            }
        }
        
        if (action == "PROMOTION" || action == "PROMOTED") {
            serviceScope.launch {
                val newYear = message.data["newYear"]?.toIntOrNull()
                try {
                    if (newYear != null) {
                        sessionManager.updateUserYear(newYear)
                        Log.d("FCM", "User promoted to year $newYear")
                    }
                } catch (e: Exception) {
                    runCatching {
                        FirebaseCrashlytics.getInstance().log("FCM: Failed to update user year from promotion notification. newYear=$newYear")
                        FirebaseCrashlytics.getInstance().recordException(e)
                    }
                    Log.e("FCM", "Failed to update year from promotion notification", e)
                }
            }
        }

        if (action == "ROLE_UPDATED") {
            serviceScope.launch {
                val newRoleStr = message.data["newRole"]
                try {
                    if (newRoleStr != null) {
                        val newRole = com.barath.common.data.AdminLevel.fromString(newRoleStr)
                        if (newRole != null) {
                            sessionManager.updateUserRole(newRole)
                            Log.d("FCM", "User role updated to $newRoleStr")
                        } else {
                            Log.w("FCM", "Unknown role received: $newRoleStr")
                        }
                    }
                } catch (e: Exception) {
                    runCatching {
                        FirebaseCrashlytics.getInstance().log("FCM: Failed to update user role from notification. newRole=$newRoleStr")
                        FirebaseCrashlytics.getInstance().recordException(e)
                    }
                    Log.e("FCM", "Failed to update role from notification", e)
                }
            }
        }

        if (action == "SYSTEM_STATUS_UPDATE") {
            serviceScope.launch {
                val isAppLocked = message.data["isAppLocked"]?.toBoolean() ?: false
                val lockMessage = message.data["lockMessage"] ?: ""
                try {
                    sessionManager.updateAppLockStatus(isAppLocked, lockMessage)
                    Log.d("FCM", "Updated global system status: locked=$isAppLocked")
                } catch (e: Exception) {
                    runCatching {
                        FirebaseCrashlytics.getInstance().log("FCM: Failed to update global app lock status. isAppLocked=$isAppLocked")
                        FirebaseCrashlytics.getInstance().recordException(e)
                    }
                    Log.e("FCM", "Failed to update system status from notification", e)
                }
            }
        }

        val screen = message.data["screen"]
        // Avoid double-showing if we already handled FOOD_REMINDER above; generic path for other notifications
        if (title.contains("Action Required", ignoreCase = true) && screen == "myStatus") {
            com.barath.gceshostel.utils.NotificationHelper.showFoodReminderNotification(applicationContext, title, body)
        } else {
            com.barath.gceshostel.utils.NotificationHelper.showNotification(applicationContext, title, body, screen)
        }
    }


    private fun handleForceLogout(reason: String) {
        Log.d("FCM", "Handling force logout: $reason")

        serviceScope.launch {
            try {
                sessionManager.expireSession()
                Log.d("FCM", "Session data cleared successfully")

                com.barath.gceshostel.utils.NotificationHelper.showNotification(
                    applicationContext,
                    "Security Alert",
                    reason,
                    "login"
                )

                val intent = android.content.Intent("SESSION_REVOKED").apply {
                    putExtra("message", reason)
                }
                androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(applicationContext).sendBroadcast(intent)

            } catch (e: Exception) {
                runCatching {
                    FirebaseCrashlytics.getInstance().log("FCM: Fatal error during force logout implementation")
                    FirebaseCrashlytics.getInstance().recordException(e)
                }
                Log.e("FCM", "Error during force logout", e)
            }
        }
    }
}
