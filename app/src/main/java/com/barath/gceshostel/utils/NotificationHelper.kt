package com.barath.gceshostel.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.barath.common.config.AppConfig
import com.barath.gceshostel.MainActivity
import com.barath.gceshostel.R
import com.google.firebase.messaging.FirebaseMessaging

object NotificationHelper {

    private const val CHANNEL_ID = "gces_hostel_channel"
    private const val CHANNEL_NAME = "GCES Hostel Notifications"

    const val FOOD_REMINDER_NOTIFICATION_ID = 9001
    const val FOOD_REMINDER_ACTION_CONFIRM = "com.barath.gceshostel.FOOD_REMINDER_CONFIRM"
    const val FOOD_REMINDER_ACTION_DISMISS = "com.barath.gceshostel.FOOD_REMINDER_DISMISS"

    const val FCM_TOPIC_ALL = AppConfig.TOPIC_ANNOUNCEMENTS_ALL

    const val EXTRA_MEAL_TIME = "extra_meal_time"
    const val EXTRA_MEAL_DATE = "extra_meal_date"
    const val EXTRA_RATING = "extra_rating"

    fun mealReviewNotificationId(date: String, mealTime: String) = "MEAL_REVIEW_$date$mealTime".hashCode()

    fun showMealReviewNotification(context: Context, mealTime: String, date: String) {
        createNotificationChannel(context)
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("TARGET_SCREEN", "add_review/$mealTime")
        }
        val contentIntent = PendingIntent.getActivity(
            context, mealTime.hashCode(), tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Rate your ${mealTime.lowercase()}")
            .setContentText("How was it? Tap a rating or tap to open review screen (1-5★)")
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        val ratingOptions = listOf(1 to "1★ Poor", 3 to "3★ OK", 5 to "5★ Great")
        for ((rating, label) in ratingOptions) {
            val intent = Intent(context, com.barath.gceshostel.service.MealReviewReceiver::class.java).apply {
                action = "com.barath.gceshostel.SUBMIT_MEAL_RATING"
                putExtra(EXTRA_MEAL_TIME, mealTime)
                putExtra(EXTRA_MEAL_DATE, date)
                putExtra(EXTRA_RATING, rating)
            }
            val actionIntent = PendingIntent.getBroadcast(
                context, (mealTime + date + rating).hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(R.drawable.ic_star, label, actionIntent)
        }

        notificationManager.notify(mealReviewNotificationId(date, mealTime), builder.build())
    }

    fun showMealReviewStatusNotification(
        context: Context,
        mealTime: String,
        date: String,
        statusMessage: String,
        autoCancelTimeoutMs: Long? = null
    ) {
        createNotificationChannel(context)
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("TARGET_SCREEN", "add_review/$mealTime")
        }
        val contentIntent = PendingIntent.getActivity(
            context, mealTime.hashCode(), tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Meal Rating: ${mealTime.lowercase().replaceFirstChar { it.uppercase() }}")
            .setContentText(statusMessage)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (autoCancelTimeoutMs != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setTimeoutAfter(autoCancelTimeoutMs)
        }

        notificationManager.notify(mealReviewNotificationId(date, mealTime), builder.build())
    }

    fun cancelMealReviewNotification(context: Context, date: String, mealTime: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(mealReviewNotificationId(date, mealTime))
    }

    fun showFoodReminderNotification(context: Context, title: String, body: String) {
        createNotificationChannel(context)
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("TARGET_SCREEN", "myStatus")
        }
        val contentIntent = PendingIntent.getActivity(
            context, FOOD_REMINDER_NOTIFICATION_ID, tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val confirmIntent = Intent(context, com.barath.gceshostel.service.FoodReminderReceiver::class.java).apply {
            action = FOOD_REMINDER_ACTION_CONFIRM
        }
        val confirmPending = PendingIntent.getBroadcast(
            context, 9002, confirmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, com.barath.gceshostel.service.FoodReminderReceiver::class.java).apply {
            action = FOOD_REMINDER_ACTION_DISMISS
        }
        val dismissPending = PendingIntent.getBroadcast(
            context, 9003, dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(false)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_LIGHTS)
            .addAction(R.mipmap.ic_launcher, "Confirm Now", confirmPending)
            .addAction(R.mipmap.ic_launcher, "Remind Later", dismissPending)

        // Heads-up + persistent sound/vibration once
        builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))

        notificationManager.notify(FOOD_REMINDER_NOTIFICATION_ID, builder.build())
    }

    fun cancelFoodReminderNotification(context: Context) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(FOOD_REMINDER_NOTIFICATION_ID)
    }

    fun showNotification(context: Context, title: String, body: String, targetScreen: String? = null) {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (targetScreen != null) {
                putExtra("TARGET_SCREEN", targetScreen)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            context, System.currentTimeMillis().toInt(), intent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = CHANNEL_ID
        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val notificationBuilder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setSound(defaultSoundUri)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager


        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            )
            notificationManager.createNotificationChannel(channel)
        }

        notificationManager.notify(System.currentTimeMillis().toInt(), notificationBuilder.build())
    }

    fun subscribeToTopic(topic: String) {
        runCatching {
            FirebaseMessaging.getInstance().subscribeToTopic(topic)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        println("Successfully subscribed to topic: $topic")
                    } else {
                        println("Failed to subscribe to topic: $topic")
                    }
                }
        }
    }

    fun unsubscribeFromTopic(topic: String) {
        runCatching {
            FirebaseMessaging.getInstance().unsubscribeFromTopic(topic)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        println("Successfully unsubscribed from topic: $topic")
                    } else {
                        println("Failed to unsubscribe from topic: $topic")
                    }
                }
        }
    }

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            )
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}
