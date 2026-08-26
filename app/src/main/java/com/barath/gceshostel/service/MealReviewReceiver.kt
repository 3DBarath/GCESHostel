package com.barath.gceshostel.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.barath.common.dto.ReviewRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.cloud.safeApiMessage
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.utils.NotificationHelper
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MealReviewReceiver : BroadcastReceiver() {

    @Inject
    lateinit var apiService: ApiService

    @Inject
    lateinit var sessionManager: SessionManager

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.barath.gceshostel.SUBMIT_MEAL_RATING") return

        val mealTime = intent.getStringExtra(NotificationHelper.EXTRA_MEAL_TIME) ?: return
        val date = intent.getStringExtra(NotificationHelper.EXTRA_MEAL_DATE) ?: return
        val rating = intent.getIntExtra(NotificationHelper.EXTRA_RATING, 0)
        if (rating !in 1..5) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val userId = sessionManager.getUserId()
                if (userId == null) {
                    Log.w("MealReview", "Not logged in, discarding rating request")
                    NotificationHelper.cancelMealReviewNotification(context, date, mealTime)
                } else {
                    val result = safeApiMessage {
                        apiService.submitReview(ReviewRequest(userId, mealTime, date, rating))
                    }
                    if (result.isSuccess || result.isFailure && result.exceptionOrNull()?.message?.contains("already", ignoreCase = true) == true) {
                        NotificationHelper.cancelMealReviewNotification(context, date, mealTime)
                    } else {
                        // Network/auth failure — keep the notification so the user can retry.
                        Log.e("MealReview", "Rating submit failed: ${result.exceptionOrNull()?.message}")
                    }
                }
            } catch (e: Exception) {
                FirebaseCrashlytics.getInstance().log("MealReview: Failed to submit rating from notification")
                FirebaseCrashlytics.getInstance().recordException(e)
                Log.e("MealReview", "Error submitting rating", e)
            } finally {
                pending.finish()
            }
        }
    }
}
