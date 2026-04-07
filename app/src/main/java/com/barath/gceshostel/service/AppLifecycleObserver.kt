package com.barath.gceshostel.service


import android.app.Application
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.barath.gceshostel.HostelApp
import com.barath.gceshostel.ads.AppOpenAdManager
import com.barath.gceshostel.data.cloud.ApiException
import com.barath.gceshostel.data.cloud.NetworkException
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.AuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppLifecycleObserver @Inject constructor(
    private val sessionManager: SessionManager,
    private val authRepository: AuthRepository,
    private val app: Application,
    private val appOpenAdManager: AppOpenAdManager
) : DefaultLifecycleObserver {

    private val appScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun setupLifecycleObserver() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        super.onCreate(owner)
        // Initialize on background thread to prevent cold start lag
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            com.google.android.gms.ads.MobileAds.initialize(app) {
                // Must load ad on main thread
                launch(kotlinx.coroutines.Dispatchers.Main) {
                    appOpenAdManager.loadAd(app)
                }
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        super.onStart(owner)
        (app as? HostelApp)?.getCurrentActivity()?.let {
            appOpenAdManager.showAdIfAvailable(it)
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        super.onResume(owner)
        appScope.launch {
            refreshTokenIfNeeded()
        }
    }

    private suspend fun refreshTokenIfNeeded() {
        val refreshToken = sessionManager.getRefreshToken() ?: return

        val result = authRepository.refreshAccessToken(refreshToken)

        result.onFailure { error ->
            when {
                // Network/connectivity issue — server not reachable, timeout, etc.
                // Keep the session alive; the user will just work with the old token
                // until it expires and the AuthInterceptor handles it properly.
                error is NetworkException -> {
                    Log.w("AppLifecycleObserver", "Network unavailable during token refresh. Keeping session. ${error.message}")
                }

                // Hard auth rejection from the server (token truly invalid / revoked).
                // Safe to force logout.
                error is ApiException && (error.code == 401 || error.code == 403) -> {
                    Log.w("AppLifecycleObserver", "Refresh token rejected by server (${error.code}). Forcing logout.")
                    sessionManager.logout()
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
}
