package com.barath.gceshostel.data.local

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.KeyStore

/**
 * Wraps EncryptedSharedPreferences to store auth tokens securely
 * using Android Keystore encryption (AES-256 GCM).
 *
 * Includes self-healing recovery logic if the Android KeyStore or Tink keyset
 * becomes corrupted (e.g. AEADBadTagException / KeyStoreException).
 */
class EncryptedTokenStore(
    private val appContext: Context,
    private val onTokensLost: (() -> Unit)? = null
) {
    // ponytail: key deletion is unrecoverable by design (AES-GCM); no backup-restore
    // possible once the master key is gone — best we do is report it, not silently logout.

    private val prefs: SharedPreferences by lazy {
        createEncryptedPrefs(appContext)
    }

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return try {
            buildEncryptedSharedPreferences(context)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize EncryptedSharedPreferences, attempting recovery", e)
            // Fresh install has no prefs file yet — nothing lost, stay silent.
            val hadExistingPrefs = prefsFile(context).exists()
            if (hadExistingPrefs) {
                try {
                    com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().log("EncryptedTokenStore: keystore recovery wiped existing tokens")
                    com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
                } catch (_: Exception) { /* Crashlytics itself unavailable — don't crash init */ }
            }
            clearCorruptedKeyAndPrefs(context)
            try {
                buildEncryptedSharedPreferences(context)
            } catch (retryException: Exception) {
                Log.e(TAG, "Failed to initialize EncryptedSharedPreferences after recovery, falling back to standard SharedPreferences", retryException)
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            }.also {
                // Tokens are gone at this point: route through expireSession() so the UI
                // shows SessionExpired instead of a bare login.
                if (hadExistingPrefs) onTokensLost?.invoke()
            }
        }
    }

    private fun buildEncryptedSharedPreferences(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private fun clearCorruptedKeyAndPrefs(context: Context) {
        try {
            // Delete SharedPreferences file
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                context.deleteSharedPreferences(PREFS_NAME)
            } else {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
            }

            // Remove master key from Android KeyStore
            val keyStore = KeyStore.getInstance("AndroidKeyStore")
            keyStore.load(null)
            keyStore.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing corrupted KeyStore entries or preferences", e)
        }
    }

    fun saveToken(key: String, value: String) {
        try {
            prefs.edit().putString(key, value).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving token for key: $key", e)
        }
    }

    fun getToken(key: String): String? = try {
        prefs.getString(key, null)
    } catch (e: Exception) {
        Log.e(TAG, "Error reading token for key: $key", e)
        null
    }

    fun removeToken(key: String) {
        try {
            prefs.edit().remove(key).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error removing token for key: $key", e)
        }
    }

    fun clearAll() {
        try {
            prefs.edit().clear().apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing tokens", e)
        }
    }

    companion object {
        private const val TAG = "EncryptedTokenStore"
        private const val PREFS_NAME = "secure_token_prefs"

        const val KEY_JWT = "jwt_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_ONBOARDING = "onboarding_token"

        private fun prefsFile(context: Context): java.io.File =
            java.io.File(context.applicationInfo.dataDir, "shared_prefs/$PREFS_NAME.xml")
    }
}

