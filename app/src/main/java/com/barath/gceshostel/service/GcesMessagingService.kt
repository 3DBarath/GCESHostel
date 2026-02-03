package com.barath.gceshostel.service

import android.util.Log
import com.barath.common.dto.FcmTokenRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class GcesMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var apiService: ApiService

    @Inject
    lateinit var sessionManager: SessionManager

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("FCM", "New token: $token")

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val userId = sessionManager.getUserId()
                if (userId != null) {
                    apiService.updateFcmToken(FcmTokenRequest(userId, token))
                    Log.d("FCM", "Token synced for user: $userId")
                } else {
                    Log.w("FCM", "User not logged in, skipping token sync")
                }
            } catch (e: Exception) {
                Log.e("FCM", "Failed to sync token", e)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        Log.d("FCM", "Message received: ${message.data}")

        val title = message.notification?.title ?: message.data["title"] ?: "New Notification"
        val body = message.notification?.body ?: message.data["body"] ?: ""

        // Check for Menu Updates
        if (message.from?.endsWith("/topics/menu_updates") == true || title.contains("Menu", ignoreCase = true)) {
             CoroutineScope(Dispatchers.IO).launch {
                 try {
                     sessionManager.setMenuUpdateNeeded(true)
                     sessionManager.invalidateAnalytics() // Invalidate analytics as menu items might have changed
                     Log.d("FCM", "Menu update flag set to true and analytics invalidated")
                 } catch (e: Exception) {
                     Log.e("FCM", "Failed to set menu update flag", e)
                 }
             }
        }

        // Show local notification using NotificationManager
        val screen = message.data["screen"]
        com.barath.gceshostel.utils.NotificationHelper.showNotification(applicationContext, title, body, screen)
    }
}
