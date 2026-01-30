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
        
        // Sync with server if user is logged in
        CoroutineScope(Dispatchers.IO).launch {
             try {
                 // We need to handle authentication headers. 
                 // If ApiService uses an interceptor that reads from SessionManager, this just works.
                 // Otherwise we might need to manually ensure we are logged in.
                 apiService.updateFcmToken(FcmTokenRequest(token))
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

        // Show local notification using NotificationManager
        // For now, listing the TODO:
        // NotificationHelper.showNotification(applicationContext, title, body)
    }
}
