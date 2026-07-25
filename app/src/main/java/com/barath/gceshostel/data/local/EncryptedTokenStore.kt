package com.barath.gceshostel.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Wraps EncryptedSharedPreferences to store auth tokens securely
 * using Android Keystore encryption (AES-256 GCM).
 *
 * Only for sensitive values — regular preferences still use DataStore.
 */
class EncryptedTokenStore(context: Context) {

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "secure_token_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun saveToken(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    fun getToken(key: String): String? = prefs.getString(key, null)

    fun removeToken(key: String) {
        prefs.edit().remove(key).apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    companion object {
        const val KEY_JWT = "jwt_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_ONBOARDING = "onboarding_token"
    }
}
