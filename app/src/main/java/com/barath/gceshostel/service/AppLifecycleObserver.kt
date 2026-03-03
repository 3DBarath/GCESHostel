package com.barath.gceshostel.service


import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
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
    private val authRepository: AuthRepository
) : LifecycleEventObserver {

    private val appScope = CoroutineScope(Dispatchers.IO + SupervisorJob())


    fun setupLifecycleObserver() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
        when (event) {
            Lifecycle.Event.ON_RESUME -> {

                appScope.launch {
                    refreshTokenIfNeeded()
                }
            }

            else -> {}
        }
    }

    private suspend fun refreshTokenIfNeeded() {
        try {
            val refreshToken = sessionManager.getRefreshToken() ?: return

            authRepository.refreshAccessToken(refreshToken)
        } catch (e: Exception) {

            sessionManager.logout()
        }
    }
}
