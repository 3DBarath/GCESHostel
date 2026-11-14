package com.barath.gceshostel.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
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
import kotlinx.coroutines.withContext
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

        val appContext = context.applicationContext
        val stars = "★".repeat(rating)

        // Instantly dismiss notification so drawer interaction feels snappy and responsive
        NotificationHelper.cancelMealReviewNotification(appContext, date, mealTime)

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val userId = sessionManager.getUserId()
                if (userId == null) {
                    Log.w("MealReview", "Not logged in, discarding rating request")
                    withContext(Dispatchers.Main) {
                        Toast.makeText(appContext, "Please log in to submit reviews", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    val result = safeApiMessage {
                        apiService.submitReview(ReviewRequest(userId, mealTime, date, rating))
                    }
                    if (result.isSuccess) {
                        // Persist locally so in-app Review screen shows "already reviewed" and blocks duplicate submission
                        try { sessionManager.setReviewed(mealTime, date) } catch (_: Exception) { }
                        try { sessionManager.invalidateAnalytics() } catch (_: Exception) { }
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                appContext,
                                "Thanks! Rated $stars ($rating/5) for ${mealTime.lowercase()}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } else if (result.exceptionOrNull()?.message?.contains("already", ignoreCase = true) == true) {
                        // Sync local flag even when server says duplicate — prevents in-app re-entry
                        try { sessionManager.setReviewed(mealTime, date) } catch (_: Exception) { }
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                appContext,
                                "You've already rated this meal!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } else {
                        val errMsg = result.exceptionOrNull()?.message ?: "Unknown error"
                        Log.e("MealReview", "Rating submit failed: $errMsg")
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                appContext,
                                "Failed to submit rating. Tap to retry in app.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        // Re-display review notification so the user can retry
                        NotificationHelper.showMealReviewNotification(appContext, mealTime, date)
                    }
                }
            } catch (e: Exception) {
                runCatching {
                    FirebaseCrashlytics.getInstance().log("MealReview: Failed to submit rating from notification")
                    FirebaseCrashlytics.getInstance().recordException(e)
                }
                Log.e("MealReview", "Error submitting rating", e)
                withContext(Dispatchers.Main) {
                    Toast.makeText(appContext, "Error submitting rating.", Toast.LENGTH_SHORT).show()
                }
                NotificationHelper.showMealReviewNotification(appContext, mealTime, date)
            } finally {
                pending.finish()
            }
        }
    }
}
