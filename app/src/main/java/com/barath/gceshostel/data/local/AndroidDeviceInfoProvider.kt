package com.barath.gceshostel.data.local

import android.content.Context
import android.provider.Settings
import com.barath.gceshostel.domain.DeviceInfoProvider
import java.util.UUID
import javax.inject.Inject

/**
 * Android implementation of [DeviceInfoProvider].
 *
 * Lives in the data layer where platform dependencies are acceptable.
 * Uses ANDROID_ID when available and stable, falls back to a persisted UUID.
 * The domain layer sees only the [DeviceInfoProvider] interface — it never
 * knows this class or [Context] exist.
 */
class AndroidDeviceInfoProvider @Inject constructor(
    private val context: Context
) : DeviceInfoProvider {

    override fun getDeviceId(): String {
        val sharedPrefs = context.getSharedPreferences("device_prefs", Context.MODE_PRIVATE)

        val storedDeviceId = sharedPrefs.getString("device_id", null)
        if (!storedDeviceId.isNullOrBlank()) {
            return storedDeviceId
        }

        val androidId = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        } catch (e: Exception) {
            com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().log("Hardware: Failed to retrieve Settings.Secure.ANDROID_ID")
            com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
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
