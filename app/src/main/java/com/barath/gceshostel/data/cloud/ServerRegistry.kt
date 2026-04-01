package com.barath.gceshostel.data.cloud

import android.util.Log
import com.barath.gceshostel.BuildConfig
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tracks which backend server URL is currently active and handles failover
 * when a server is reported as unhealthy.
 *
 * Thread-safety model:
 * - [currentActiveUrl] uses [AtomicReference] for lock-free reads from any
 *   thread (e.g. OkHttp network threads calling [getActiveUrl]).
 * - [reportFailure] is [@Synchronized][Synchronized] to ensure that a burst of
 *   concurrent failures against the same URL only triggers [pickNextRandomServer]
 *   exactly once — preventing redundant failovers in the TOCTOU window.
 */
@Singleton
class ServerRegistry @Inject constructor(
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager
) {
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.SupervisorJob())

    val allUrls = BuildConfig.API_BASE_URLS.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    private val activeUrls = allUrls.toMutableSet()

    private val currentActiveUrl = AtomicReference<String?>(null)
    private val manualOverrideUrl = AtomicReference<String?>(null)
    private val userDisabledUrls = AtomicReference<Set<String>>(emptySet())

    init {
        pickNextRandomServer()
        // Collect the manual selection from SessionManager flow
        scope.launch {
            sessionManager.getManualServerUrl().collect {
                manualOverrideUrl.set(it)
                Log.d("ServerRegistry", "Manual override updated: $it")
            }
        }
        // Collect the disabled servers from SessionManager flow
        scope.launch {
            sessionManager.getDisabledServers().collect {
                userDisabledUrls.set(it)
                Log.d("ServerRegistry", "User disabled servers updated: $it")
                // If the current active URL was just disabled, failover
                val current = currentActiveUrl.get()
                if (it.contains(current)) {
                    pickNextRandomServer()
                }
            }
        }
    }

    private fun pickNextRandomServer() {
        val disabled = userDisabledUrls.get() ?: emptySet()
        val pool = activeUrls.filter { !disabled.contains(it) }

        if (pool.isEmpty()) {
            if (activeUrls.isEmpty()) {
                Log.w("ServerRegistry", "All designated servers failed! Restoring all URLs.")
                activeUrls.addAll(allUrls)
            }
            // If the filtered pool is empty but activeUrls isn't, 
            // it means the user unchecked EVERYTHING.
            // In this case, we fallback to just picking from activeUrls to avoid blackout.
            val fallbackPool = if (activeUrls.filter { !disabled.contains(it) }.isEmpty()) {
                activeUrls
            } else {
                activeUrls.filter { !disabled.contains(it) }
            }
            
            val next = fallbackPool.randomOrNull() ?: allUrls.random()
            currentActiveUrl.set(next)
            Log.d("ServerRegistry", "Switched active server to fallback: $next")
        } else {
            val next = pool.random()
            currentActiveUrl.set(next)
            Log.d("ServerRegistry", "Switched active server to: $next")
        }
    }

    /**
     * Returns the currently active base URL. Prioritizes [manualOverrideUrl] if set.
     */
    fun getActiveUrl(): String {
        return manualOverrideUrl.get() ?: currentActiveUrl.get() ?: allUrls.firstOrNull() ?: BuildConfig.API_BASE_URL
    }

    /**
     * Persistently sets a manual server URL override. Set to null to return to automatic mode.
     */
    fun setManualUrl(url: String?) {
        scope.launch {
            sessionManager.saveManualServerUrl(url)
        }
    }

    /**
     * Persistently toggles whether a server is allowed in the automatic failover pool.
     */
    fun setServerAllowed(url: String, allowed: Boolean) {
        scope.launch {
            sessionManager.updateServerAllowedStatus(url, allowed)
        }
    }

    /**
     * Marks [failedUrl] as unhealthy and triggers a failover only if it is
     * still the current active URL. The [Synchronized] guard ensures that
     * concurrent failure reports for the same URL only invoke
     * [pickNextRandomServer] once.
     */
    @Synchronized
    fun reportFailure(failedUrl: String) {
        if (failedUrl == currentActiveUrl.get()) {
            Log.w("ServerRegistry", "Server $failedUrl reported failure. Isolating server...")
            activeUrls.remove(failedUrl)
            pickNextRandomServer()
        }
    }
}
