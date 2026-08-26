package com.barath.gceshostel.service


import android.app.Application
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.barath.gceshostel.HostelApp
import com.barath.gceshostel.data.cloud.ApiException
import com.barath.gceshostel.data.cloud.NetworkException
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.AuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.barath.gceshostel.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppLifecycleObserver @Inject constructor(
    private val sessionManager: SessionManager,
    private val authRepository: AuthRepository,
    private val app: Application,
    @ApplicationScope private val appScope: CoroutineScope
) : DefaultLifecycleObserver {


    fun setupLifecycleObserver() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        super.onCreate(owner)
    }

    override fun onStart(owner: LifecycleOwner) {
        super.onStart(owner)
    }

    override fun onResume(owner: LifecycleOwner) {
        super.onResume(owner)
        appScope.launch {
            refreshTokenIfNeeded()
        }
    }

    /** Only rotate when the access token is expired or near expiry. */
    private val REFRESH_THRESHOLD_MS = 12L * 60 * 60 * 1000

    private suspend fun refreshTokenIfNeeded() {
        // If there is no refresh token (e.g. user logged out or fresh install), do nothing.
        val refreshToken = sessionManager.getRefreshToken()
        if (refreshToken.isNullOrBlank()) {
            return
        }

        // The server rotates (revokes) the refresh token on every use, so refreshing on
        // every resume would churn the token unnecessarily — each rotation is a chance to
        // lose the session if the app is killed between the server revoking the old token
        // and the client saving the new one. Refresh only when the access token actually
        // needs it.
        val lifetimeMs = accessTokenLifetimeRemainingMillis()
        if (lifetimeMs != null && lifetimeMs > REFRESH_THRESHOLD_MS) return

        val result = authRepository.refreshAccessToken()

        result.onFailure { error ->
            when {
                // Network/connectivity issue — server not reachable, timeout, etc.
                // Keep the session alive; the user will just work with the old token
                // until it expires and the TokenAuthenticator handles it properly.
                error is NetworkException -> {
                    Log.w("AppLifecycleObserver", "Network unavailable during token refresh. Keeping session. ${error.message}")
                }

                // Hard auth rejection from the server (token truly invalid / revoked).
                // Show SessionExpired, not bare Login.
                error is ApiException && (error.code == 401 || error.code == 403) -> {
                    if (!sessionManager.getRefreshToken().isNullOrBlank()) {
                        Log.w("AppLifecycleObserver", "Refresh token rejected by server (${error.code}). Forcing logout.")
                        sessionManager.expireSession()
                    }
                }

                // Server error (5xx) or any other unexpected failure.
                // Do NOT logout — server might be temporarily down.
                else -> {
                    val code = (error as? ApiException)?.code ?: -1
                    Log.w("AppLifecycleObserver", "Token refresh failed (code=$code, msg=${error.message}). Preserving session.")
                }
            }
        }
    }

    /** Milliseconds until the stored access token's `exp` claim, or null if unparseable/missing. */
    private fun accessTokenLifetimeRemainingMillis(): Long? {
        val token = sessionManager.getTokenSync() ?: return null
        return try {
            val parts = token.split(".")
            if (parts.size != 3) return null
            val payload = String(
                android.util.Base64.decode(
                    parts[1],
                    android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP
                )
            )
            val expSeconds = org.json.JSONObject(payload).getLong("exp")
            expSeconds * 1000L - System.currentTimeMillis()
        } catch (e: Exception) {
            null // Unparseable — let the refresh proceed as a safe default.
        }
    }
}
