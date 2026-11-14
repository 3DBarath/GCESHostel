package com.barath.gceshostel.data.cloud

import android.util.Log
import com.barath.gceshostel.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/**
 * High-performance, stateless server registry with background resurrection.
 *
 * This sentinel tracks the health of all configured backend nodes. It shields
 * users from dead servers while using a background "Scout" (Coroutine) to
 * actively verify when a server is ready to rejoin the active pool.
 */
@Singleton
class ServerRegistry @Inject constructor(
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager,
    @Named("Bare") private val bareClient: OkHttpClient
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    val allUrls = BuildConfig.API_BASE_URLS.split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    // State tracks
    private val quarantinedUrls = ConcurrentHashMap<String, Long>()
    private val manualOverrideUrl = AtomicReference<String?>(null)
    private val userDisabledUrls = AtomicReference<Set<String>>(emptySet())

    private val DEFAULT_COOLDOWN_MS = 180_000L // 3 Minutes
    private val MIN_COOLDOWN_MS = 30_000L // 30 Seconds safety buffer
    private val RESURRECTION_INTERVAL_MS = 30_000L // Check every 30s

    init {
        // Start the Sentinel (The Resurrector)
        startResurrector()

        // Sync with SessionManager flows
        scope.launch {
            sessionManager.getManualServerUrl().collect {
                manualOverrideUrl.set(it)
                Log.d("ServerRegistry", "Manual override updated: $it")
            }
        }
        scope.launch {
            sessionManager.getDisabledServers().collect {
                userDisabledUrls.set(it)
                Log.d("ServerRegistry", "User disabled servers updated: $it")
            }
        }
    }

    /**
     * Periodic background job that pings quarantined servers to see if they
     * are healthy enough to rejoin the pool.
     */
    private fun startResurrector() {
        scope.launch {
            while (true) {
                try {
                    delay(RESURRECTION_INTERVAL_MS)
                    val now = System.currentTimeMillis()
                    
                    val totalNodes = allUrls.size
                    val healthyCount = totalNodes - quarantinedUrls.size
                    
                    // Dynamic Cooldown: If we're running low on servers, be more aggressive 
                    // in checking if they've come back online.
                    val effectiveCooldown = if (healthyCount <= 1 && totalNodes > 1) {
                        MIN_COOLDOWN_MS
                    } else {
                        DEFAULT_COOLDOWN_MS
                    }

                    quarantinedUrls.forEach { (url, failedAt) ->
                        if (now - failedAt > effectiveCooldown) {
                            // Launch a separate coroutine for each scout to avoid head-of-line blocking
                            launch { scoutServer(url) }
                        }
                    }
                } catch (e: Exception) {
                    runCatching {
                        com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().log("Sentinel: Critical error in Resurrector loop!")
                        com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
                    }
                    Log.e("ServerRegistry", "Sentinel: Critical error in Resurrector loop! (${e.message}). Protecting Sentinel...")
                }
            }
        }
    }

    /**
     * Fires a "Fast Scout" request to a quarantined server.
     * Uses a public, lightweight endpoint to verify full-stack health.
     */
    private suspend fun scoutServer(url: String) = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val healthUrl = if (url.endsWith("/")) "${url}api/debug/alive" else "$url/api/debug/alive"
        val request = Request.Builder().url(healthUrl).get().build()

        try {
            val response = bareClient.newCall(request).execute()
            if (response.isSuccessful) {
                Log.i("ServerRegistry", "Sentinel: Server $url is BACK ONLINE. Welcoming back to pool.")
                quarantinedUrls.remove(url)
            } else {
                Log.w("ServerRegistry", "Sentinel: Server $url returned ${response.code}. Penalty renewed.")
                quarantinedUrls[url] = System.currentTimeMillis() // Renew 3m penalty
            }
            response.close()
        } catch (e: Exception) {
            runCatching {
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().log("Sentinel: Scout unreachable for $url: ${e.message}")
            }
            Log.e("ServerRegistry", "Sentinel: Server $url still unreachable (${e.message}). Penalty renewed.")
            quarantinedUrls[url] = System.currentTimeMillis() // Renew 3m penalty
        }
    }

    /**
     * Returns a fresh snapshot of verified healthy servers.
     * Prioritizes manual override if set.
     */
    fun getAvailableServers(): List<String> {
        val manual = manualOverrideUrl.get()
        if (manual != null) return listOf(manual)

        val disabled = userDisabledUrls.get() ?: emptySet()
        val healthy = allUrls.filter { url ->
            !disabled.contains(url) && !quarantinedUrls.containsKey(url)
        }

        // Survival Fallback: If ALL are quarantined, fallback to the one 
        // that's been in the penalty box the longest (least recently failed).
        return if (healthy.isEmpty()) {
            val leastRecentlyFailed = quarantinedUrls.entries
                .sortedBy { it.value }
                .firstOrNull()?.key
                ?: allUrls.randomOrNull()
            
            val logMessage = "ServerRegistry: All nodes quarantined. Falling back to: $leastRecentlyFailed"
            runCatching { com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().log(logMessage) }
            
            Log.w("ServerRegistry", logMessage)
            listOfNotNull(leastRecentlyFailed)
        } else {
            healthy
        }
    }

    /**
     * Atomic lock-free failure reporting. 
     * Moves a server to the penalty box immediately.
     */
    fun reportFailure(failedUrl: String) {
        // If it's already quarantined, no need to update timestamp (don't push back the window)
        if (!quarantinedUrls.containsKey(failedUrl)) {
            Log.w("ServerRegistry", "Reporting failure for $failedUrl. Moving to Quarantined Pool.")
            quarantinedUrls[failedUrl] = System.currentTimeMillis()
        }
    }

    /**
     * Helper for backward compatibility (legacy calls) - provides a single URL
     */
    fun getActiveUrl(): String {
        return getAvailableServers().firstOrNull() ?: BuildConfig.API_BASE_URL
    }

    // Public API for UI controls
    fun setManualUrl(url: String?) {
        scope.launch { sessionManager.saveManualServerUrl(url) }
    }

    fun setServerAllowed(url: String, allowed: Boolean) {
        scope.launch { sessionManager.updateServerAllowedStatus(url, allowed) }
    }
}
