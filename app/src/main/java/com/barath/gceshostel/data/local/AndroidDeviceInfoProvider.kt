package com.barath.gceshostel.data.local

import android.content.Context
import android.provider.Settings
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import dagger.hilt.android.qualifiers.ApplicationContext

/**
 * Provides stable device ID — ANDROID_ID or persisted UUID fallback.
 */
@Singleton
class AndroidDeviceInfoProvider @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun getDeviceId(): String {
        val sharedPrefs = context.getSharedPreferences("device_prefs", Context.MODE_PRIVATE)

        val storedDeviceId = sharedPrefs.getString("device_id", null)
        if (!storedDeviceId.isNullOrBlank()) {
            return storedDeviceId
        }

        val androidId = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        } catch (e: Exception) {
            runCatching {
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().log("Hardware: Failed to retrieve Settings.Secure.ANDROID_ID")
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
            }
            null
        }

        val deviceId = if (!androidId.isNullOrBlank() && androidId != "9774d56d682e549c") {
            "android_$androidId"
        } else {
            "uuid_${UUID.randomUUID()}"
        }

        sharedPrefs.edit().putString("device_id", deviceId).apply()
        return deviceId
    }
}
