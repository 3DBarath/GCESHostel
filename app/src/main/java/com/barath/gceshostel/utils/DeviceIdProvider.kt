package com.barath.gceshostel.utils

import android.content.Context
import android.provider.Settings
import java.util.*

object DeviceIdProvider {


    fun getDeviceId(context: Context): String {
        val sharedPrefs = context.getSharedPreferences("device_prefs", Context.MODE_PRIVATE)


        val storedDeviceId = sharedPrefs.getString("device_id", null)
        if (!storedDeviceId.isNullOrBlank()) {
            return storedDeviceId
        }


        val androidId = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        } catch (e: Exception) {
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
