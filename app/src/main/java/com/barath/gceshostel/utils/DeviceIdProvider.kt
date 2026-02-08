package com.barath.gceshostel.utils

import android.content.Context
import android.provider.Settings
import java.util.*

object DeviceIdProvider {

    /**
     * Gets a unique device identifier.
     * On Android, uses ANDROID_ID which is unique per app installation.
     * Falls back to a randomly generated UUID stored in SharedPreferences.
     */
    fun getDeviceId(context: Context): String {
        val sharedPrefs = context.getSharedPreferences("device_prefs", Context.MODE_PRIVATE)

        // Check if we already have a stored device ID
        val storedDeviceId = sharedPrefs.getString("device_id", null)
        if (!storedDeviceId.isNullOrBlank()) {
            return storedDeviceId
        }

        // Try to get Android ID
        val androidId = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        } catch (e: Exception) {
            null
        }

        val deviceId = if (!androidId.isNullOrBlank() && androidId != "9774d56d682e549c") {
            // Android ID is valid (not the emulator default)
            "android_$androidId"
        } else {
            // Fallback to random UUID
            "uuid_${UUID.randomUUID()}"
        }

        // Store for future use
        sharedPrefs.edit().putString("device_id", deviceId).apply()

        return deviceId
    }
}
