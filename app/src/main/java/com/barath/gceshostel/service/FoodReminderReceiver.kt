package com.barath.gceshostel.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.barath.gceshostel.utils.NotificationHelper

class FoodReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            NotificationHelper.FOOD_REMINDER_ACTION_CONFIRM -> {
                // Open MyStatus screen - sticky will be cleared after successful confirm inside app
                val launch = Intent(appContext, com.barath.gceshostel.MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra("TARGET_SCREEN", "myStatus")
                }
                appContext.startActivity(launch)
                // Keep sticky until they actually confirm; optionally vibrate to acknowledge tap
            }
            NotificationHelper.FOOD_REMINDER_ACTION_DISMISS -> {
                // Snooze: remove sticky now, server will re-push at next hour (09:00/10:00) if still unverified
                NotificationHelper.cancelFoodReminderNotification(appContext)
            }
        }
    }
}
